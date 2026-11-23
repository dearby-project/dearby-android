package io.wid.dearby.entities.activity

import io.wid.dearby.core.ScheduleLine
import io.wid.dearby.core.feedLine
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.shared.lib.toCore
import java.time.Instant
import java.time.LocalDate
import io.wid.dearby.core.RecruitmentStatus as CoreStatus

/**
 * 지난 활동 묶음의 글(서버 activity.md "지난 활동 묶음", 시안 ⑥). 서버는 모집이 끝난 활동을 모두(활동이 진행 중이거나 앞둔 기수도) 이 묶음에
 * 주므로 화면이 그 규칙을 바꾸지 않고, 날짜 소제목과 행의 상태 줄만 정한다. 모두 now를 받는 순수 함수다
 */
object PastActivityLabels {
    /** 소제목의 기준일. [isActivityEnd]는 그 날짜가 기본 활동 기간의 끝일 때만 true다 */
    data class Basis(val day: LocalDate, val isActivityEnd: Boolean)

    /** 기본 활동 기간의 끝, 없으면 시작, 그다음 모집 마감, 모집 시작의 날짜. 하나도 없으면 null */
    fun basis(activity: ActivitySummary): Basis? {
        activity.period.to?.let { return Basis(it.date, true) }
        val day = (activity.period.from ?: activity.recruitment.to ?: activity.recruitment.from)
            ?.date
        return day?.let { Basis(it, false) }
    }

    /** 서버 순서를 지키며 기준일이 같은 활동끼리 한 묶음으로 모은다. 기준일이 없는 활동은 서버가 끝에 두므로 소제목 없는 묶음이 된다 */
    fun groupByDay(items: List<ActivitySummary>): List<DayGroup> {
        val groups = LinkedHashMap<LocalDate?, MutableList<ActivitySummary>>()
        for (item in items) groups.getOrPut(basis(item)?.day) { mutableListOf() } += item
        return groups.map { (day, list) -> DayGroup(day, list) }
    }

    /**
     * 행의 상태 줄(코어 `feedLine`): 활동 기간의 끝이 오늘 전이면 `활동 종료`, 아니면(진행 중이거나 앞둔 기수) 모집 마감을 알 때
     * `모집 마감`이고, 둘 다 모르면 줄이 없다. 서버는 모집이 끝난 활동을 이 묶음에 주므로 모집 구분은 끝난 것으로 넘긴다
     */
    fun statusLine(activity: ActivitySummary, now: Instant): ScheduleLine? = feedLine(
        CoreStatus.CLOSED,
        activity.recruitment.from?.toCore(),
        activity.recruitment.to?.toCore(),
        activity.period.to?.date?.toCore(),
        now.epochSecond,
    )

    /** 발견 목록의 지난 시리즈 줄에 붙는 표시(2026-11-24 계약 "한 줄의 단위") */
    const val PAST_COHORT = "지난 기수"

    /** 지난 시리즈 줄의 때 글: 가장 최근 기수의 `활동 종료 …` · `모집 마감 …`. 모르면 null */
    fun seriesWhen(activity: ActivitySummary, now: Instant): String? =
        statusLine(activity, now)?.let { listOfNotNull(it.label, it.value).joinToString(" ") }

    /** 지난 시리즈 줄을 화면 읽기로 읽는 글: 제목 → 지난 기수 → 때 → 조직 · 시리즈 → 종류 */
    fun seriesSpoken(activity: ActivitySummary, now: Instant): String {
        val parts = mutableListOf(activity.name, PAST_COHORT)
        statusLine(activity, now)?.let { parts += it.spoken }
        parts += ActivityLabels.hostLine(activity.program)
        ProgramKind.label(activity.program.kind)?.let { parts += it }
        return parts.joinToString(", ")
    }

    /** 행 하나를 화면 읽기로 읽는 글: 제목 → 상태 → 조직 · 프로그램 → 종류 */
    fun rowSpoken(activity: ActivitySummary, now: Instant): String {
        val parts = mutableListOf(activity.name)
        statusLine(activity, now)?.let { parts += it.spoken }
        parts += ActivityLabels.hostLine(activity.program)
        ProgramKind.label(activity.program.kind)?.let { parts += it }
        return parts.joinToString(", ")
    }
}
