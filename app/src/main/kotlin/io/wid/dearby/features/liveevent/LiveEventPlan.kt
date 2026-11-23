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

/** 시각을 안 내 일정 한 줄. [card]는 이 줄이 속한 칸(한 활동의 칸이 여럿이면 줄마다 다르다) */
data class TimedEntry(
    val entry: TimetableEntry,
    val start: Instant,
    val end: Instant,
    val card: TodayCard,
)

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

/** 첫 일정보다 이만큼 먼저 띄운다(2026-11-17 결정: 30분 전) */
val LEAD: Duration = Duration.ofMinutes(30)

/** 한 번에 띄우는 길이의 위쪽 한계. 이보다 긴 날은 30분 이상 빈 시간에서 끝내고 다음 일정 [LEAD] 전에 다시 띄운다 */
val MAX_WINDOW: Duration = Duration.ofHours(8)

/** 창을 끝낼 수 있는 빈 시간의 길이(이만큼 이상 비어야 한다) */
val MIN_GAP: Duration = Duration.ofMinutes(30)

/** 끝난 뒤 "끝났어요"를 보이는 시간 */
val ENDED_SHOWN: Duration = Duration.ofMinutes(10)

private class Span(
    val card: TodayCard,
    val start: Instant,
    val end: Instant,
    val entries: List<TimedEntry>,
)

/**
 * 사용자가 홈 "오늘" 카드에서 고른 것(그날 한정). [pinned]는 "잠금 화면에 띄우기"로 1시간 전 규칙과 상관없이 바로 띄우는 활동,
 * [dismissed]는 "그만 띄우기"로 내려서 그날은 저절로 다시 띄우지 않는 활동이다
 */
data class LivePins(
    val date: String = "",
    val pinned: Set<String> = emptySet(),
    val dismissed: Set<String> = emptySet(),
)

/**
 * 오늘 카드(`GET /v1/timetables/me/today`)로 [now]에 보일 것을 정한다. 서버의 `state` · `current` · `next`는 받은 순간의 값이라 쓰지 않고
 * 칸의 `entries`(그날의 내 일정 전부) · `from` · `to`로 다시 센다(앱이 닫혀 있어도 경계마다 고치려고).
 * 대상이 여럿이면 [pins]로 띄우기를 고른 것을 먼저, 다음에 진행 중인 것, 곧 시작하는 것(가장 먼저), 방금 끝난 것 순으로 하나만 고른다(계약).
 * 띄우기를 고른 활동은 시작 1시간 전 규칙과 상관없이 보이고, 그만 띄우기를 고른 활동은 저절로 보이지 않는다.
 * 취소한 회차와 시각을 모르는 칸은 뺀다
 */
