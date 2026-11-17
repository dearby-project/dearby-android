package io.wid.dearby.entities.pastrecord

import io.wid.dearby.entities.myactivity.PersonalOrganization
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.project.YearMonth
import io.wid.dearby.entities.project.period
import kotlinx.serialization.Serializable

// 지난 활동 추가의 등록 요청(서버 participation.md "등록 요청과 개인 기록", 계약 05 "지난 활동 추가").
// 요청을 적자마자 내 활동 목록 · 프로필 · 명함에 개인 기록(`kind: PERSONAL`)으로 섞여 나오고, 요청의 상태는 운영자가 정한다

/** 이은 활동의 요약(이름만 쓴다). 활동이 지워졌으면 요청의 `activity`가 null이다 */
@Serializable
data class LinkedActivity(val id: String, val name: String)

/**
 * 내 등록 요청 한 줄(`GET /v1/past-activity-requests/me`). [status]는 `PENDING`(운영자가 보기 전) · `LINKED`(활동에 이어짐,
 * 개인 기록이 아니라 그 활동의 참가 기록이 대신한다) · `REJECTED`(반려, 까닭은 [reason]이고 개인 기록으로 남는다)
 */
@Serializable
data class PastRequest(
    val id: String,
    val name: String,
    val organization: PersonalOrganization? = null,
    val organizationName: String? = null,
    val kind: String,
    val from: String,
    val to: String? = null,
    val url: String? = null,
    val completed: Boolean = false,
    val status: String,
    val activityId: String? = null,
    val activity: LinkedActivity? = null,
    val reason: String? = null,
) {
    val linked: Boolean get() = status == LINKED

    /** 개인 기록으로 남아 고칠 수 있는 요청(이어진 것은 고칠 수 없다) */
    val editable: Boolean get() = status == PENDING || status == REJECTED

    val organizationLabel: String? get() = organization?.name ?: organizationName

    companion object {
        const val PENDING = "PENDING"
        const val LINKED = "LINKED"
        const val REJECTED = "REJECTED"
    }
}

@Serializable
data class PastRequestPage(val items: List<PastRequest> = emptyList(), val totalCount: Int = 0)

/** 등록 요청 본문(만들기 · 고치기가 같다). [to]가 없으면 아직 하는 중이고, 조직은 고른 [organizationId]나 적은 [organizationName]이다 */
@Serializable
data class PastRequestBody(
    val name: String,
    val organizationId: String? = null,
    val organizationName: String? = null,
    val kind: String,
    val from: String,
    val to: String? = null,
    val url: String? = null,
    val completed: Boolean = false,
)

/** 폼의 값. 조직은 고른 것([organization])이 있으면 그것이, 없으면 적은 글([organizationText])이 간다 */
data class PastRecordDraft(
    val name: String = "",
    val organization: PersonalOrganization? = null,
    val organizationText: String = "",
    val kind: String = PastRecordKinds.DEFAULT,
    val from: YearMonth = YearMonth.current(),
    /** null이면 아직 하는 중 */
    val to: YearMonth? = from,
    val url: String = "",
    val completed: Boolean = false,
) {
    val trimmedName: String get() = name.trim()

    val organizationLabel: String get() = organization?.name ?: organizationText.trim()

    val isBackwards: Boolean get() = to != null && to < from

    /** 시작은 이번 달까지, 끝은 시작 이후(서버 규칙) */
    val isFuture: Boolean get() = from > YearMonth.current()

    val completable: Boolean get() = !PastRecordKinds.isEvent(kind)

    val validUrl: Boolean
        get() = url.isBlank() || (url.trim().startsWith("https://") && url.trim().length <= URL_MAX)

    val canSave: Boolean
        get() = trimmedName.isNotEmpty() && organizationLabel.isNotEmpty() && !isBackwards &&
            !isFuture && validUrl

    fun toBody(): PastRequestBody = PastRequestBody(
        name = trimmedName,
        organizationId = organization?.id,
        // 고른 조직도 이름을 함께 보내면 서버가 그때의 이름을 저장한다
        organizationName = organization?.name ?: organizationText.trim(),
        kind = kind,
        from = from.apiValue,
        to = to?.apiValue,
        url = url.trim().ifEmpty { null },
        completed = completable && completed,
    )

    companion object {
        const val NAME_MAX = 100
        const val URL_MAX = 500
    }
}

/** 지난 활동으로 적을 수 있는 종류(서버 program.md "종류"). 이벤트 종류에는 수료를 남기지 않는다 */
object PastRecordKinds {
    const val DEFAULT = "OTHER"

    val all = listOf(
        "BOOTCAMP",
        "CLUB",
        "CONTEST",
        "HACKATHON",
        "STUDY",
        "CONFERENCE",
        "MEETUP",
        "LECTURE",
        "WORKSHOP",
        "OTHER",
    )

    fun isEvent(kind: String): Boolean =
        kind == "CONFERENCE" || kind == "MEETUP" || kind == "LECTURE" || kind == "WORKSHOP"
}

/** 개인 기록 · 요청의 글 */
object PastRecordLabels {
    /** `코드잇 · 해커톤 · 2024년 3월 ~ 4월` */
    fun summary(organization: String?, kind: String, from: String, to: String?): String =
        listOfNotNull(organization, ProgramKind.label(kind), period(from, to))
            .joinToString(" · ")

    fun requestStatus(request: PastRequest): String = when (request.status) {
        PastRequest.PENDING -> "운영자 확인 기다리는 중"
        PastRequest.LINKED -> "활동에 이어졌어요"
        PastRequest.REJECTED -> "반려됐어요"
        else -> ""
    }
}
