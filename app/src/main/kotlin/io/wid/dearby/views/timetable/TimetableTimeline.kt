package io.wid.dearby.views.timetable

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill

/** 점의 모양: 보통은 채운 점, 쉬는 시간은 속 빈 점, 담은 항목은 체크 든 채운 점 */
internal enum class TimelineDot { Filled, Hollow, Picked }

private val DotColumn = 24.dp
private val DotCenterY = 16.dp

/**
 * 목록 보기의 한 줄(1세대 "행사 일정"처럼 점을 잇는 선): 왼쪽 시간, 가운데 점, 오른쪽 내용과 줄 끝의 [trailing].
 * 점과 점은 가는 세로선으로 잇는다([hasPrevious] · [hasNext]가 거짓이면 그 방향은 선이 없다). 카드 면 · 테두리 · 구분선은 두지 않는다.
 * [onClick]이 있으면 줄 전체가 버튼이다. 글자를 키우면 시간은 시작과 끝을 두 줄로 쌓아 열이 깨지지 않게 한다
 */
@Composable
internal fun TimelineRow(
    start: String?,
    end: String?,
    dot: TimelineDot,
    hasPrevious: Boolean,
    hasNext: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.8f)
    val stacked = scale > 1.3f
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val hollowColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.height(IntrinsicSize.Min)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 20.dp, end = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            Modifier.width(if (stacked) 48.dp * scale else 100.dp * scale / 1.1f)
                .padding(top = 8.dp, end = 4.dp),
        ) {
            val timeStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
            val color = MaterialTheme.colorScheme.onSurfaceVariant
            if (stacked) {
                listOfNotNull(start, end).forEach {
                    Text(it, style = timeStyle, color = color, softWrap = false)
                }
            } else {
                Text(
                    listOfNotNull(start, end).joinToString(" – "),
                    style = timeStyle,
                    color = color,
                    softWrap = false,
                )
            }
        }
        Box(
            Modifier.width(DotColumn).fillMaxHeight().drawBehind {
                val x = size.width / 2
                val cy = DotCenterY.toPx()
                val stroke = 1.5.dp.toPx()
                if (hasPrevious) drawLine(lineColor, Offset(x, 0f), Offset(x, cy), stroke)
                if (hasNext) drawLine(lineColor, Offset(x, cy), Offset(x, size.height), stroke)
            },
        ) {
            val dotModifier = Modifier.align(Alignment.TopCenter).padding(top = DotCenterY)
            when (dot) {
                TimelineDot.Filled -> Canvas(dotModifier.offset10()) {
                    drawCircle(TealFill, radius = 5.dp.toPx())
                }

                TimelineDot.Hollow -> Canvas(dotModifier.offset10()) {
                    drawCircle(hollowColor, radius = 4.25.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                }

                TimelineDot.Picked -> Box(
                    dotModifier.offset9().size(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(18.dp)) { drawCircle(TealFill, radius = 9.dp.toPx()) }
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = OnTealFill,
                    )
                }
            }
        }
        Column(
            Modifier.weight(1f).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) { content() }
        if (trailing != null) {
            Box(
                Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).padding(start = 8.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { trailing() }
        }
    }
}

// 점은 가운데가 DotCenterY에 오도록 위로 반지름만큼 올린다(채운 점 5dp는 10dp 캔버스, 속 빈 점은 같은 캔버스)
private fun Modifier.offset10(): Modifier = this.size(10.dp).offset(y = (-5).dp)
private fun Modifier.offset9(): Modifier = this.offset(y = (-9).dp)

/** 항목 아래 옅은 작은 줄: 트랙 알약(격자와 같은 색) · 발표자 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimelineSub(pill: String?, tint: TrackTint, speakers: String?) {
    if (pill == null && speakers == null) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (pill != null) TrackPill(pill, tint)
        if (speakers != null) {
            Text(
                speakers,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
