package io.wid.dearby.entities.activity

import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.lib.parenthesizedText
import kotlinx.serialization.Serializable
import java.time.LocalDate

// 쉬는 날 · 회차 예외 · 보강(계약 02 "반복 일정" · "쉬는 날과 보강", 서버 activity.md "쉬는 날과 회차 예외").
// 일정 응답에는 회차 예외(`exceptions`) · 고친 회차(`occurrences[].changed`) · 보강(`makeup`)이 붙고,
// 쉬는 날은 활동 단위라 따로 받는다(`GET /v1/activities/{id}/holidays`, 토큰 없이)

/** 쉬는 날 하나: [from]부터 [to]까지(그날 포함, 하루면 [to]가 [from]과 같거나 null). [name]은 `추석 연휴` 같은 이름(선택) */
@Serializable
data class ActivityHoliday(
    val id: String,
    @Serializable(with = ActivityDateSerializer::class) val from: LocalDate,
    @Serializable(with = ActivityDateSerializer::class) val to: LocalDate? = null,
    val name: String? = null,
) {
    val last: LocalDate get() = to ?: from

    fun contains(date: LocalDate): Boolean = !date.isBefore(from) && !date.isAfter(last)
}

/** `GET /v1/activities/{id}/holidays`. 호스트에게 보이는 `overlaps`는 읽지 않는다 */
@Serializable
internal data class ActivityHolidays(val holidays: List<ActivityHoliday> = emptyList())

/** 한 활동의 일정 바뀜을 읽는 재료: 활동(일정마다 회차 예외 · 보강)과 쉬는 날 */
data class ScheduleNotes(val activity: Activity, val holidays: List<ActivityHoliday>)

/** 회차 하나의 바뀜 */
enum class OccurrenceMark { Changed, Cancelled }

/**
 * 바뀐 일정 · 취소된 일정 · 보강 · 쉬는 날의 판정과 글. 일정 카드 · 시간표 · 내 시간표 · 홈의 오늘이 같은 글을 쓴다:
 * 고친 회차는 "바뀐 일정", 취소한 회차는 "취소", 보강 표시가 붙은 일정은 "보강", 쉬는 날은 "쉬는 날"
 */
object ScheduleChanges {
    const val CHANGED = "바뀐 일정"
    const val CANCELLED = "취소"
    const val MAKEUP = "보강"
    const val HOLIDAY = "쉬는 날"

    /** 다가오는 회차 하나의 바뀜 한 줄. [text]는 날짜 · 시각(바꾼 시각), 바꾼 제목 · 장소를 가운뎃점으로 이은 글 */
    data class Note(val date: LocalDate, val mark: OccurrenceMark, val text: String)

    /** 기본 일정과 구분 항목의 일정(대신하거나 더하는 일정)을 모두 */
    fun allSchedules(activity: Activity): List<ActivitySchedule> =
        activity.schedules + activity.trackGroups.flatMap { group ->
            group.tracks.flatMap { it.overrides.schedules }
        }

    fun schedule(activity: Activity, scheduleId: String?): ActivitySchedule? =
        scheduleId?.let { id -> allSchedules(activity).firstOrNull { it.id == id } }

    /** 그 일정의 [date] 회차(원래 시작 날짜)에 붙은 예외. 반복 일정이 아니면 null */
    fun exceptionOn(schedule: ActivitySchedule?, date: LocalDate?): OccurrenceException? {
        if (schedule?.repeat == null || date == null) return null
        return schedule.exceptions.firstOrNull { it.date == date }
    }

    /**
     * 반복 일정의 오늘부터의 바뀐 회차 · 취소한 회차(날짜 순, [limit]개까지). 고친 회차는 바꾼 시각(없으면 일정의 시각)과
     * 바꾼 제목 · 장소를 적고, 취소한 회차는 원래 날짜와 시각을 적는다
     */
    fun upcomingNotes(schedule: ActivitySchedule, today: LocalDate, limit: Int = 3): List<Note> {
        if (schedule.repeat == null) return emptyList()
        return schedule.exceptions.filter { !it.date.isBefore(today) }
            .sortedBy { it.date }
            .take(limit)
            .map { exception ->
                val day = exception.date.parenthesizedText(today)
                val start = exception.fromClock ?: schedule.from?.time
                val end = exception.toClock ?: schedule.to?.time
                val time = when {
                    start != null && end != null && schedule.to?.date == schedule.from?.date ->
                        "${start.clockText()} ~ ${end.clockText()}"

                    start != null -> start.clockText()

                    else -> null
                }
                val head = listOfNotNull(day, time).joinToString(" ")
                if (exception.cancelled) {
                    Note(exception.date, OccurrenceMark.Cancelled, head)
                } else {
                    Note(
                        exception.date,
                        OccurrenceMark.Changed,
                        listOfNotNull(
                            head,
                            ActivityLabels.nonEmpty(exception.title),
                            ActivityLabels.placeLine(exception.place),
                            if (exception.onlineUrl != null) "온라인" else null,
                        ).joinToString(" · "),
                    )
                }
            }
    }

    /** 반복 일정에서 [today] 뒤로 남은 바뀜이 있는지 */
    fun hasUpcoming(schedule: ActivitySchedule, today: LocalDate): Boolean =
        schedule.repeat != null && schedule.exceptions.any { !it.date.isBefore(today) }

    /** 아직 끝나지 않은 쉬는 날(이른 순). 반복 일정이 없는 활동에는 쉬는 날이 아무것도 바꾸지 않아 빈 목록이다 */
    fun upcomingHolidays(
        holidays: List<ActivityHoliday>,
        schedules: List<ActivitySchedule>,
        today: LocalDate,
    ): List<ActivityHoliday> {
        if (schedules.none { it.repeat != null }) return emptyList()
        return holidays.filter { !it.last.isBefore(today) }.sortedBy { it.from }
    }

    /** 쉬는 날의 날짜 글: `12월 24일 (목)` · `12월 24일 (목) ~ 12월 26일 (토)`, 이름이 있으면 ` · 추석 연휴` */
    fun holidayText(holiday: ActivityHoliday, today: LocalDate): String {
        val from = holiday.from.parenthesizedText(today)
        val range = if (holiday.last == holiday.from) {
            from
        } else {
            "$from ~ ${holiday.last.parenthesizedText(today)}"
        }
        return listOfNotNull(range, ActivityLabels.nonEmpty(holiday.name)).joinToString(" · ")
    }

    /** [date]가 쉬는 날이면 그 쉬는 날 */
    fun holidayOn(holidays: List<ActivityHoliday>, date: LocalDate): ActivityHoliday? =
        holidays.firstOrNull { it.contains(date) }

    /** [from]부터 [to]까지(그날 포함)의 취소한 회차: 일정과 그 회차의 원래 날짜 */
    fun cancelledBetween(
        activity: Activity,
        from: LocalDate,
        to: LocalDate,
    ): List<Pair<ActivitySchedule, OccurrenceException>> = allSchedules(activity)
        .filter { it.repeat != null }
        .flatMap { schedule ->
            schedule.exceptions.filter {
                it.cancelled && !it.date.isBefore(from) && !it.date.isAfter(to)
            }.map { schedule to it }
        }
}
