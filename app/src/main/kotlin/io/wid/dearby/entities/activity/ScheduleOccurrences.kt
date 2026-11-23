package io.wid.dearby.entities.activity

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

// 일정을 달력에 놓을 회차로 펼친다(계약 02 "활동의 시간표"의 프로그램 보기, 서버 activity.md "반복" · "쉬는 날과 회차 예외", 웹 `entities/activity/lib/occurrences`와
// 같은 규칙). 서버의 펼친 회차(`occurrences`)는 오늘부터 92일뿐이라 지난 달 · 먼 달도 그리려고 규칙을 화면이 펼친다: 시작 날짜가 첫 회차,
// 주는 일요일부터, 없는 날은 건너뜀, `count`는 건너뛸 날 · 쉬는 날을 빼기 전에 센다, 쉬는 날에는 반복 회차가 없다.
// "이 일정만" 고친 회차는 바뀐 시각 · 제목 · 장소로, 취소한 회차는 지우지 않고 취소로 둔다

/** 펼친 회차 하나. [date]는 시작 날짜이고 [to]가 있으면 [to]의 날짜까지 걸친다 */
data class ExpandedOccurrence(
    val key: String,
    val scheduleId: String,
    val title: String,
    val date: LocalDate,
    val from: ActivityMoment,
    val to: ActivityMoment?,
    val place: ActivityPlace?,
    /** 온라인 회차인지(링크가 가려져 [onlineUrl]이 null이어도 true) */
    val online: Boolean,
    val onlineUrl: String?,
    val repeating: Boolean,
    /** "이 일정만" 고친 회차 */
    val changed: Boolean,
    /** "이 일정만" 취소한 회차 */
    val cancelled: Boolean,
    /** 보강으로 표시한 일정 */
    val makeup: Boolean,
) {
    /** 걸친 마지막 날 */
    val lastDate: LocalDate get() = to?.date ?: date

    fun covers(day: LocalDate): Boolean = !day.isBefore(date) && !day.isAfter(lastDate)
}

object ScheduleOccurrences {
    /** 펼칠 때 한 일정에서 보는 날의 한도(끝이 없는 매일 반복이 몇 해 전에 시작했어도 멈춘다) */
    private const val SCAN_LIMIT = 3660

    /** 일정들을 [from] ~ [to](서울 날짜, 그날 포함)에 걸친 회차로 펼쳐 시작 순으로 */
    fun occurrencesIn(
        schedules: List<ActivitySchedule>,
        holidays: List<ActivityHoliday>,
        from: LocalDate,
        to: LocalDate,
    ): List<ExpandedOccurrence> = schedules
        .flatMap { expand(it, from, to, holidays) }
        .sortedWith(compareBy({ it.date }, { it.from.time }))

    /**
     * 달력이 먼저 보일 달(계약 "프로그램이 진행 중이면 이번 달, 아니면 시작하는 달"): 오늘이 첫 회차와 마지막 회차 사이면 이번 달,
     * 시작 전이면 첫 날짜의 달, 끝났으면 마지막 날짜의 달. 날짜 있는 일정이 없으면 이번 달
     */
    fun firstMonth(schedules: List<ActivitySchedule>, today: LocalDate): YearMonth {
        val dates = schedules.mapNotNull { schedule ->
            val start = schedule.from?.date ?: return@mapNotNull null
            val end = schedule.repeat?.until
                ?: (if (schedule.repeat != null) LocalDate.MAX else schedule.to?.date)
                ?: start
            start to end
        }
        if (dates.isEmpty()) return YearMonth.from(today)
        val first = dates.minOf { it.first }
        val last = dates.maxOf { it.second }
        return when {
            today.isBefore(first) -> YearMonth.from(first)
            today.isAfter(last) -> YearMonth.from(last)
            else -> YearMonth.from(today)
        }
    }

