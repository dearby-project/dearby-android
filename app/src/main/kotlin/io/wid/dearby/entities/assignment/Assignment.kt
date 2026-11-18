package io.wid.dearby.entities.assignment

import io.wid.dearby.core.countdownText
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivityMoment
import io.wid.dearby.entities.activity.ActivityRange
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.EndOfDay
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.StartOfDay
import io.wid.dearby.shared.lib.ddayWithWhat
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate

// 챕터와 과제(서버 assignment.md, 계약 02 "챕터와 과제"). 호스트 편집은 앱에 두지 않는다(웹 · 어드민)

/** 챕터: 일정과 과제를 묶는 단위. [period]는 속한 일정 · 과제 가운데 가장 이른 것부터 가장 늦은 것까지(서버가 계산) */
@Serializable
data class Chapter(
    val id: String,
    val name: String,
    val scheduleIds: List<String> = emptyList(),
    val assignmentIds: List<String> = emptyList(),
    val period: ActivityRange = ActivityRange(),
)

@Serializable
data class ChapterList(val chapters: List<Chapter> = emptyList())

/** 내가 낸 것 */
@Serializable
data class Submission(
    val links: List<String> = emptyList(),
    val memo: String? = null,
    val submittedAt: String? = null,
    val late: Boolean = false,
)

/**
 * 과제 하나(참가자로 본 것). [status]는 `NOT_SUBMITTED`(아직 안 냄) · `SUBMITTED`(냈어요) · `LATE`(늦게 냈어요) ·
 * `MISSED`(내지 않았어요). 마감 시각을 모르면 그날 23:59, 시작 시각을 모르면 00:00으로 본다
 */
@Serializable
data class Assignment(
    val id: String,
    val activityId: String? = null,
    val chapterId: String? = null,
    val title: String,
    val description: String? = null,
    val howToSubmit: String? = null,
    val opensAt: ActivityMoment? = null,
    val dueAt: ActivityMoment,
    val acceptLate: Boolean = false,
    val trackIds: List<String> = emptyList(),
    val status: String? = null,
    val submission: Submission? = null,
) {
    val dueInstant: Instant
        get() = dueAt.date.atTime(dueAt.time ?: EndOfDay).atZone(SeoulZone).toInstant()

    val opensInstant: Instant?
        get() = opensAt?.let { it.date.atTime(it.time ?: StartOfDay).atZone(SeoulZone).toInstant() }

    val done: Boolean get() = status == "SUBMITTED" || status == "LATE"

    /** 지금 낼 수 있는지: 열렸고, 마감 전이거나 늦은 제출을 받는다 */
    fun canSubmit(now: Instant): Boolean {
        val opens = opensInstant
        if (opens != null && opens.isAfter(now)) return false
        return !dueInstant.isBefore(now) || acceptLate
    }

    fun notOpenYet(now: Instant): Boolean = opensInstant?.isAfter(now) == true
}

@Serializable
data class AssignmentList(val host: Boolean = false, val items: List<Assignment> = emptyList())

@Serializable
private data class SubmissionBody(val links: List<String>, val memo: String? = null)

/** 챕터는 누구나, 과제는 확정된 참가자만(아니면 409 `NOT_PARTICIPANT`) */
class AssignmentApi(private val api: ApiClient) {
    suspend fun chapters(activityId: String): List<Chapter> {
        require(isUuid(activityId))
        return api.get<ChapterList>("/v1/activities/$activityId/chapters").chapters
    }

    /** 내가 대상인 과제(마감 순). 참가자가 아니면(409) · 이벤트 · 수집한 활동(409)이면 빈 목록. 호스트로 본 목록은 쓰지 않는다 */
    suspend fun mine(activityId: String): List<Assignment> {
        require(isUuid(activityId))
        return try {
            val list = api.get<AssignmentList>("/v1/activities/$activityId/assignments")
            if (list.host) emptyList() else list.items
        } catch (e: ApiException) {
            if (e.status == 409) emptyList() else throw e
        }
    }

    /** 낸다(마감 전에는 다시 내면 덮어쓴다). 바뀐 과제를 돌려준다 */
    suspend fun submit(assignmentId: String, links: List<String>, memo: String?): Assignment {
        require(isUuid(assignmentId))
        return api.put("/v1/assignment-submissions/$assignmentId", SubmissionBody(links, memo))
    }

    /** 낸 것을 거둔다. 바뀐 과제를 돌려준다 */
    suspend fun withdraw(assignmentId: String): Assignment {
        require(isUuid(assignmentId))
        return api.decode(api.send("DELETE", "/v1/assignment-submissions/$assignmentId"))
    }
}

/** 과제의 글(iOS `AssignmentLabels`와 같다) */
object AssignmentLabels {
    fun statusText(status: String?): String? = when (status) {
        "NOT_SUBMITTED" -> "아직 안 냄"
        "SUBMITTED" -> "냈어요"
        "LATE" -> "늦게 냈어요"
        "MISSED" -> "내지 않았어요"
        else -> null
    }

    /** 마감까지 남은 날(`D-4 · 마감` · 오늘이면 `오늘 · 마감`). 지났으면 null */
    fun dday(assignment: Assignment, now: Instant): String? =
        countdownText(now.epochSecond, assignment.dueInstant.epochSecond)
            ?.let { ddayWithWhat("마감", assignment.dueInstant, now) }

    /** `12월 22일 (화) 23:30` */
    fun dueText(assignment: Assignment, today: LocalDate): String = ActivityLabels.momentText(
        assignment.dueAt.copy(time = assignment.dueAt.time ?: EndOfDay),
        today,
    )

    /**
     * 지금의 챕터: 오늘이 기간 안인 챕터, 없으면 다음에 시작하는 챕터(계약 "진행 중인 챕터")
     */
    fun currentChapterId(chapters: List<Chapter>, today: LocalDate): String? {
        val dated = chapters.mapNotNull { chapter ->
            val from = chapter.period.from?.date ?: return@mapNotNull null
            Triple(chapter.id, from, chapter.period.to?.date ?: from)
        }
        dated.firstOrNull { (_, from, to) -> !today.isBefore(from) && !today.isAfter(to) }?.let {
            return it.first
        }
        return dated.filter { it.second.isAfter(today) }.minByOrNull { it.second }?.first
    }
}
