package io.wid.dearby.entities.myactivity

import io.wid.dearby.core.countdownText
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.activity.SchedulePhase
import io.wid.dearby.shared.lib.EndOfDay
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.StartOfDay
import io.wid.dearby.shared.lib.ddayWithWhat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/** 카드 오른쪽 위 배지의 글(`D-3 · 발표`)과 화면 읽기 글(`3일 후 발표`) */
data class CardBadge(val text: String, val spoken: String)

/** 선발 진행 막대의 칸 하나: 이름과 상태(지난 칸 · 지금 칸 · 남은 칸) */
data class StageCell(val name: String, val state: TrackState)

/** 지원 중 카드가 그리는 것: 선발 단계가 여럿이면 [stages] 막대, 아니면 `승인 대기`와 알림 안내 */
sealed interface ApplyingProgress {
    data class Stages(val cells: List<StageCell>) : ApplyingProgress

    data object Pending : ApplyingProgress
}

/**
 * 홈 "지원 중" · "참가 중" 카드의 글(계약 02 "홈의 오늘과 내 활동", 시안 14). 모두 서울 달력 기준이고 now를 받는 순수 함수다.
 * 값은 서버가 응답을 만든 시각에 계산한 것이다
 */
object MyActivityCardLabels {
    /** 지원 중: 선발 중인 활동(승인 대기 포함)을 발표(다음 일정)가 가까운 순으로. 다음 일정이 없는 것은 뒤 */
    fun applying(items: List<MyActivity>): List<MyActivity> = items
        .filter { it.status == MyActivityStatus.Selecting }
        .sortedBy { nextInstant(it) ?: Instant.MAX }

    /** 참가 중: 확정된 활동(참여 중 · 대기 중) 가운데 오늘 카드에 나오지 않은 것을 다음 일정이 가까운 순으로 */
    fun participating(items: List<MyActivity>, todayIds: Set<String>): List<MyActivity> = items
        .filter {
            val confirmed = it.status == MyActivityStatus.Participating ||
                it.status == MyActivityStatus.Waiting
            confirmed && it.activityId !in todayIds
        }
        .sortedBy { nextInstant(it) ?: Instant.MAX }

    /** 다음 일정의 시각. 마감 · 끝은 시각이 없으면 23:59, 시작 · 일정은 00:00으로 본다 */
    fun nextInstant(item: MyActivity): Instant? {
        val next = item.next ?: return null
        if (next.type == NextType.Unknown) return null
        val ending = next.type == NextType.RecruitmentEnd || next.type == NextType.PeriodEnd
        val time = next.at.time ?: if (ending) EndOfDay else StartOfDay
        return LocalDateTime.of(next.at.date, time).atZone(SeoulZone).toInstant()
    }

    /** 배지의 "무엇인지": 발표 일정이면 `발표`, 그 밖의 일정은 제목, 나머지는 종류의 이름 */
    private fun whatOf(item: MyActivity): String? {
        val next = item.next ?: return null
        return when (next.type) {
            NextType.Schedule ->
                item.resolved.schedules.find { it.id == next.scheduleId }?.title ?: "일정"

            NextType.RecruitmentStart -> "모집 시작"

            NextType.RecruitmentEnd -> "마감"

            NextType.PeriodStart -> "시작"

            NextType.PeriodEnd -> "종료"

            NextType.Unknown -> null
        }
    }

    private fun badgeAt(at: Instant, what: String, now: Instant): CardBadge? {
        val value = countdownText(now.epochSecond, at.epochSecond) ?: return null
        val spoken = if (value.startsWith("D-")) "${value.removePrefix("D-")}일 후" else value
        // 늘 `D-n · 무엇`, 14일을 넘게 남았으면 날짜(`12월 24일 · 입과식`)
        return CardBadge(ddayWithWhat(value, what, at, now), "$spoken $what")
    }

    /** 지원 중 카드의 배지 `D-3 · 발표`. 다음 일정이 없거나 이미 지났으면 null(앱 참여 승인 대기에는 다음 일정이 없다) */
    fun applyingBadge(item: MyActivity, now: Instant): CardBadge? {
        val at = nextInstant(item) ?: return null
        return badgeAt(at, whatOf(item) ?: return null, now)
    }

