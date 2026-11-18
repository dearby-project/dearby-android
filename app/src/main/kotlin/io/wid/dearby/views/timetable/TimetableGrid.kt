package io.wid.dearby.views.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.timetable.TimetableItem
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.cardFill
import io.wid.dearby.shared.ui.controlFill
import io.wid.dearby.shared.ui.dearbyShadow
import io.wid.dearby.shared.ui.isDearbyDark
import io.wid.dearby.shared.ui.mintFill
import kotlin.math.roundToInt

private val TimeColumnWidth = 56.dp
private val TrackColumnWidth = 168.dp
private val CellGap = 3.dp

/**
 * 격자(일간 타임라인, 시안 Grid): 왼쪽 시간 열과 위 트랙 머리는 고정하고, 칸은 가로(트랙)와 세로(시간)로 민다. 열은 활동의 구분 항목
 * 가운데 항목이 붙은 것([columns])이고, 칸은 항목의 `trackIds`로 찾는다. 공통 항목(`trackIds`가 빈 것)과 쉬는 시간은 모든 열에 걸친다.
 * 같은 항목이 이웃한 여러 열에 붙었으면 한 칸으로 잇는다. 담은 칸은 민트 면과 `담음`. 칸을 누르면 [onOpen](항목 시트).
 * 세로 길이는 분에 비례하고 글자 크기를 키우면 함께 늘어난다. [focusMinutes]가 있으면 그 시각으로 민다(내 일정의 "고르기")
 */
