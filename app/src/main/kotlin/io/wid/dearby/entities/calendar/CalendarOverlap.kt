package io.wid.dearby.entities.calendar

import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.ActivityHoliday
import io.wid.dearby.entities.activity.ActivityMoment
import io.wid.dearby.entities.activity.ActivityRange
import io.wid.dearby.entities.activity.ActivitySchedule
import io.wid.dearby.entities.activity.ActivityTimeline
import io.wid.dearby.entities.activity.ExpandedOccurrence
import io.wid.dearby.entities.activity.ScheduleOccurrences
import io.wid.dearby.entities.activity.SchedulePhase
import io.wid.dearby.shared.lib.SeoulZone
import java.time.Instant
import java.time.LocalDate

// "내 캘린더와 겹치는지 보기"(계약 product/02-states-policies.md): 활동의 시간과 기기 캘린더의 개인 일정이 겹치는지 가린다.
// 화면 · 기기와 상관없는 순수 함수만 둔다(기기 일정을 읽는 일은 features/calendaroverlap). iOS와 같은 규칙이다:
// - 겹침: 두 구간 [s1, e1) · [s2, e2)가 s1 < e2 && s2 < e1이면 겹친다. 끝과 시작이 같으면 겹치지 않는다
// - 비교 대상: 이벤트는 전체 시간, 프로그램은 아직 지나지 않은 일정(회차). 일정 데이터는 일정 카드가 쓰는 것(고른 트랙으로 해석한
//   타임라인의 일정 = 공통 일정과 자기 트랙의 일정)을 그대로 쓴다. 시간표 항목은 비교하지 않는다
// - 세지 않는 개인 일정: 종일 · 거절 · 한가함(기기 쪽에서 읽을 때 거른다)과 Dearby에서 내보낸 같은 활동의 항목

/** 한 구간 [start, end)의 에포크 밀리초. 끝이 없는 일정은 길이 0이다 */
data class TimeSpan(val start: Long, val end: Long)

/** 비교할 활동의 회차 하나. [title]은 일정 제목(일정이 없는 이벤트는 활동 이름) */
data class ActivitySpan(val span: TimeSpan, val date: LocalDate, val title: String)

/** 기기 캘린더의 개인 일정 하나(펼친 회차). 시각은 에포크 밀리초 */
data class PersonalEvent(val eventId: Long, val title: String, val span: TimeSpan)

/** 활동 쪽에서 가린 것: 비교할 회차들과, 같은 활동에서 내보낸 항목을 알아보는 데 쓰는 id들 */
data class OverlapPlan(
    val activityId: String,
    /** 이 활동의 일정 · 선발 일정 id. 내보낸 캘린더 항목의 UID(`schedule-{일정 id}@…`)에 들어 있다 */
    val scheduleIds: Set<String>,
    val spans: List<ActivitySpan>,
    /** 갈리는 구분을 다 고르지 않아 일정을 가렸다(비교할 일정이 없는 까닭이 이것이면 구분 고르기를 안내한다) */
    val datesHidden: Boolean,
)

/** 겹친 활동 회차 또는 개인 일정 하나(제목과 서울 시각 구간) */
data class OverlapItem(val title: String, val span: TimeSpan)

/** 겹치는 날 하나: 그날 겹친 활동 회차들과 겹친 개인 일정들(시작 순) */
data class OverlapDay(
    val date: LocalDate,
    val occurrences: List<OverlapItem>,
    val events: List<OverlapItem>,
)

data class OverlapResult(
    /** 비교한 회차 수 */
    val compared: Int,
    /** 개인 일정과 겹친 회차 수 */
    val overlapped: Int,
    /** 겹치는 날(서울 날짜, 오름차순) */
    val days: List<OverlapDay>,
)

object CalendarOverlap {
    /** 활동 일정이 서울 날짜 · 시각이라 기기 시간대와 상관없이 서울로 센다 */
    private val Zone = SeoulZone

    // 끝이 없는 반복의 한도(오늘부터 1년), 횟수로만 끝나는 반복의 한도(10년)
    private const val OPEN_REPEAT_DAYS = 365L
    private const val COUNTED_REPEAT_DAYS = 3660L

    /** 두 구간이 겹치는지: s1 < e2 && s2 < e1 (끝과 시작이 같으면 겹치지 않는다) */
    fun overlaps(a: TimeSpan, b: TimeSpan): Boolean = a.start < b.end && b.start < a.end

