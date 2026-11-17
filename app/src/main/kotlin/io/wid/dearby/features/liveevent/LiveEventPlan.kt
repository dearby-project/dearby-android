package io.wid.dearby.features.liveevent

import io.wid.dearby.entities.activity.ActivityMoment
import io.wid.dearby.entities.timetable.TimetableEntry
import io.wid.dearby.entities.timetable.TodayCard
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.clockText
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** 진행 중 알림이 보이는 때(계약 02 "잠금 화면의 진행 중 표시") */
enum class LivePhase {
    /** 첫 일정 시작 1시간 전부터 시작까지 */
    Before,

    /** 시작부터 마지막 일정이 끝날 때까지 */
    Live,

    /** 끝난 뒤 잠시([ENDED_SHOWN]) */
    Ended,
}

/** 시각을 안 내 일정 한 줄 */
data class TimedEntry(val entry: TimetableEntry, val start: Instant, val end: Instant)

/**
 * 지금 띄울 내용. [current]는 진행 중일 때 지금 걸친 줄(일정 사이 빈 시간이면 null), [next]는 다음에 시작하는 줄(시작 전이면 둘째 줄),
 * [first]는 시작 전의 첫 줄이다. [countdownTo]까지 남은 시간을 보인다(시작 전이면 시작, 진행 중이면 다음 줄, 다음이 없으면 끝)
 */
data class LiveEventView(
    val card: TodayCard,
    val phase: LivePhase,
    val start: Instant,
    val end: Instant,
    val entries: List<TimedEntry>,
    val current: TimedEntry?,
    val first: TimedEntry?,
    val next: TimedEntry?,
    val countdownTo: Instant?,
    /** 지나간 마지막 경계(진행 막대를 거기까지 채운다) */
    val passed: Instant,
)

/** 지금 보일 것([view], 없으면 알림을 걷는다)과 다음에 다시 계산할 때([wakeAt], 없으면 오늘은 더 할 일이 없다) */
data class LiveEventPlan(val view: LiveEventView?, val wakeAt: Instant?)

/** 첫 일정보다 이만큼 먼저 띄운다 */
val LEAD: Duration = Duration.ofHours(1)

/** 끝난 뒤 "끝났어요"를 보이는 시간 */
val ENDED_SHOWN: Duration = Duration.ofMinutes(10)

private class Span(
    val card: TodayCard,
    val start: Instant,
    val end: Instant,
    val entries: List<TimedEntry>,
)

/**
 * 오늘 카드(`GET /v1/timetables/me/today`)로 [now]에 보일 것을 정한다. 서버의 `state` · `current` · `next`는 받은 순간의 값이라 쓰지 않고
 * 칸의 `entries`(그날의 내 일정 전부) · `from` · `to`로 다시 센다(앱이 닫혀 있어도 경계마다 고치려고).
 * 대상이 여럿이면 진행 중인 것, 곧 시작하는 것(가장 먼저), 방금 끝난 것 순으로 하나만 고른다(계약). 취소한 회차와 시각을 모르는 칸은 뺀다
 */
fun planLiveEvent(cards: List<TodayCard>, date: LocalDate?, now: Instant): LiveEventPlan {
    if (date == null ||
        date != now.atZone(SeoulZone).toLocalDate()
    ) {
        return LiveEventPlan(null, null)
    }
    val spans = cards.mapNotNull { span(it, date) }
    val live = spans.filter { now >= it.start && now < it.end }.minByOrNull { it.start }
    val before = spans.filter { now >= it.start - LEAD && now < it.start }.minByOrNull { it.start }
    val ended = spans.filter { now >= it.end && now < it.end + ENDED_SHOWN }.maxByOrNull { it.end }
    val view = when {
        live != null -> view(live, LivePhase.Live, now)
        before != null -> view(before, LivePhase.Before, now)
        ended != null -> view(ended, LivePhase.Ended, now)
        else -> null
    }
    val wakeAt = spans.flatMap { span ->
        listOf(span.start - LEAD, span.start, span.end, span.end + ENDED_SHOWN) +
            span.entries.flatMap { listOf(it.start, it.end) }
    }.filter { it > now }.minOrNull()
    return LiveEventPlan(view, wakeAt)
}

private fun view(span: Span, phase: LivePhase, now: Instant): LiveEventView {
    val entries = span.entries
    return when (phase) {
        LivePhase.Before -> LiveEventView(
            card = span.card,
            phase = phase,
            start = span.start,
            end = span.end,
            entries = entries,
            current = null,
            first = entries.firstOrNull(),
            next = entries.getOrNull(1),
            countdownTo = span.start,
            passed = span.start,
        )

        LivePhase.Live -> {
            val current = entries.lastOrNull { now >= it.start && now < it.end }
            val next = entries.firstOrNull { it.start > now }
            val passed = (entries.flatMap { listOf(it.start, it.end) } + span.start)
                .filter { it <= now }.maxOrNull() ?: span.start
            LiveEventView(
                card = span.card,
                phase = phase,
                start = span.start,
                end = span.end,
                entries = entries,
                current = current,
                first = null,
                next = next,
                countdownTo = next?.start ?: span.end,
                passed = passed,
            )
        }

        LivePhase.Ended -> LiveEventView(
            card = span.card,
            phase = phase,
            start = span.start,
            end = span.end,
            entries = entries,
            current = null,
            first = null,
            next = null,
            countdownTo = null,
            passed = span.end,
        )
    }
}

// 칸의 오늘 몫. 시간표가 있으면 첫 줄의 시작부터 마지막 줄의 끝까지, 없으면 칸의 시각(여러 날에 걸친 칸은 오늘 안으로 자른다)
private fun span(card: TodayCard, date: LocalDate): Span? {
    val block = card.block
    if (block.cancelled) return null
    val entries = block.entries.mapNotNull { entry ->
        val start = entry.startAt?.instant() ?: return@mapNotNull null
        val end = entry.endAt?.instant() ?: return@mapNotNull null
        TimedEntry(entry, start, end).takeIf { end > start }
    }.sortedBy { it.start }
    if (entries.isNotEmpty()) {
        return Span(card, entries.first().start, entries.maxOf { it.end }, entries)
    }
    val dayStart = date.atStartOfDay(SeoulZone).toInstant()
    val dayEnd = date.plusDays(1).atStartOfDay(SeoulZone).toInstant()
    val from = block.from ?: return null
    val start = when {
        from.date < date -> dayStart
        from.date == date -> from.instant() ?: return null
        else -> return null
    }
    val to = block.to
    val end = when {
        to == null || to.date > date -> dayEnd
        to.date == date -> to.instant() ?: dayEnd
        else -> return null
    }
    return Span(card, start, end, emptyList()).takeIf { end > start }
}

private fun ActivityMoment.instant(): Instant? =
    time?.let { date.atTime(it).atZone(SeoulZone).toInstant() }

/** 서울 시각의 `HH:mm` */
fun Instant.clock(): String = atZone(SeoulZone).toLocalTime().clockText()
