package io.wid.dearby.widgets.matchqueue

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// 시안 ㉒-b의 3D 느낌 일러스트(인라인 SVG, viewBox 280×280)를 Canvas로 옮긴 것: 겹친 카드 둘, 체크 배지, 반짝이 둘과 점 둘, 바닥 그림자.
// SVG의 가우시안 번짐 그림자는 `Paint.setShadowLayer`로 근사한다(API 28 미만은 그림자 없이 그려진다). 꾸밈이라 화면 읽기에서는 숨긴다

private val Teal600 = Color(0xFF006667)
private val Teal500 = Color(0xFF1FA3A1)
private val Teal300 = Color(0xFF6FD3CF)
private val Mint = Color(0xFF9FE3DF)
private val ShadowTeal = Color(0xFF0E5F60)

@Composable
fun QueueArt(modifier: Modifier = Modifier) {
    Canvas(modifier.size(280.dp)) {
        val unit = size.width / 280f
        scale(unit, unit, pivot = Offset.Zero) {
            drawGround()
            rotate(-9f, Offset(128f, 150f)) {
                card(Rect(52f, 92f, 204f, 210f), 24f, listOf(Color(0xFFCFEDEB), Color(0xFF9FD6D3)))
            }
            rotate(5f, Offset(140f, 158f)) {
                card(Rect(58f, 98f, 222f, 220f), 26f, listOf(Color.White, Color(0xFFD9F0EE)))
                drawRoundRect(
                    Color(0xFFCFEDEB),
                    Offset(80f, 124f),
                    Size(38f, 38f),
                    CornerRadius(12f),
                )
                drawRoundRect(
                    Color(0xFFBFE5E2),
                    Offset(128f, 128f),
                    Size(70f, 12f),
                    CornerRadius(6f),
                )
                drawRoundRect(
                    Color(0xFFD9F0EE),
                    Offset(128f, 148f),
                    Size(48f, 10f),
                    CornerRadius(5f),
                )
                drawRoundRect(
                    Color(0xFFD9F0EE),
                    Offset(80f, 178f),
                    Size(118f, 10f),
                    CornerRadius(5f),
                )
            }
            badge()
            sparkle(
                "M58 44 C60 58 64 62 78 64 C64 66 60 70 58 84 C56 70 52 66 38 64 C52 62 56 58 58 44 Z",
            )
            sparkle(
                "M238 190 C239 199 242 202 251 203 C242 204 239 207 238 216 C237 207 234 204 225 203 C234 202 237 199 238 190 Z",
            )
            drawCircle(Mint, 5f, Offset(96f, 58f))
            drawCircle(Mint, 4f, Offset(258f, 150f))
        }
    }
}

private fun DrawScope.drawGround() {
    drawOval(
        Brush.radialGradient(
            listOf(Color(0x290E7F80), Color(0x140E7F80), Color(0x000E7F80)),
            center = Offset(140f, 246f),
            radius = 100f,
        ),
        Offset(40f, 226f),
        Size(200f, 40f),
    )
}

private fun glossBrush(rect: Rect): Brush = Brush.radialGradient(
    listOf(Color(0xBFFFFFFF), Color(0x00FFFFFF)),
    center = Offset(rect.left + rect.width * 0.40f, rect.top + rect.height * 0.22f),
    radius = rect.width * 0.55f,
)

private fun DrawScope.shadowed(path: Path, color: Color, dy: Float, blur: Float, alpha: Float) {
    drawIntoCanvas { canvas ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            setShadowLayer(blur, 0f, dy, ShadowTeal.copy(alpha = alpha).toArgb())
        }
        canvas.nativeCanvas.drawPath(path.asAndroidPath(), paint)
    }
}

private fun DrawScope.card(rect: Rect, radius: Float, colors: List<Color>) {
    val path = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(radius))) }
    shadowed(path, colors.first(), dy = 10f, blur = 16f, alpha = 0.18f)
    drawPath(path, Brush.verticalGradient(colors, startY = rect.top, endY = rect.bottom))
    drawPath(path, glossBrush(rect))
}

private fun DrawScope.badge() {
    val center = Offset(196f, 96f)
    val ring = Path().apply { addOval(Rect(center, 48f)) }
    shadowed(ring, Color.White, dy = 10f, blur = 16f, alpha = 0.18f)
    drawCircle(Color.White, 48f, center)
    val rect = Rect(center, 42f)
    drawCircle(
        Brush.radialGradient(
            0f to Teal300,
            0.45f to Teal500,
            1f to Teal600,
            center = Offset(rect.left + rect.width * 0.36f, rect.top + rect.height * 0.28f),
            radius = rect.width * 0.8f,
        ),
        42f,
        center,
    )
    drawCircle(glossBrush(rect), 42f, center)
    val check = Path().apply {
        moveTo(176f, 97f)
        lineTo(190f, 110f)
        lineTo(217f, 82f)
    }
    drawPath(
        check,
        Color.White,
        style = Stroke(11f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.sparkle(svgPath: String) {
    val path = PathParser().parsePathString(svgPath).toPath()
    val bounds = path.getBounds()
    shadowed(path, Mint, dy = 5f, blur = 8f, alpha = 0.16f)
    drawPath(path, Brush.linearGradient(listOf(Mint, Teal500), bounds.topLeft, bounds.bottomRight))
    drawPath(path, glossBrush(bounds))
}