    private fun expand(
        schedule: ActivitySchedule,
        from: LocalDate,
        to: LocalDate,
        holidays: List<ActivityHoliday>,
    ): List<ExpandedOccurrence> {
        val start = schedule.from ?: return emptyList()
        val length = schedule.to?.let { ChronoUnit.DAYS.between(start.date, it.date) } ?: 0L
        val repeat = schedule.repeat
        if (repeat == null) {
            val last = schedule.to?.date ?: start.date
            if (last.isBefore(from) || start.date.isAfter(to)) return emptyList()
            return listOf(
                ExpandedOccurrence(
                    key = "${schedule.id}:${start.date}",
                    scheduleId = schedule.id,
                    title = schedule.title,
                    date = start.date,
                    from = start,
                    to = schedule.to,
                    place = schedule.place,
                    online = SchedulePlaces.isOnline(schedule.online, schedule.onlineUrl),
                    onlineUrl = schedule.onlineUrl,
                    repeating = false,
                    changed = false,
                    cancelled = false,
                    makeup = schedule.makeup,
                ),
            )
        }
        val changes = schedule.exceptions.associateBy { it.date }
        // 여러 날에 걸친 회차가 범위 앞에서 시작해 걸치는 것도 넣는다
        return repeatDates(repeat, start, from.minusDays(length), to, holidays).map { date ->
            val change = changes[date]
            ExpandedOccurrence(
                key = "${schedule.id}:$date",
                scheduleId = schedule.id,
                title = change?.title?.takeIf { it.isNotBlank() } ?: schedule.title,
                date = date,
                from = ActivityMoment(date, change?.fromClock ?: start.time),
                to = schedule.to?.let {
                    ActivityMoment(date.plusDays(length), change?.toClock ?: it.time)
                },
                place = change?.place ?: schedule.place,
                online = SchedulePlaces.isOnline(schedule.online, schedule.onlineUrl) ||
                    (change != null && SchedulePlaces.isOnline(change.online, change.onlineUrl)),
                onlineUrl = change?.onlineUrl ?: schedule.onlineUrl,
                repeating = true,
                changed = change != null && !change.cancelled,
                cancelled = change?.cancelled ?: false,
                makeup = schedule.makeup,
            )
        }
    }

    private fun repeatDates(
        repeat: ScheduleRepeat,
        startMoment: ActivityMoment,
        from: LocalDate,
        to: LocalDate,
        holidays: List<ActivityHoliday>,
    ): List<LocalDate> {
        val start = startMoment.date
        val end = repeat.until?.takeIf { it.isBefore(to) } ?: to
        val skip = repeat.skipDates.toSet()
        val out = mutableListOf<LocalDate>()
        var counted = 0
        // count가 있으면 첫 회차부터 세야 하고, 없으면 보이는 범위에서 시작해도 된다
        var day = if (repeat.count == null && start.isBefore(from)) from else start
        var i = 0
        while (!day.isAfter(end) && i < SCAN_LIMIT) {
            if (!day.isBefore(start) && onRule(day, repeat, start)) {
                counted++
                val over = repeat.count != null && counted > repeat.count
                if (over) break
                if (!day.isBefore(from) && day !in skip && holidays.none { it.contains(day) }) {
                    out += day
                }
            }
            day = day.plusDays(1)
            i++
        }
        return out
    }

    // 규칙의 회차인 날인지(건너뛸 날 · 끝 · 쉬는 날은 따로 본다)
    private fun onRule(date: LocalDate, repeat: ScheduleRepeat, start: LocalDate): Boolean {
        val interval = maxOf(1, repeat.interval)
        return when (repeat.frequency) {
            RepeatFrequency.Daily -> ChronoUnit.DAYS.between(start, date) % interval == 0L

            RepeatFrequency.Weekly -> {
                val days = repeat.weekdays.ifEmpty { listOf(start.dayOfWeek) }
                if (date.dayOfWeek !in days) return false
                // 주는 일요일부터 센다(WKST=SU)
                val weeks = ChronoUnit.DAYS.between(sunday(start), sunday(date)) / 7
                weeks % interval == 0L
            }

            RepeatFrequency.Monthly -> {
                val months = ChronoUnit.MONTHS.between(YearMonth.from(start), YearMonth.from(date))
                months % interval == 0L && onMonthlyDay(date, repeat, start)
            }

            RepeatFrequency.Yearly -> {
                if ((date.year - start.year) % interval != 0) return false
                if (date.monthValue != (repeat.month ?: start.monthValue)) return false
                onMonthlyDay(date, repeat, start)
            }

            RepeatFrequency.Unknown -> false
        }
    }

    private fun sunday(date: LocalDate): LocalDate =
        date.minusDays((date.dayOfWeek.value % 7).toLong())

    // 매월 · 매년의 날이 맞는지: 날짜(day) 또는 n째 주 요일, 없으면 시작 날짜의 날
    private fun onMonthlyDay(date: LocalDate, repeat: ScheduleRepeat, start: LocalDate): Boolean {
        val monthly = repeat.monthly
        if (monthly != null && monthly.day == null && monthly.nth != null) {
            return isNth(date, monthly.nth, monthly.weekday ?: start.dayOfWeek)
        }
        return date.dayOfMonth == (monthly?.day ?: start.dayOfMonth)
    }

    // 그달의 n째 그 요일인지(n은 1~4, -1은 마지막)
    private fun isNth(date: LocalDate, nth: Int, weekday: DayOfWeek): Boolean {
        if (date.dayOfWeek != weekday) return false
        if (nth == -1) return date.dayOfMonth + 7 > date.lengthOfMonth()
        return (date.dayOfMonth + 6) / 7 == nth
    }
}