fun planLiveEvent(
    cards: List<TodayCard>,
    date: LocalDate?,
    now: Instant,
    pins: LivePins = LivePins(),
): LiveEventPlan {
    if (date == null ||
        date != now.atZone(SeoulZone).toLocalDate()
    ) {
        return LiveEventPlan(null, null)
    }
    val today = date.toString()
    val pinned = if (pins.date == today) pins.pinned else emptySet()
    val dismissed = if (pins.date == today) pins.dismissed else emptySet()
    // 활동마다 하나로 묶는다(iOS `plans` · 웹 `livePlans`와 같게): 한 활동의 칸이 하루에 여럿이어도 첫 일정 30분 전부터 마지막 일정이 끝날 때까지가 한 창이라
    // 칸 사이 빈 시간에 카드가 사라지지도 "시작 전"으로 돌아가지도 않는다(8시간을 넘는 날만 30분 이상 빈 시간에서 나눈다)
    val spans = cards.filter { !it.block.cancelled }.groupBy { it.block.activityId }
        .values.flatMap { spans(it, date) }
    val shown = spans.mapNotNull { span ->
        val id = span.card.block.activityId
        val chosen = id in pinned
        if (id in dismissed && !chosen) return@mapNotNull null
        val phase = when {
            now >= span.start && now < span.end -> LivePhase.Live
            now < span.start && (chosen || now >= span.start - LEAD) -> LivePhase.Before
            now >= span.end && now < span.end + ENDED_SHOWN -> LivePhase.Ended
            else -> null
        } ?: return@mapNotNull null
        Triple(span, phase, chosen)
    }
    val pick = shown.sortedWith(
        compareBy<Triple<Span, LivePhase, Boolean>> { !it.third }
            .thenBy {
                if (it.second ==
                    LivePhase.Live
                ) {
                    0
                } else if (it.second == LivePhase.Before) {
                    1
                } else {
                    2
                }
            }
            .thenBy {
                if (it.second ==
                    LivePhase.Ended
                ) {
                    -it.first.end.toEpochMilli()
                } else {
                    it.first.start.toEpochMilli()
                }
            },
    ).firstOrNull()
    val view = pick?.let { view(it.first, it.second, now) }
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
                // 한 활동의 칸이 여럿이면 지금(없으면 다음) 줄이 속한 칸으로 그린다
                card = (current ?: next)?.card ?: span.card,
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

// 칸의 오늘 몫(창 하나가 알림 한 번이다). 시간표가 있으면 첫 줄의 시작부터 마지막 줄의 끝까지인데 [MAX_WINDOW]보다 길면
// [MIN_GAP] 이상 빈 시간에서 나눈다(없으면 8시간째 줄에서). 없으면 칸의 시각(여러 날에 걸친 칸은 오늘 안으로 자른다)이고 8시간을 넘지 않는다
private fun spans(group: List<TodayCard>, date: LocalDate): List<Span> {
    val timed = group.flatMap { card -> timedEntries(card) }.sortedBy { it.start }
    // 줄이 없는 칸(전체 시간만 있는 칸)은 따로 칸 시각으로 창을 만든다
    val bare = group.filter { card -> card.block.entries.none { it.startAt != null } }
        .flatMap { blockSpans(it, date) }
    return (if (timed.isEmpty()) emptyList() else windows(timed)) + bare
}

private fun timedEntries(card: TodayCard): List<TimedEntry> =
    card.block.entries.mapNotNull { entry ->
        val start = entry.startAt?.instant() ?: return@mapNotNull null
        val end = entry.endAt?.instant() ?: return@mapNotNull null
        TimedEntry(entry, start, end, card).takeIf { end > start }
    }

private fun blockSpans(card: TodayCard, date: LocalDate): List<Span> {
    val block = card.block
    val dayStart = date.atStartOfDay(SeoulZone).toInstant()
    val dayEnd = date.plusDays(1).atStartOfDay(SeoulZone).toInstant()
    val from = block.from ?: return emptyList()
    val start = when {
        from.date < date -> dayStart
        from.date == date -> from.instant() ?: return emptyList()
        else -> return emptyList()
    }
    val to = block.to
    val end = when {
        to == null || to.date > date -> dayEnd
        to.date == date -> to.instant() ?: dayEnd
        else -> return emptyList()
    }
    val capped = minOf(end, start + MAX_WINDOW)
    return listOfNotNull(Span(card, start, capped, emptyList()).takeIf { capped > start })
}

private fun windows(entries: List<TimedEntry>): List<Span> {
    // i번째 줄 끝과 다음 줄 시작 사이의 빈 시간
    fun gap(i: Int) = Duration.between(entries[i].end, entries[i + 1].start)
    val result = mutableListOf<Span>()
    var first = 0
    while (first < entries.size) {
        val start = entries[first].start
        var last = first
        while (last + 1 < entries.size) {
            if (Duration.between(start, entries[last + 1].end) > MAX_WINDOW) break
            last++
        }
        if (last + 1 < entries.size) {
            // 남은 줄이 있으면 [MIN_GAP] 이상 빈 시간에서 끝낸다. 그런 자리가 없으면 8시간 안의 마지막 줄에서 끝낸다
            var cut = last
            while (cut > first && gap(cut) < MIN_GAP) cut--
            if (gap(cut) >= MIN_GAP) last = cut
        }
        val window = entries.subList(first, last + 1)
        result += Span(window.first().card, window.first().start, window.maxOf { it.end }, window)
        first = last + 1
    }
    return result
}

private fun ActivityMoment.instant(): Instant? =
    time?.let { date.atTime(it).atZone(SeoulZone).toInstant() }

/** 서울 시각의 `HH:mm` */
fun Instant.clock(): String = atZone(SeoulZone).toLocalTime().clockText()
