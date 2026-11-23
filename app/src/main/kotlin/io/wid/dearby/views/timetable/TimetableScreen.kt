package io.wid.dearby.views.timetable

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.ActivityHoliday
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivityTimeline
import io.wid.dearby.entities.activity.ScheduleChanges
import io.wid.dearby.entities.activity.mapTarget
import io.wid.dearby.entities.activity.ui.OccurrenceNoteLine
import io.wid.dearby.entities.timetable.TimetableBlock
import io.wid.dearby.entities.timetable.TimetableEntry
import io.wid.dearby.entities.timetable.TimetableItem
import io.wid.dearby.features.calendaroverlap.CalendarOverlapButton
import io.wid.dearby.shared.lib.openExternal
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.lib.webUrlOrNull
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyButtonSize
import io.wid.dearby.shared.ui.DearbyChip
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySegmented
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyViewOption
import io.wid.dearby.shared.ui.DearbyViewToggle
import io.wid.dearby.shared.ui.PlaceMapBlock
import io.wid.dearby.shared.ui.dearbySheetOutline
import io.wid.dearby.shared.ui.rememberNow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 활동의 시간표(서버 timetable.md, 계약 "일정과 시간표", 시안 Grid · Mine): 위에 `내 일정 | 전체`(확정된 참가자만), 전체에서는
 * `격자 | 목록`(격자를 그릴 트랙이 있을 때)과 날짜 칩(여러 날 · 여러 일정일 때).
 * - 전체: 고르는 화면이라 모든 항목의 제목이 보인다. 격자는 [TimetableGrid], 목록은 시작 순서의 줄. 항목을 누르면 시트에서 자세히 보고
 *   골라 담는 항목이면 담거나 뺀다(같은 시간대에서 하나만: 겹치던 담은 항목은 빠지고 "○○ 대신 담았어요 · 되돌리기", 공통 · 내 트랙 항목과 겹치면 "겹쳐요")
 * 위쪽에 "내 캘린더와 겹치는지 보기" 단추가 있다([CalendarOverlapButton]): 활동의 일정(공통과 내 트랙)을 기기 캘린더와 비교하고 시간표 항목은 비교하지 않는다
 * - 내 일정: 공통 · 내 구분 · 담은 항목과 고를 시간대(`CHOICE`). 고를 시간대에는 제목 없이 "고를 항목 n개 · 고르기"만 두고 누르면 전체의
 *   그 시간으로 간다(계약 "고르는 화면이 아닌 곳에서는 고를 항목의 제목을 보이지 않는다")
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
    model: TimetableViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** "내 캘린더와 겹치는지 보기"의 재료: 일정 카드가 쓰는 타임라인(고른 트랙의 일정)과 쉬는 날. 타임라인을 받기 전에는 null이라 단추가 없다 */
    timeline: ActivityTimeline? = null,
    holidays: List<ActivityHoliday> = emptyList(),
) {
    val state by model.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var openItemId by rememberSaveable { mutableStateOf<String?>(null) }
    val undoLabel = stringResource(R.string.undo)
    val noticeText = state.notice?.let { notice ->
        when (notice) {
            is TimetableNotice.Replaced -> {
                val first = notice.titles.firstOrNull()?.let { ellipsize(it, REPLACED_TITLE_MAX) }
                val more = notice.replacedIds.size - 1
                when {
                    // 빠진 항목의 제목을 못 찾았을 때
                    first == null -> stringResource(
                        if (notice.overlap) {
                            R.string.timetable_replaced_unknown_overlap_notice
                        } else {
                            R.string.timetable_replaced_unknown_notice
                        },
                    )

                    more == 0 -> stringResource(
                        if (notice.overlap) {
                            R.string.timetable_replaced_overlap_notice
                        } else {
                            R.string.timetable_replaced_notice
                        },
                        first,
                    )

                    else -> stringResource(
                        if (notice.overlap) {
                            R.string.timetable_replaced_many_overlap_notice
                        } else {
                            R.string.timetable_replaced_many_notice
                        },
                        first,
                        more,
                    )
                }
            }

            else -> stringResource(
                when (notice) {
                    TimetableNotice.Overlap -> R.string.timetable_overlap_notice
                    TimetableNotice.PickFailed -> R.string.timetable_pick_failed
                    TimetableNotice.Picked -> R.string.timetable_picked_notice
                    TimetableNotice.Undone -> R.string.timetable_undone_notice
                    TimetableNotice.UndoFailed -> R.string.timetable_undo_failed
                    else -> R.string.timetable_unpicked_notice
                },
            )
        }
    }
    val noticeScope = rememberCoroutineScope()
    LaunchedEffect(state.notice) {
        val notice = state.notice
        if (noticeText != null && notice != null) {
            // 알림은 화면 범위에서 띄우고 바로 비운다(비워도 Snackbar는 제 시간만큼 남는다)
            noticeScope.launch {
                snackbar.currentSnackbarData?.dismiss()
                if (notice is TimetableNotice.Replaced) {
                    // 대신 담은 알림에는 "되돌리기"가 붙는다(다른 알림이 덮으면 되돌리지 않는다)
                    val result = snackbar.showSnackbar(
                        noticeText,
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        model.undoReplace(notice.itemId, notice.replacedIds)
                    }
                } else {
                    snackbar.showSnackbar(noticeText)
                }
            }
            model.noticeShown()
        }
    }
    val now by rememberNow()
    val today = seoulToday(now)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.timetable_title)) },
                // 보기 전환(격자 · 목록): 내용은 같고 모양만 바뀌므로 제목 줄 오른쪽의 아이콘 단추다. 전체를 볼 때 격자를 그릴 수 있으면 있다
                actions = {
                    if (state.gridAvailable &&
                        (state.mode == TimetableMode.All || !state.participant)
                    ) {
                        DearbyViewToggle(
                            options = listOf(
                                DearbyViewOption(
                                    TimetableView.Grid,
                                    Icons.Outlined.GridView,
                                    stringResource(R.string.timetable_grid),
                                ),
                                DearbyViewOption(
                                    TimetableView.List,
                                    Icons.AutoMirrored.Outlined.FormatListBulleted,
                                    stringResource(R.string.timetable_list),
                                ),
                            ),
                            selected = state.view,
                            onSelect = model::setView,
                        )
                    }
                },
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
        snackbarHost = { DearbySnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val timetable = state.timetable
            when {
                state.loading -> {
                    val loading = stringResource(R.string.loading)
                    Box(
                        Modifier.fillMaxSize().semantics { contentDescription = loading },
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                }

                timetable == null -> DearbyEmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = stringResource(R.string.timetable_failed),
                    modifier = Modifier.fillMaxSize(),
                    actionLabel = stringResource(R.string.retry),
                    onAction = model::refresh,
                )

                timetable.sections.isEmpty() -> DearbyEmptyState(
                    icon = Icons.Outlined.EventNote,
                    title = stringResource(R.string.timetable_empty),
                    modifier = Modifier.fillMaxSize(),
                )

                else -> Column(Modifier.fillMaxSize()) {
                    val activity = state.activity
                    Header(
                        state,
                        today,
                        model,
                        overlap = if (activity != null && timeline != null) {
                            { CalendarOverlapButton(activity, timeline, holidays) }
                        } else {
                            null
                        },
                    )
                    if (state.mode == TimetableMode.Mine && state.participant) {
                        MineList(
                            blocks = state.mine?.blocks.orEmpty(),
                            activity = state.activity,
                            columns = state.columns,
                            today = today,
                            onOpen = { openItemId = it.id },
                            onChoose = { block, entry ->
                                val start = entry.start ?: return@MineList
                                model.choose(block.scheduleId, start.day, start.minutes)
                            },
                        )
                    } else if (state.view == TimetableView.Grid && state.gridAvailable) {
                        TimetableGrid(
                            items = state.pageItems,
                            columns = state.columns,
                            focusMinutes = state.focusMinutes,
                            onFocusShown = model::focusShown,
                            onOpen = { openItemId = it.id },
                        )
                    } else {
                        AllList(
                            items = state.pageItems,
                            columns = state.columns,
                            participant = state.participant,
                            busy = state.busy,
                            focusMinutes = state.focusMinutes,
                            onFocusShown = model::focusShown,
                            onOpen = { openItemId = it.id },
                            onToggle = model::togglePick,
                        )
                    }
                }
            }
        }
    }

    val item = openItemId?.let { id ->
        state.timetable?.sections?.flatMap { it.items }?.firstOrNull { it.id == id }
            ?: state.mine?.blocks?.flatMap { b -> b.entries.mapNotNull { it.item } }?.firstOrNull {
                it.id ==
                    id
            }
    }
    if (item != null) {
        ItemSheet(
            item = item,
            columns = state.columns,
            participant = state.participant,
            busy = item.id in state.busy,
            date = state.timetable?.sections?.firstOrNull { s -> s.items.any { it.id == item.id } }
                ?.from?.date?.plusDays(item.start.day.toLong()),
            today = today,
            onToggle = { model.togglePick(item) },
            onDismiss = { openItemId = null },
        )
    }
}

