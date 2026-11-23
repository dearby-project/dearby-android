package io.wid.dearby.views.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.timetable.TimetableItem
import io.wid.dearby.shared.ui.cardFill
import io.wid.dearby.shared.ui.dearbyShadow
import io.wid.dearby.shared.ui.isDearbyDark
import io.wid.dearby.shared.ui.mintFill
import kotlin.math.roundToInt

private val TimeColumnWidth = 56.dp
private val TrackColumnWidth = 168.dp
private val CellGap = 3.dp
private val CardShape = RoundedCornerShape(14.dp)

/**
 * 격자(일간 타임라인, 시안 Grid): 왼쪽 시간 열과 위 트랙 머리는 고정하고, 칸은 가로(트랙)와 세로(시간)로 민다. 열은 활동의 구분 항목
 * 가운데 항목이 붙은 것([columns])이고, 칸은 항목의 `trackIds`로 찾는다. 공통 항목(`trackIds`가 빈 것)과 쉬는 시간은 모든 열에 걸친다.
 * 같은 항목이 이웃한 여러 열에 붙었으면 한 칸으로 잇는다. 모양은 1세대 시간표(테두리 없는 둥근 카드, 트랙 알약). 담은 칸은 민트 면과 체크 `담음`. 칸을 누르면 [onOpen](항목 시트).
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

    val gaps = remember(items, columns) { emptyGaps(items, columns) }
    val gapFill = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    Column(modifier.fillMaxSize()) {
        // 위 트랙 머리(세로로 밀어도 남는다). 가로는 칸과 같은 스크롤을 쓴다
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
            Box(Modifier.width(timeWidth))
            Row(Modifier.horizontalScroll(horizontal)) {
                columns.forEachIndexed { index, column ->
                    val tint = trackTint(index)
                    Box(
                        Modifier.width(
                            TrackColumnWidth,
                        ).padding(horizontal = CellGap, vertical = 6.dp),
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                                heading()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = tint.fill,
                        ) {
                            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text(
                                    column.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tint.content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    column.groupName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tint.content.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxSize().verticalScroll(vertical)) {
            // 왼쪽 시간 열(가로로 밀어도 남는다): 항목이 시작하는 시각마다 하나. 작은 굵은 숫자
            Box(Modifier.width(timeWidth).height(height)) {
                items.map { it.start }.distinctBy { it.minutes }.forEach { start ->
                    Text(
                        start.time,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.offset(y = y(start.minutes) + 6.dp)
                            .width(timeWidth - 10.dp)
                            .clearAndSetSemantics {},
                    )
                }
            }
            Box(Modifier.horizontalScroll(horizontal)) {
                Box(Modifier.size(width = TrackColumnWidth * columns.size, height = height)) {
                    // 항목이 없는 시간대는 옅은 둥근 면
                    gaps.forEach { gap ->
                        val gapHeight = perMinute * (gap.end - gap.start) - CellGap * 2
                        if (gapHeight > 8.dp) {
                            Box(
                                Modifier
                                    .offset(
                                        x = TrackColumnWidth * gap.column + CellGap,
                                        y = y(gap.start + base) + CellGap,
                                    )
                                    .size(TrackColumnWidth - CellGap * 2, gapHeight)
                                    .background(gapFill, CardShape)
                                    .clearAndSetSemantics {},
                            )
                        }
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

private class Gap(val column: Int, val start: Int, val end: Int)

// 열마다 항목이 덮지 않는 시간대(처음 항목의 시작에서 마지막 항목의 끝까지, 하루 시작 기준 분)
private fun emptyGaps(items: List<TimetableItem>, columns: List<TrackColumn>): List<Gap> {
    val base = items.minOf { it.start.day } * 24 * 60
    val first = items.minOf { it.start.minutes - base }
    val last = items.maxOf { it.end.minutes - base }
    val covers = List(columns.size) { mutableListOf<IntRange>() }
    items.forEach { item ->
        runsOf(item, columns).forEach { run ->
            run.forEach {
                covers[it] += (item.start.minutes - base) until (item.end.minutes - base)
            }
        }
    }
    val gaps = mutableListOf<Gap>()
    covers.forEachIndexed { column, ranges ->
        var cursor = first
        ranges.sortedBy { it.first }.forEach { range ->
            if (range.first > cursor) gaps += Gap(column, cursor, range.first)
            cursor = maxOf(cursor, range.last + 1)
        }
        if (cursor < last) gaps += Gap(column, cursor, last)
    }
    return gaps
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
    val fill = if (item.picked) mintFill() else cardFill()
    val time = "${item.start.time} ~ ${item.end.time}"
    val common = stringResource(R.string.timetable_common)
    val pill = TimetableLabels.pillText(item, columns, common)
    val tint = trackIndexOf(item, columns)?.let { trackTint(it) } ?: commonTint()
    val speakers = TimetableLabels.speakerLine(item)
    val tags = item.tags.take(2)
    val picked = stringResource(R.string.timetable_picked)
    val spoken = listOfNotNull(
        item.title,
        time,
        TimetableLabels.trackLine(item, columns, common),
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
            .dearbyShadow(CardShape)
            .clickable(onClick = onClick),
        shape = CardShape,
        color = fill,
    ) {
        // 칸 높이는 시간 길이로 정해져 있어, 큰 글자에서는 칸 안에 들어가는 줄 수만큼만 그린다.
        // 낮으면 발표자 → 분야 → 알약 순으로 뺀다(담은 표시는 마지막까지 남긴다)
        BoxWithConstraints {
            val density = LocalDensity.current
            val small = with(density) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }
            val titleLine = with(density) { MaterialTheme.typography.labelLarge.lineHeight.toDp() }
            val pillLine = small + 4.dp
            val gap = 4.dp
            val room = maxHeight - 16.dp
            var showSpeaker = speakers != null
            var showTags = tags.isNotEmpty()
            var showPill = pill != null
            var titleLines = 3
            fun headerShown() = showPill || item.picked
            fun used(): Dp {
                var total = titleLine * titleLines
                if (headerShown()) total += pillLine + gap
                if (showSpeaker) total += small + gap
                return total
            }
            while (used() > room) {
                when {
                    showSpeaker -> showSpeaker = false
                    showTags -> showTags = false
                    showPill -> showPill = false
                    item.picked && titleLines > 1 -> titleLines--
                    titleLines > 1 -> titleLines--
                    else -> break
                }
            }
            Column(
                Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                if (headerShown()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showPill && pill != null) {
                            TrackPill(pill, tint, Modifier.weight(1f, fill = false))
                        }
                        if (showPill && showTags) {
                            tags.forEach { tag ->
                                Text(
                                    tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 56.dp),
                                )
                            }
                        }
                        if (item.picked) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                picked,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Text(
                    item.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = titleLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showSpeaker) {
                    Text(
                        speakers.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// 쉬는 시간 · 식사: 옅은 띠(모든 열에 걸친다), 가운데에 이름과 시간
@Composable
private fun BreakCell(item: TimetableItem, modifier: Modifier) {
    Box(
        modifier.background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f), CardShape),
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
