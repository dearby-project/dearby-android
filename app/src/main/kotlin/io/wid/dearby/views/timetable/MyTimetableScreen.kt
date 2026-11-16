package io.wid.dearby.views.timetable

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityHoliday
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivitySchedule
import io.wid.dearby.entities.activity.OccurrenceMark
import io.wid.dearby.entities.activity.ScheduleChanges
import io.wid.dearby.entities.activity.ScheduleNotes
import io.wid.dearby.entities.activity.ScheduleNotesStore
import io.wid.dearby.entities.activity.ui.OccurrenceMarkBadge
import io.wid.dearby.entities.timetable.MyTimetable
import io.wid.dearby.entities.timetable.TimetableApi
import io.wid.dearby.entities.timetable.TimetableBlock
import io.wid.dearby.entities.timetable.TimetableEntry
import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.ActivityDayHeader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * 내 시간표(이번 주, 홈의 "오늘 시간표", 서버 timetable.md "내 시간표"): 월요일부터 일요일까지 `GET /v1/timetables/me?from=&to=`의 칸을 날마다
 * 묶어 보인다(여러 날에 걸친 칸은 그 주의 걸친 날마다). 칸은 활동 이름 · 일정 · 시각 · 장소, 다른 칸과 겹치면 `겹쳐요`, 그 아래 그날의 내 일정
 * (고를 시간대는 제목 없이 "고를 항목 n개 · 고르기"). 칸을 누르면 그 활동의 시간표(내 일정), 고르기는 전체로 간다. 앞뒤 주로 넘길 수 있다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyTimetableScreen(
    api: TimetableApi,
    scheduleNotes: ScheduleNotesStore,
    onOpenTimetable: (activityId: String, choose: Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val now by rememberNow()
    val today = seoulToday(now)
    var weekOffset by rememberSaveable { mutableStateOf(0) }
    val monday = today.with(
        TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY),
    ).plusWeeks(weekOffset.toLong())
    val sunday = monday.plusDays(6)
    var data by remember { mutableStateOf<MyTimetable?>(null) }
    var failed by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val notes by scheduleNotes.notes.collectAsState()

    suspend fun load() {
        loading = true
        failed = false
        try {
            data = api.myTimetable(monday, sunday).also { week ->
                // 칸의 활동마다 바뀐 회차 · 취소한 회차 · 보강 · 쉬는 날을 맞춰 본다
                scheduleNotes.refresh(week.blocks.map { it.activityId })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        } finally {
            loading = false
        }
    }
    LaunchedEffect(monday) {
        data = null
        load()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.my_timetable_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // 주 넘기기: ‹ 11월 16일 (월) ~ 11월 22일 (일) ›
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { weekOffset-- }) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.my_timetable_previous_week),
                    )
                }
                Text(
                    "${monday.parenthesizedText(today)} ~ ${sunday.parenthesizedText(today)}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                IconButton(onClick = { weekOffset++ }) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.my_timetable_next_week),
                    )
                }
            }
            val blocks = data?.blocks
            when {
                loading && blocks == null -> {
                    val label = stringResource(R.string.loading)
                    Box(
                        Modifier.fillMaxSize().semantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                }

                failed && blocks == null -> DearbyEmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = stringResource(R.string.my_timetable_failed),
                    modifier = Modifier.fillMaxSize(),
                    actionLabel = stringResource(R.string.retry),
                    onAction = { scope.launch { load() } },
                )

                blocks.isNullOrEmpty() -> DearbyEmptyState(
                    icon = Icons.Outlined.EventNote,
                    title = stringResource(R.string.my_timetable_empty),
                    modifier = Modifier.fillMaxSize(),
                )

                else -> WeekList(monday, today, blocks, notes, onOpenTimetable)
            }
        }
    }
}

/** 그 주의 하루에 놓이는 것: 칸, 취소한 회차, 쉬는 날 */
private sealed interface DayEntry {
    data class Block(val block: TimetableBlock) : DayEntry

    data class Cancelled(
        val activityId: String,
        val activityName: String,
        val schedule: ActivitySchedule,
    ) : DayEntry

    data class Holiday(val activityName: String, val holiday: ActivityHoliday) : DayEntry
}

/**
 * 칸 응답에 없는 것(서버 timetable.md: 취소한 회차와 쉬는 날의 회차는 칸이 없다): 그 주에 걸친 칸의 활동 가운데 취소한 회차와
 * 쉬는 날을 날마다 모은다
 */
private fun weekNotes(
    blocks: List<TimetableBlock>?,
    notes: Map<String, ScheduleNotes>,
    monday: LocalDate,
    sunday: LocalDate,
): Map<LocalDate, List<DayEntry>> {
    val ids = blocks.orEmpty().map { it.activityId }.distinct()
    val out = mutableMapOf<LocalDate, MutableList<DayEntry>>()
    ids.mapNotNull { notes[it] }.forEach { note ->
        val activity = note.activity
        ScheduleChanges.cancelledBetween(
            activity,
            monday,
            sunday,
        ).forEach { (schedule, exception) ->
            out.getOrPut(exception.date) { mutableListOf() } +=
                DayEntry.Cancelled(activity.id, activity.name, schedule)
        }
        val holidays = ScheduleChanges.upcomingHolidays(
            note.holidays,
            ScheduleChanges.allSchedules(activity),
            monday,
        )
        (0L..6L).map { monday.plusDays(it) }.forEach { day ->
            ScheduleChanges.holidayOn(holidays, day)?.let {
                out.getOrPut(day) { mutableListOf() } += DayEntry.Holiday(activity.name, it)
            }
        }
    }
    return out
}

