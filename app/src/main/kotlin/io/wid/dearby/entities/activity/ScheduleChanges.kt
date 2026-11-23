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

/** 회차 하나의 바뀜 */
enum class OccurrenceMark { Changed, Cancelled }

/**
 * 바뀐 일정 · 취소된 일정 · 보강 · 쉬는 날의 판정과 글. 일정 카드 · 시간표 · 내 시간표 · 홈의 오늘이 같은 글을 쓴다:
 * 고친 회차는 "바뀐 일정", 취소한 회차는 "취소", 보강 표시가 붙은 일정은 "보강", 쉬는 날은 "쉬는 날"
 */
object ScheduleChanges {
    const val CHANGED = "바뀐 일정"

    /** 일정 카드의 바뀐 회차 줄 배지(웹 docs/flows/activity.md "바뀐 일정") */
    const val CHANGED_SHORT = "바뀜"
    const val CANCELLED = "취소"
    const val MAKEUP = "보강"
    const val HOLIDAY = "쉬는 날"

    /** 다가오는 회차 하나의 바뀜 한 줄. [text]는 날짜 · 시각(바꾼 시각), 바꾼 제목 · 장소를 가운뎃점으로 이은 글 */
    data class Note(
        val date: LocalDate,
        val mark: OccurrenceMark,
        val text: String,
        /** 그 회차의 일정 id(고친 회차를 누르면 일정 상세 시트) */
        val scheduleId: String? = null,
    )

    /** 기본 일정과 구분 항목의 일정(대신하거나 더하는 일정)을 모두 */
    fun allSchedules(activity: Activity): List<ActivitySchedule> =
        activity.schedules + activity.trackGroups.flatMap { group ->
            group.tracks.flatMap { it.overrides.schedules }
        }

    fun schedule(activity: Activity, scheduleId: String?): ActivitySchedule? =
        scheduleId?.let { id -> allSchedules(activity).firstOrNull { it.id == id } }

    /**
     * 반복 일정의 오늘부터의 바뀐 회차 · 취소한 회차(날짜 순, [limit]개까지). 고친 회차는 날짜 · 제목 · 바뀐 시각 · 바꾼 장소 ·
     * `접속 링크 바뀜`을, 취소한 회차는 날짜와 일정 제목을 적는다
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
                // 웹 docs/flows/activity.md "바뀐 일정"과 같은 차례: 취소는 날짜 · 일정 제목, 고친 회차는 날짜 · 제목(바꿨으면 새 제목) ·
                // 바뀐 시각 · 바뀐 장소 · "접속 링크 바뀜"
                if (exception.cancelled) {
                    Note(
                        exception.date,
                        OccurrenceMark.Cancelled,
                        "$day · ${schedule.title}",
                        schedule.id,
                    )
                } else {
                    val changedTime = time.takeIf {
                        exception.fromClock != null || exception.toClock != null
                    }
                    Note(
                        exception.date,
                        OccurrenceMark.Changed,
                        listOfNotNull(
                            day,
                            ActivityLabels.nonEmpty(exception.title) ?: schedule.title,
                            changedTime,
                            ActivityLabels.placeLine(exception.place),
                            if (SchedulePlaces.isOnline(exception.online, exception.onlineUrl)) {
                                "접속 링크 바뀜"
                            } else {
                                null
                            },
                        ).joinToString(" · "),
                        schedule.id,
                    )
                }
            }
    }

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
}
