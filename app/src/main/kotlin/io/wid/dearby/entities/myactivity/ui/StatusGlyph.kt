package io.wid.dearby.entities.myactivity.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.wid.dearby.entities.myactivity.MyActivityStatus

/**
 * 상태 글자와 글리프의 색(시안 ① 설명): 선발 중은 결과를 기다리는 호박색, 대기 중 · 참여 중은 확정된 청록,
 * 찜 · 끝남은 보조 글자색. 색을 못 가려도 모양이 다르다
 */
@Composable
fun myActivityStatusColor(status: MyActivityStatus): Color = when (status) {
    MyActivityStatus.Participating, MyActivityStatus.Waiting -> MaterialTheme.colorScheme.primary

    MyActivityStatus.Selecting, MyActivityStatus.AwaitingConfirmation ->
        MaterialTheme.colorScheme.tertiary

    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * 원이 채워지는 정도가 진행이다(시안 ① 설명, 14 눈금): 찜 빈 원 → 선발 중 반 찬 원 → 대기 중 고리 + 안쪽 원 →
 * 참여 중 꽉 찬 원. 끝남은 회색 꽉 찬 원이다. 꾸밈이라 화면 읽기에서는 옆 글자가 말한다
 */
@Composable
fun StatusGlyph(status: MyActivityStatus, modifier: Modifier = Modifier) {
    val color = myActivityStatusColor(status)
    Canvas(modifier.size(14.dp)) {
        val unit = size.minDimension / 14f
        val center = Offset(size.width / 2, size.height / 2)
        fun disc(radius: Float) = drawCircle(color, radius * unit, center)
        fun ring(radius: Float, width: Float) =
            drawCircle(color, radius * unit, center, style = Stroke(width * unit))
        when (status) {
            MyActivityStatus.Participating, MyActivityStatus.Ended -> disc(5.4f)

            MyActivityStatus.Waiting -> {
                ring(6.3f, 1.2f)
                disc(3.6f)
            }

            MyActivityStatus.Selecting, MyActivityStatus.AwaitingConfirmation -> {
                ring(4.6f, 1.6f)
                // 왼쪽 반원을 채운다
                val radius = 4.6f * unit
                drawArc(
                    color,
                    startAngle = 90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                )
            }

            MyActivityStatus.Bookmarked -> ring(4.6f, 1.6f)

            MyActivityStatus.Unknown -> Unit
        }
    }
}
