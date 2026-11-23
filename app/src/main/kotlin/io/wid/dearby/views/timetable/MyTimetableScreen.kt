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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.OccurrenceMark
import io.wid.dearby.entities.activity.ScheduleChanges
import io.wid.dearby.entities.activity.SchedulePlaces
import io.wid.dearby.entities.activity.ScheduleSheetTarget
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
import io.wid.dearby.views.activity.ScheduleDetailSheet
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

    suspend fun load() {
        loading = true
        failed = false
        try {
            data = api.myTimetable(monday, sunday)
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

                else -> WeekList(monday, today, blocks, onOpenTimetable)
            }
        }
    }
}

@Composable
private fun WeekList(
    monday: LocalDate,
    today: LocalDate,
    blocks: List<TimetableBlock>,
    onOpenTimetable: (String, Boolean) -> Unit,
) {
    val days = (0L..6L).map { monday.plusDays(it) }.map { day ->
        day to blocks.filter { block ->
            val from = block.from?.date ?: return@filter false
            val to = block.to?.date ?: from
            !day.isBefore(from) && !day.isAfter(to)
        }
    }.filter { it.second.isNotEmpty() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        days.forEach { (day, dayBlocks) ->
            item(key = "d$day") { ActivityDayHeader(day, today) }
            dayBlocks.forEachIndexed { index, block ->
                item(key = "d$day-$index") {
                    if (block.cancelled) {
                        CancelledCard(block) { onOpenTimetable(block.activityId, false) }
                    } else {
                        BlockCard(day, today, block, onOpenTimetable)
                    }
                }
            }
        }
    }
}

/**
 * 칸 하나: 활동 이름 · 일정 제목, 바뀐 일정 · 보강 · 쉬는 날 · 겹침 표시, 시각 · 장소, 그날의 내 일정 줄. 고친 회차의 바꾼 값은 서버가 칸에
 * 이미 넣어 준다(서버 timetable.md "회차 예외")
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockCard(
    day: LocalDate,
    today: LocalDate,
    block: TimetableBlock,
    onOpenTimetable: (String, Boolean) -> Unit,
) {
    val entries = block.entries.filter { it.startAt?.date == null || it.startAt.date == day }
    DearbyCard(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter, vertical = 6.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clickable { onOpenTimetable(block.activityId, false) }
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                listOfNotNull(block.activityName, block.title).joinToString(" · "),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            BlockMarks(block)
            blockTime(block)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            BlockPlaceLine(day, block, today)
            entries.forEach { entry ->
                EntryLine(entry) { onOpenTimetable(block.activityId, true) }
            }
        }
    }
}

/** 칸의 표시 줄: `바뀐 일정` · `보강` · `쉬는 날 · 이름`(쉬는 날과 겹친 따로 추가한 일정) · `겹쳐요`. 없으면 그리지 않는다 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BlockMarks(block: TimetableBlock, overlap: Boolean = true) {
    val holiday = block.holiday
    if (!block.changed && !block.makeup && holiday == null && !(overlap && block.overlapping)) {
        return
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (block.changed) OccurrenceMarkBadge(OccurrenceMark.Changed)
        if (block.makeup) DearbyBadge(ScheduleChanges.MAKEUP, kind = DearbyBadgeKind.Mint)
        if (holiday != null) {
            DearbyBadge(
                listOfNotNull(ScheduleChanges.HOLIDAY, ActivityLabels.nonEmpty(holiday.name))
                    .joinToString(" · "),
                kind = DearbyBadgeKind.Outline,
            )
        }
        if (overlap && block.overlapping) {
            DearbyBadge(
                stringResource(R.string.timetable_overlap),
                kind = DearbyBadgeKind.Outline,
            )
        }
    }
}

// 취소한 회차: 활동 이름 · 일정 제목(줄 그음)과 `취소`, 원래 시각, "이 날 일정이 취소됐어요"(웹 docs/flows/timetable.md와 같다)
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CancelledCard(block: TimetableBlock, onClick: () -> Unit) {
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
                listOfNotNull(block.activityName, block.title).joinToString(" · "),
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
                    block.from?.time?.clockText(),
                    block.to?.time?.clockText(),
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
            Text(
                stringResource(R.string.my_timetable_cancelled),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 칸의 시각 줄: `10:00 ~ 18:00` */
internal fun blockTime(block: TimetableBlock): String? = listOfNotNull(
    block.from?.time?.clockText(),
    block.to?.time?.clockText(),
).joinToString(" ~ ").ifEmpty { null }

/**
 * 칸의 장소 줄(서버가 일정의 장소, 없으면 해석된 활동 장소를 칸에 넣어 준다): 장소 이름(이름 → 짧은 꼴 → 주소), 온라인이면 `온라인`.
 * 칸 전체는 그 활동의 시간표로 가므로 장소 줄만 따로 눌러 그 일정의 상세 시트(장소 · 지도 · 지도 앱에서 열기)를 연다
 */
@Composable
private fun BlockPlaceLine(day: LocalDate, block: TimetableBlock, today: LocalDate) {
    val online = SchedulePlaces.isOnline(block.onlineUrl)
    val place = SchedulePlaces.resolve(block.place, null, online, null)
    val name = SchedulePlaces.shortName(place)
    if (name == null && !online) return
    var sheet by remember { mutableStateOf<ScheduleSheetTarget?>(null) }
    sheet?.let { ScheduleDetailSheet(it, onOpenLink = {}) { sheet = null } }
    val openLabel = stringResource(R.string.schedule_place_open_sheet)
    val shown = name ?: stringResource(R.string.schedule_place_online)
    Row(
        Modifier.fillMaxWidth().minimumInteractiveComponentSize()
            .clickable(onClickLabel = openLabel, role = Role.Button) {
                sheet = ScheduleSheetTarget(
                    title = listOfNotNull(block.activityName, block.title).joinToString(" · "),
                    whenText = listOfNotNull(day.parenthesizedText(today), blockTime(block))
                        .joinToString(" "),
                    place = place,
                    online = online,
                )
            }
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (name != null) {
            Icon(
                Icons.Outlined.Place,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            shown,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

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