@Composable
internal fun TimetableGrid(
    items: List<TimetableItem>,
    columns: List<TrackColumn>,
    focusMinutes: Int?,
    onFocusShown: () -> Unit,
    onOpen: (TimetableItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty() || columns.isEmpty()) return
    val density = LocalDensity.current
    // 글자를 키우면 칸이 같이 길어진다(2배까지)
    val perMinute = 1.7.dp * density.fontScale.coerceIn(1f, 2f)
    // 시각 글자(`10:50`)가 줄을 바꾸지 않게 시간 열도 글자 크기만큼 넓힌다
    val timeWidth = TimeColumnWidth * density.fontScale.coerceIn(1f, 1.8f)
    // 쉬는 시간 칸 같은 짧은 칸도 글 한 줄은 온전히 들어가게(큰 글자에서 줄이 잘리지 않게) 한 줄 높이 이상으로 둔다
    val minCell = with(density) { MaterialTheme.typography.bodySmall.lineHeight.toDp() } + 4.dp
    val day = items.minOf { it.start.day }
    val base = day * 24 * 60
    val first = items.minOf { it.start.minutes - base }
    val last = items.maxOf { it.end.minutes - base }
    val top = first / 30 * 30
    val bottom = (last + 29) / 30 * 30
    val height = perMinute * (bottom - top) + 16.dp
    val horizontal = rememberScrollState()
    val vertical = rememberScrollState()
    val y: (Int) -> Dp = { minutes -> perMinute * (minutes - base - top) }

    LaunchedEffect(focusMinutes) {
        val focus = focusMinutes ?: return@LaunchedEffect
        val px = with(density) { (perMinute * (focus - top - 10).coerceAtLeast(0)).toPx() }
        vertical.animateScrollTo(px.roundToInt())
        onFocusShown()
    }

    Column(modifier.fillMaxSize()) {
        // 위 트랙 머리(세로로 밀어도 남는다). 가로는 칸과 같은 스크롤을 쓴다
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
            Box(Modifier.width(timeWidth))
            Row(Modifier.horizontalScroll(horizontal)) {
                columns.forEach { column ->
                    Column(
                        Modifier.width(TrackColumnWidth).padding(horizontal = 6.dp, vertical = 8.dp)
                            .semantics(mergeDescendants = true) { heading() },
                    ) {
                        Text(
                            column.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            column.groupName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxSize().verticalScroll(vertical)) {
            // 왼쪽 시간 열(가로로 밀어도 남는다): 항목이 시작하는 시각마다 하나
            Box(Modifier.width(timeWidth).height(height)) {
                items.map { it.start }.distinctBy { it.minutes }.forEach { start ->
                    Text(
                        start.time,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.offset(y = y(start.minutes) + 6.dp)
                            .width(timeWidth - 10.dp)
                            .clearAndSetSemantics {},
                    )
                }
            }
            VerticalDivider(
                Modifier.height(height),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Box(Modifier.horizontalScroll(horizontal)) {
                Box(Modifier.size(width = TrackColumnWidth * columns.size, height = height)) {
                    // 열 사이 선
                    columns.indices.drop(1).forEach { index ->
                        VerticalDivider(
                            Modifier.offset(x = TrackColumnWidth * index).fillMaxHeight(),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                    items.forEach { item ->
                        runsOf(item, columns).forEach { run ->
                            val cellModifier = Modifier
                                .offset(
                                    x = TrackColumnWidth * run.first + CellGap,
                                    y = y(item.start.minutes) + CellGap,
                                )
                                .size(
                                    width = TrackColumnWidth * run.count() - CellGap * 2,
                                    height = (
                                        perMinute * (item.end.minutes - item.start.minutes) -
                                            CellGap * 2
                                        )
                                        .coerceAtLeast(minCell),
                                )
                            if (item.isBreak) {
                                BreakCell(item, cellModifier)
                            } else {
                                ItemCell(item, columns, cellModifier) { onOpen(item) }
                            }
                        }
                    }
                }
            }
        }
    }
}

// 항목이 걸치는 열의 이어진 묶음들. 공통 항목 · 쉬는 시간 · 열에 없는 트랙만 붙은 항목은 모든 열
private fun runsOf(item: TimetableItem, columns: List<TrackColumn>): List<IntRange> {
    val indices = columns.indices.filter { columns[it].id in item.trackIds }
    if (item.isBreak || indices.isEmpty()) return listOf(columns.indices)
    val runs = mutableListOf<IntRange>()
    var start = indices.first()
    var previous = start
    indices.drop(1).forEach { index ->
        if (index != previous + 1) {
            runs += start..previous
            start = index
        }
        previous = index
    }
    runs += start..previous
    return runs
}

@Composable
private fun ItemCell(
    item: TimetableItem,
    columns: List<TrackColumn>,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.small
    val fill = if (item.picked) mintFill() else controlFill()
    val time = "${item.start.time} ~ ${item.end.time}"
    val sub = TimetableLabels.subLine(item, columns, includeTrack = false)
    val picked = stringResource(R.string.timetable_picked)
    val spoken = listOfNotNull(
        item.title,
        time,
        TimetableLabels.trackLine(item, columns, stringResource(R.string.timetable_common)),
        if (item.picked) picked else null,
    ).joinToString(", ")
    val openLabel = stringResource(R.string.timetable_open_item)
    Surface(
        modifier = modifier
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                onClick(label = openLabel) {
                    onClick()
                    true
                }
            }
            .dearbyShadow(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = fill,
    ) {
        // 칸 높이는 시간 길이로 정해져 있어, 큰 글자에서는 칸 안에 들어가는 줄 수만큼만 그린다(줄 중간에서 잘리지 않게 아랫글부터 줄인다)
        BoxWithConstraints {
            val density = LocalDensity.current
            val titleLine = with(density) { MaterialTheme.typography.labelLarge.lineHeight.toDp() }
            val subLine = with(density) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }
            val room = maxHeight - 12.dp - 2.dp
            val subText = listOfNotNull(sub, if (item.picked) picked else null).joinToString(" · ")
            var titleLines = 3
            var subLines = if (subText.isEmpty()) 0 else 2
            fun used() = titleLine * titleLines + subLine * subLines +
                if (subLines > 0) 2.dp else 0.dp
            while (used() > room && (subLines > 0 || titleLines > 1)) {
                if (subLines > 0) subLines-- else titleLines--
            }
            Column(
                Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = titleLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subLines > 0) {
                    Text(
                        subText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.picked) {
                            TealFill
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = subLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// 쉬는 시간: 면 없이 가운데 글(모든 열에 걸친다)
@Composable
private fun BreakCell(item: TimetableItem, modifier: Modifier) {
    Box(
        modifier.background(cardFill().copy(alpha = 0.6f), MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "${item.title} · ${item.start.time} ~ ${item.end.time}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