    /** 선발 단계가 여럿이면 가로 막대의 칸(선발 일정만, 지난 칸 · 지금 칸 · 남은 칸), 하나뿐이거나 승인 대기면 [ApplyingProgress.Pending] */
    fun progress(item: MyActivity): ApplyingProgress {
        if (item.approvalStatus != null) return ApplyingProgress.Pending
        val selection = item.resolved.schedules.filter { it.phase == SchedulePhase.Selection }
        if (selection.size < 2) return ApplyingProgress.Pending
        val recruiting = item.activity.recruitmentStatus
        val inRecruitment = recruiting == RecruitmentStatus.Open ||
            recruiting == RecruitmentStatus.Upcoming
        val stage = if (inRecruitment) {
            -1
        } else {
            selection.indexOfFirst {
                it.id == item.currentStageId
            }
        }
        return ApplyingProgress.Stages(
            selection.mapIndexed { i, schedule ->
                StageCell(
                    schedule.title,
                    when {
                        i < stage -> TrackState.Past
                        i == stage -> TrackState.Current
                        else -> TrackState.Upcoming
                    },
                )
            },
        )
    }

    /** 막대를 읽는 글: `선발 3단계 중 2단계, 코딩테스트`(지금 칸이 없으면 단계 수만) */
    fun stagesSpoken(cells: List<StageCell>): String {
        val current = cells.indexOfFirst { it.state == TrackState.Current }
        return if (current >= 0) {
            "선발 ${cells.size}단계 중 ${current + 1}단계, ${cells[current].name}"
        } else {
            "선발 ${cells.size}단계"
        }
    }

    /** 지원 중 카드의 정보 줄 `적성진단 11월 21일 (토) · 온라인`: 다음 일정의 이름과 날짜 · 장소. 다음 일정이 없으면 null */
    fun nextInfo(
        item: MyActivity,
        today: LocalDate,
        genericSchedule: Boolean = false,
    ): Pair<String, String>? {
        val next = item.next ?: return null
        val label = when (next.type) {
            NextType.Schedule ->
                if (genericSchedule) "다음 일정" else whatOf(item) ?: return null

            NextType.PeriodStart -> if (genericSchedule) "다음 일정" else "활동 시작"

            NextType.RecruitmentStart -> "모집 시작"

            NextType.RecruitmentEnd -> "마감"

            NextType.PeriodEnd -> "종료"

            NextType.Unknown -> return null
        }
        val date = ActivityLabels.momentText(next.at, today)
        val place = ActivityLabels.placeLine(item.resolved.place)
        return label to listOfNotNull(date, place).joinToString(" · ")
    }

    /** 참가 중 카드의 과제 줄 값: `3주차 4개 중 1개를 냈어요`(챕터가 없으면 `4개 중 …`) */
    fun taskValue(tasks: ActivityTasks): String {
        val head = tasks.chapter?.let { "$it " }.orEmpty()
        return "$head${tasks.total}개 중 ${tasks.submitted}개를 냈어요"
    }

    /** 참가 중 카드의 진행 막대: 지원 · 선발 · 활동 일정 가운데 보이는 칸(트랙이 없으면 null) */
    fun participatingCells(item: MyActivity, now: Instant): List<StageCell>? =
        MyActivityTrack.of(item, now)?.cells?.map { StageCell(it.name, it.state) }

    /** 참가 중 카드의 배지 `D-4 · 과제`: 아직 내지 않은 과제의 마감과 다음 일정 가운데 가까운 날짜 */
    fun participatingBadge(item: MyActivity, tasks: ActivityTasks?, now: Instant): CardBadge? {
        val due = tasks?.nextDue?.takeIf { it > now }
        val next = nextInstant(item)?.takeIf { it > now }
        val what = whatOf(item)
        return when {
            due != null && (next == null || what == null || due <= next) -> badgeAt(due, "과제", now)
            next != null && what != null -> badgeAt(next, what, now)
            else -> null
        }
    }
}