/** "○○ 대신 담았어요" 알림에 넣는 제목의 최대 길이(넘으면 줄인다) */
private const val REPLACED_TITLE_MAX = 24

private fun ellipsize(text: String, max: Int): String =
    if (text.length <= max) text else text.take(max - 1).trimEnd() + "…"

// 화면 머리: 활동 이름 · 날짜, 모드 전환(참가자만), 날짜 칩(쪽이 여럿일 때). 보기 전환(격자 · 목록)은 앱 막대의 아이콘 단추다
@Composable
private fun Header(
    state: TimetableUiState,
    today: LocalDate,
    model: TimetableViewModel,
    overlap: (@Composable () -> Unit)?,
) {
    val page = state.currentPage
    Column(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val subtitle = listOfNotNull(
            state.activityName,
            if (state.mode == TimetableMode.All) page?.date?.parenthesizedText(today) else null,
        ).joinToString(" · ")
        if (subtitle.isNotEmpty()) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // 지금 쪽의 일정이 보강이거나, 반복 일정에 다가오는 바뀐 회차 · 취소한 회차가 있으면 머리에 알린다
        if (state.mode == TimetableMode.All || !state.participant) {
            val scheduleId = page?.let { state.timetable?.sections?.getOrNull(it.sectionIndex) }
                ?.scheduleId
            SectionChanges(state.activity, scheduleId, today)
        }
        if (state.participant) {
            DearbySegmented(
                options = listOf(TimetableMode.Mine, TimetableMode.All),
                selected = state.mode,
                onSelect = model::setMode,
                label = {
                    stringResource(
                        if (it ==
                            TimetableMode.Mine
                        ) {
                            R.string.timetable_mine
                        } else {
                            R.string.timetable_all
                        },
                    )
                },
            )
        }
        overlap?.invoke()
        if (state.mode == TimetableMode.All || !state.participant) {
            if (state.pages.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(state.pages) { index, p ->
                        DearbyChip(
                            label = listOfNotNull(
                                p.title,
                                p.date?.parenthesizedText(today) ?: "${p.day + 1}일째",
                            ).joinToString(" · "),
                            selected = index == state.page,
                            onClick = { model.setPage(index) },
                        )
                    }
                }
            }
        } else {
            Text(
                stringResource(R.string.timetable_mine_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    HorizontalDivider(
        Modifier.padding(top = 10.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/**
 * 일정 하나의 바뀜(계약 "쉬는 날과 보강", "반복 일정"): 보강 일정이면 `보강`, 반복 일정이면 다가오는 `바뀐 일정` · `취소` 회차(셋까지).
 * 시간표는 묶음에 한 번 적으므로 회차마다 따로 그리지 않고 머리에 알린다. 없으면 그리지 않는다
 */
@Composable
private fun SectionChanges(activity: Activity?, scheduleId: String?, today: LocalDate) {
    val schedule = activity?.let { ScheduleChanges.schedule(it, scheduleId) } ?: return
    val notes = ScheduleChanges.upcomingNotes(schedule, today)
    if (!schedule.makeup && notes.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (schedule.makeup) {
            DearbyBadge(ScheduleChanges.MAKEUP, kind = DearbyBadgeKind.Mint)
        }
        notes.forEach { OccurrenceNoteLine(it) }
    }
}

// 전체의 목록 보기: 시작 순서의 줄. 골라 담는 항목에는 담기 · 빼기 단추(참가자만)
@Composable
private fun AllList(
    items: List<TimetableItem>,
    columns: List<TrackColumn>,
    participant: Boolean,
    busy: Set<String>,
    focusMinutes: Int?,
    onFocusShown: () -> Unit,
    onOpen: (TimetableItem) -> Unit,
    onToggle: (TimetableItem) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(focusMinutes) {
        val focus = focusMinutes ?: return@LaunchedEffect
        val index = items.indexOfFirst { it.start.minutes % (24 * 60) >= focus }.coerceAtLeast(0)
        listState.animateScrollToItem(index)
        onFocusShown()
    }
    val common = stringResource(R.string.timetable_common)
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        itemsIndexed(items, key = { _, it -> it.id }) { index, item ->
            if (index > 0) {
                HorizontalDivider(
                    Modifier.padding(start = DearbySpacing.gutter + 64.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
            TimeRow(
                time = "${item.start.time}\n${item.end.time}",
                onClick = if (item.isBreak) null else ({ onOpen(item) }),
            ) {
                if (item.isBreak) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    TimetableLabels.subLine(
                        item,
                        columns,
                        includeTrack = true,
                        common = common,
                    )?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (item.pickable && participant) {
                        PickButton(item, item.id in busy) { onToggle(item) }
                    } else if (item.picked) {
                        DearbyBadge(
                            stringResource(R.string.timetable_picked),
                            kind = DearbyBadgeKind.Mint,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickButton(item: TimetableItem, busy: Boolean, onClick: () -> Unit) {
    DearbyMintButton(onClick = onClick, enabled = !busy, mint = item.picked) {
        // 담기는 체크 모양(2026-11-17 결정: 북마크는 "찜" 한 뜻만)
        Icon(
            if (item.picked) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(if (item.picked) R.string.timetable_picked else R.string.timetable_pick),
        )
    }
}

// 내 일정: 전체 시간마다 머리(제목 · 날짜)와 줄. 고를 시간대는 제목 없이 개수와 "고르기"
@Composable
private fun MineList(
    blocks: List<TimetableBlock>,
    activity: Activity?,
    columns: List<TrackColumn>,
    today: LocalDate,
    onOpen: (TimetableItem) -> Unit,
    onChoose: (TimetableBlock, TimetableEntry) -> Unit,
) {
    val common = stringResource(R.string.timetable_common)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        blocks.forEachIndexed { blockIndex, block ->
            item(key = "b$blockIndex") {
                val head = listOfNotNull(
                    block.title,
                    block.from?.date?.parenthesizedText(today),
                ).joinToString(" · ")
                if (head.isNotEmpty()) {
                    Text(
                        head,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(
                            start = DearbySpacing.gutter,
                            end = DearbySpacing.gutter,
                            top = 18.dp,
                            bottom = 4.dp,
                        ).semantics { heading() },
                    )
                }
                Box(Modifier.padding(horizontal = DearbySpacing.gutter)) {
                    SectionChanges(activity, block.scheduleId, today)
                }
            }
            block.entries.forEachIndexed { index, entry ->
                item(key = "b$blockIndex-$index") {
                    MineRow(block, entry, columns, common, onOpen, onChoose)
                }
            }
        }
    }
}

@Composable
private fun MineRow(
    block: TimetableBlock,
    entry: TimetableEntry,
    columns: List<TrackColumn>,
    common: String,
    onOpen: (TimetableItem) -> Unit,
    onChoose: (TimetableBlock, TimetableEntry) -> Unit,
) {
    val item = entry.item
    val time = listOfNotNull(entry.start?.time, entry.end?.time).joinToString("\n")
    when {
        entry.isChoice -> TimeRow(time) {
            Text(
                stringResource(R.string.timetable_not_chosen),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.timetable_choice_count, entry.count ?: 0),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DearbyMintButton(onClick = { onChoose(block, entry) }) {
                    Text(stringResource(R.string.timetable_choose))
                }
            }
        }

        item == null -> Unit

        item.isBreak -> TimeRow(time) {
            Text(
                item.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        else -> TimeRow(time, onClick = { onOpen(item) }) {
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            TimetableLabels.subLine(item, columns, includeTrack = true, common = common)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (entry.overlapping == true) {
                DearbyBadge(
                    stringResource(R.string.timetable_overlap),
                    kind = DearbyBadgeKind.Outline,
                )
            }
        }
    }
}

// 왼쪽 시각 열(시작 · 끝) + 내용. [onClick]이 있으면 줄 전체가 버튼이다
@Composable
private fun TimeRow(time: String, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = DearbySpacing.gutter, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            time,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            softWrap = false,
            modifier = Modifier.width(52.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.8f)),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}

// 항목 시트: 제목 · 시각 · 트랙 · 장소, 추천 대상 · 소개 · 발표자 · 파트, 원문 · 온라인 링크, 담기 · 빼기(골라 담는 항목)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemSheet(
    item: TimetableItem,
    columns: List<TrackColumn>,
    participant: Boolean,
    busy: Boolean,
    date: LocalDate?,
    today: LocalDate,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState()
    val common = stringResource(R.string.timetable_common)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        modifier = dearbySheetOutline(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = DearbySpacing.gutter).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                item.title,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                listOfNotNull(
                    date?.parenthesizedText(today),
                    "${item.start.time} ~ ${item.end.time}",
                ).joinToString(" "),
                style = MaterialTheme.typography.bodyMedium,
            )
            listOfNotNull(
                TimetableLabels.trackLine(item, columns, common),
                item.place?.let {
                    listOfNotNull(
                        ActivityLabels.nonEmpty(it.name),
                        ActivityLabels.nonEmpty(it.address),
                    )
                        .joinToString(", ").ifEmpty { null }
                },
                item.tags.takeIf { it.isNotEmpty() }?.joinToString(" ") { "#$it" },
            ).forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item.place?.mapTarget()?.let { PlaceMapBlock(it) }
            item.audience?.let { Labeled(stringResource(R.string.timetable_audience), it) }
            item.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (item.speakers.isNotEmpty()) {
                Labeled(
                    stringResource(R.string.timetable_speakers),
                    item.speakers.joinToString("\n") { s ->
                        listOfNotNull(s.name, s.affiliation).joinToString(" · ") +
                            (s.bio?.let { "\n$it" } ?: "")
                    },
                )
            }
            item.parts.forEach { part ->
                Labeled(
                    part.title,
                    listOfNotNull(
                        part.description,
                        part.speakers.takeIf { it.isNotEmpty() }?.joinToString(", ") { it.name },
                    ).joinToString("\n"),
                )
            }
            val onlineLink = webUrlOrNull(item.onlineUrl)
            if (onlineLink != null) {
                LinkRow(stringResource(R.string.timetable_online)) {
                    context.openExternal(onlineLink)
                }
            } else if (item.online) {
                // 링크를 볼 수 없는 사람에게는 온라인이라는 사실만(누를 수 없는 글)
                Text(
                    stringResource(R.string.schedule_place_online),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            webUrlOrNull(item.sourceUrl)?.let { url ->
                LinkRow(stringResource(R.string.timetable_source)) { context.openExternal(url) }
            }
            if (item.pickable) {
                if (participant) {
                    DearbyButton(
                        onClick = {
                            onToggle()
                            scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
                        },
                        enabled = !busy,
                        size = DearbyButtonSize.Large,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) {
                        val label = if (item.picked) {
                            R.string.timetable_unpick_full
                        } else {
                            R.string.timetable_pick_full
                        }
                        Icon(
                            if (item.picked) {
                                Icons.Filled.CheckCircle
                            } else {
                                Icons.Outlined.CheckCircle
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(label))
                    }
                } else {
                    Text(
                        stringResource(R.string.timetable_pick_needs_participant),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box(Modifier.padding(bottom = 16.dp))
        }
    }
}

@Composable
private fun Labeled(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        if (value.isNotEmpty()) {
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
    )
}