    /**
     * 활동 상세가 받은 것으로 비교 계획을 세운다: [timeline]은 일정 카드가 쓰는 타임라인(고른 트랙으로 해석한 일정),
     * [holidays]는 활동의 쉬는 날, [now]는 누른 시각. 프로그램의 종류가 이벤트(`mode == "EVENT"`)인지는 [activity]에서 본다
     */
    fun plan(
        activity: Activity,
        timeline: ActivityTimeline,
        holidays: List<ActivityHoliday>,
        now: Instant,
    ): OverlapPlan {
        val stageIds = timeline.selection.stages.flatMap { stage ->
            stage.steps.map { it.scheduleId } + listOfNotNull(stage.announcement?.scheduleId)
        }
        return OverlapPlan(
            activityId = activity.id,
            scheduleIds = (
                activity.schedules.map { it.id } + timeline.schedules.map { it.id } +
                    stageIds
                ).toSet(),
            spans = spans(
                event = activity.program.mode == "EVENT",
                schedules = timeline.schedules,
                period = timeline.period,
                periodTitle = activity.name,
                holidays = holidays,
                now = now,
            ),
            datesHidden = timeline.datesHidden,
        )
    }

    /**
     * 비교할 활동의 회차들. [event]면(프로그램의 종류가 이벤트) 일정 전체(없으면 활동 기간)를, 아니면 아직 지나지 않은 일정(회차)만 센다.
     * 취소한 회차와 쉬는 날은 빠진다. 날짜 없는 일정(`dateLabel`뿐)은 놓을 수 없어 뺀다
     */
    fun spans(
        event: Boolean,
        schedules: List<ActivitySchedule>,
        period: ActivityRange?,
        periodTitle: String,
        holidays: List<ActivityHoliday>,
        now: Instant,
    ): List<ActivitySpan> {
        val dated = schedules.filter { it.phase == SchedulePhase.Activity && it.from != null }
        val today = now.atZone(Zone).toLocalDate()
        val all = dated.flatMap { schedule ->
            val first = schedule.from?.date ?: return@flatMap emptyList()
            val range = if (event) {
                first to bound(schedule, today)
            } else {
                today to
                    bound(schedule, today)
            }
            ScheduleOccurrences.occurrencesIn(listOf(schedule), holidays, range.first, range.second)
        }.filterNot { it.cancelled }.map { it.toSpan() }
        val spans = if (event &&
            dated.isEmpty()
        ) {
            listOfNotNull(periodSpan(period, periodTitle))
        } else {
            all
        }
        return spans
            .filter { event || it.span.end > now.toEpochMilli() }
            .distinct()
            .sortedWith(compareBy({ it.span.start }, { it.span.end }))
    }

    /**
     * 활동 회차와 겹치는 개인 일정. 겹친 개인 일정마다 한 번만 나오고 시작 순이다.
     * [personal]은 종일 · 거절 · 한가함을 이미 거른 것이다
     */
    fun candidates(spans: List<ActivitySpan>, personal: List<PersonalEvent>): List<PersonalEvent> =
        personal.filter { event -> spans.any { overlaps(it.span, event.span) } }

    /** [spans]와 [events](Dearby에서 내보낸 항목을 이미 뺀 것)로 결과를 만든다 */
    fun result(spans: List<ActivitySpan>, events: List<PersonalEvent>): OverlapResult {
        val overlapped = mutableSetOf<ActivitySpan>()
        val occurrences = sortedMapOf<LocalDate, MutableSet<ActivitySpan>>()
        val personal = sortedMapOf<LocalDate, MutableSet<PersonalEvent>>()
        events.forEach { event ->
            spans.forEach { span ->
                if (!overlaps(span.span, event.span)) return@forEach
                overlapped += span
                overlapDates(span.span, event.span).forEach { date ->
                    occurrences.getOrPut(date) { linkedSetOf() } += span
                    personal.getOrPut(date) { linkedSetOf() } += event
                }
            }
        }
        val order = compareBy<OverlapItem>({ it.span.start }, { it.span.end })
        return OverlapResult(
            compared = spans.size,
            overlapped = overlapped.size,
            days = occurrences.map { (date, spansOfDay) ->
                OverlapDay(
                    date = date,
                    occurrences = spansOfDay.map {
                        OverlapItem(it.title, it.span)
                    }.sortedWith(order),
                    events = personal.getValue(date).map {
                        OverlapItem(it.title, it.span)
                    }.sortedWith(order),
                )
            },
        )
    }