@Composable
private fun WeekList(
    monday: LocalDate,
    today: LocalDate,
    blocks: List<TimetableBlock>,
    notes: Map<String, ScheduleNotes>,
    onOpenTimetable: (String, Boolean) -> Unit,
) {
    val extra = weekNotes(blocks, notes, monday, monday.plusDays(6))
    val days = (0L..6L).map { monday.plusDays(it) }.map { day ->
        val dayBlocks = blocks.filter { block ->
            val from = block.from?.date ?: return@filter false
            val to = block.to?.date ?: from
            !day.isBefore(from) && !day.isAfter(to)
        }.map { DayEntry.Block(it) }
        day to (
            extra[day].orEmpty().filterIsInstance<DayEntry.Holiday>() + dayBlocks +
                extra[day].orEmpty().filterIsInstance<DayEntry.Cancelled>()
            )
    }.filter { it.second.isNotEmpty() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        days.forEach { (day, entries) ->
            item(key = "d$day") { ActivityDayHeader(day, today) }
            entries.forEachIndexed { index, entry ->
                item(key = "d$day-$index") {
                    when (entry) {
                        is DayEntry.Block -> BlockCard(
                            day,
                            entry.block,
                            notes[entry.block.activityId],
                            onOpenTimetable,
                        )

                        is DayEntry.Cancelled -> CancelledCard(entry) {
                            onOpenTimetable(entry.activityId, false)
                        }

                        is DayEntry.Holiday -> HolidayLine(entry)
                    }
                }
            }
        }
    }
}

// 칸 하나: 활동 이름 · 일정 제목, 시각 · 장소, 겹침 · 바뀐 일정 · 보강, 그날의 내 일정 줄
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockCard(
    day: LocalDate,
    block: TimetableBlock,
    note: ScheduleNotes?,
    onOpenTimetable: (String, Boolean) -> Unit,
) {
    val entries = block.entries.filter { it.startAt?.date == null || it.startAt.date == day }
    val schedule = note?.let { ScheduleChanges.schedule(it.activity, block.scheduleId) }
    val change = ScheduleChanges.exceptionOn(schedule, block.from?.date)
        ?.takeIf { !it.cancelled }
    // 고친 회차의 제목 · 장소(서버 칸은 일정의 것을 싣는다)
    val shown = block.copy(
        title = ActivityLabels.nonEmpty(change?.title) ?: block.title,
        place = change?.place ?: block.place,
    )
    DearbyCard(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter, vertical = 6.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clickable { onOpenTimetable(block.activityId, false) }
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                listOfNotNull(shown.activityName, shown.title).joinToString(" · "),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            if (block.overlapping || change != null || schedule?.makeup == true) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (change != null) OccurrenceMarkBadge(OccurrenceMark.Changed)
                    if (schedule?.makeup == true) {
                        DearbyBadge(ScheduleChanges.MAKEUP, kind = DearbyBadgeKind.Mint)
                    }
                    if (block.overlapping) {
                        DearbyBadge(
                            stringResource(R.string.timetable_overlap),
                            kind = DearbyBadgeKind.Outline,
                        )
                    }
                }
            }
            blockLine(shown)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            entries.forEach { entry ->
                EntryLine(entry) { onOpenTimetable(block.activityId, true) }
            }
        }
    }
}

// 취소한 회차: 활동 이름 · 일정 제목(줄 그음)과 `취소`, 원래 시각
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CancelledCard(entry: DayEntry.Cancelled, onClick: () -> Unit) {
    val schedule = entry.schedule
    DearbyCard(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter, vertical = 6.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                listOf(entry.activityName, schedule.title).joinToString(" · "),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = TextDecoration.LineThrough,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                OccurrenceMarkBadge(OccurrenceMark.Cancelled)
                val time = listOfNotNull(
                    schedule.from?.time?.clockText(),
                    schedule.to?.time?.clockText(),
                ).joinToString(" ~ ")
                if (time.isNotEmpty()) {
                    Text(
                        time,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = TextDecoration.LineThrough,
                    )
                }
            }
        }
    }
}

// 쉬는 날 한 줄: `○○ 스터디 쉬는 날 · 추석 연휴`
@Composable
private fun HolidayLine(entry: DayEntry.Holiday) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter, vertical = 6.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DearbyBadge(ScheduleChanges.HOLIDAY, kind = DearbyBadgeKind.Outline)
        Text(
            listOfNotNull(
                entry.activityName,
                ActivityLabels.nonEmpty(entry.holiday.name),
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 칸의 시각 · 장소 줄: `10:00 ~ 18:00 · 코엑스` */
internal fun blockLine(block: TimetableBlock): String? = listOfNotNull(
    listOfNotNull(
        block.from?.time?.clockText(),
        block.to?.time?.clockText(),
    ).joinToString(" ~ ").ifEmpty {
        null
    },
    block.place?.let { ActivityLabels.nonEmpty(it.name) ?: ActivityLabels.nonEmpty(it.short) },
).joinToString(" · ").ifEmpty { null }

// 내 일정 한 줄. 고를 시간대는 제목 없이 개수와 고르기
@Composable
internal fun EntryLine(entry: TimetableEntry, onChoose: () -> Unit) {
    val time = listOfNotNull(entry.start?.time, entry.end?.time).joinToString(" ~ ")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            time,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            softWrap = false,
            modifier = Modifier.width(96.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.8f)),
        )
        if (entry.isChoice) {
            Text(
                stringResource(R.string.timetable_choice_count, entry.count ?: 0),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            DearbyMintButton(onClick = onChoose) { Text(stringResource(R.string.timetable_choose)) }
        } else {
            Text(
                entry.item?.title.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (entry.item?.isBreak == true) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