    /**
     * 캘린더 항목이 같은 활동에서 내보낸 것인지(서버 docs/api/calendar-feed.md "ics의 모양"). 서버의 ics는 `UID`에
     * `schedule-{일정 id}@…` · `activity-{활동 id}@…` · `recruitment-end-{활동 id}@…` · `assignment-due-{활동 id}-…`를 쓰고
     * 설명에 "활동 페이지: {주소}/activities/{활동 id}"를 적는다(`URL` 칸은 기기 캘린더 제공자에 없다). UID는 [uid]
     * (`CalendarContract.Events.UID_2445`), 설명은 [description]
     */
    fun isFromActivity(
        uid: String?,
        description: String?,
        activityId: String,
        scheduleIds: Set<String>,
    ): Boolean {
        val id = activityId.lowercase()
        if (uid != null) {
            val lower = uid.lowercase()
            if (lower.contains(id) ||
                scheduleIds.any { lower.contains(it.lowercase()) }
            ) {
                return true
            }
        }
        // 활동 id 뒤에 글자가 더 이어지면 다른 id이므로 센다
        return description != null &&
            Regex("/activities/${Regex.escape(id)}(?![0-9a-zA-Z-])", RegexOption.IGNORE_CASE)
                .containsMatchIn(description)
    }

    // 일정에서 펼칠 마지막 날: 끝 날짜가 있으면 그날, 끝이 없는 반복은 오늘부터 1년, 횟수로만 끝나는 반복은 10년
    private fun bound(schedule: ActivitySchedule, today: LocalDate): LocalDate {
        val repeat = schedule.repeat
        val start = schedule.from?.date ?: today
        return when {
            repeat == null -> (schedule.to?.date ?: start)
            repeat.until != null -> repeat.until
            repeat.count != null -> maxOf(start, today).plusDays(COUNTED_REPEAT_DAYS)
            else -> maxOf(start, today).plusDays(OPEN_REPEAT_DAYS)
        }
    }

    private fun ExpandedOccurrence.toSpan(): ActivitySpan =
        ActivitySpan(span(from, to), date, title)

    private fun periodSpan(period: ActivityRange?, title: String): ActivitySpan? {
        val from = period?.from ?: return null
        return ActivitySpan(span(from, period.to), from.date, title)
    }

    // 시작 · 끝 시각이 모두 있으면 [시작, 끝). 끝이 있는데 한쪽 시각이 없으면 종일 [시작 날 0시, 끝 날 다음 날 0시)(서버 ics와 같다).
    // 끝이 없으면 시각이 있을 때 [t, t), 없으면 그날 하루. 끝이 시작보다 앞서면 시작과 같게 본다
    private fun span(from: ActivityMoment, to: ActivityMoment?): TimeSpan {
        val startTime = from.time
        val endTime = to?.time
        if (to != null && (startTime == null || endTime == null)) {
            return allDay(from.date, to.date)
        }
        if (startTime == null) return allDay(from.date, from.date)
        val start = from.date.atTime(startTime).atZone(Zone).toInstant().toEpochMilli()
        val end = if (to != null && endTime != null) {
            to.date.atTime(endTime).atZone(Zone).toInstant().toEpochMilli()
        } else {
            start
        }
        return TimeSpan(start, maxOf(start, end))
    }

    private fun allDay(first: LocalDate, last: LocalDate): TimeSpan {
        val start = first.atStartOfDay(Zone).toInstant().toEpochMilli()
        val end = last.plusDays(1).atStartOfDay(Zone).toInstant().toEpochMilli()
        return TimeSpan(start, maxOf(start, end))
    }

    // 겹친 구간이 걸친 서울 날짜들. 길이 0이면 그 순간의 날짜 하나다
    private fun overlapDates(a: TimeSpan, b: TimeSpan): List<LocalDate> {
        val start = maxOf(a.start, b.start)
        val end = minOf(a.end, b.end)
        val first = Instant.ofEpochMilli(start).atZone(Zone).toLocalDate()
        val last = if (end > start) {
            Instant.ofEpochMilli(end - 1).atZone(Zone).toLocalDate()
        } else {
            first
        }
        return generateSequence(first) {
            it.plusDays(1).takeIf { next -> !next.isAfter(last) }
        }.toList()
    }
}
