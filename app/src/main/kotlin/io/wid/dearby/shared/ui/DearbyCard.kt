package io.wid.dearby.shared.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// 웹의 그림자 값을 그대로 그린다(styles.css): `shadow-control` 0 2px 14px rgba(20,32,31,.08), `shadow-primary` 0 4px 16px rgba(0,127,128,.25).
// Compose의 elevation 그림자는 높이로만 정해져 진하고 좁다. 그래서 면 뒤에 흐린 그림자를 직접 그린다(넓고 옅다).
// 흐린 그림자 그리기(setShadowLayer)는 Android 9(API 28)부터 하드웨어 가속에서 도형에 먹는다. 그 아래는 낮은 elevation으로 대신한다
private val ControlShadow = Color(0xFF14201F).copy(alpha = 0.08f)
private val PrimaryShadow = Color(0xFF007F80).copy(alpha = 0.25f)

// CSS blur(가우스 표준편차의 두 배)를 setShadowLayer의 반경으로 바꾸는 배율
private const val BLUR_TO_RADIUS = 0.87f

/**
 * [shape] 면 뒤에 흐린 그림자를 그린다. [fill]은 그림자를 드리우는 면의 색이다(그 위에 같은 색의 면이 놓여 가려진다.
 * 반투명 면에는 쓰지 않는다)
 */
private fun Modifier.softShadow(
    shape: Shape,
    color: Color,
    blur: Dp,
    offsetY: Dp,
    fill: Color,
): Modifier = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
    shadow(2.dp, shape, clip = false)
} else {
    drawWithCache {
        val path = Path().apply {
            addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
        }
            .asAndroidPath()
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.color = fill.toArgb()
            setShadowLayer(blur.toPx() * BLUR_TO_RADIUS, 0f, offsetY.toPx(), color.toArgb())
        }
        onDrawBehind { drawIntoCanvas { it.nativeCanvas.drawPath(path, paint) } }
    }
}

/**
 * 조작 면(누를 수 있는 면: 바탕색 버튼 · 민트 버튼 · 타일)의 경계(웹 `shadow-control`). 라이트는 흐린 그림자,
 * 다크는 그림자 대신 위쪽 안쪽 1dp 밝은 선이다(바깥 0.5dp 선은 [dearbyHairline]을 함께 두른다).
 * 면의 구분은 진한 외곽선이 아니라 이것으로 한다(AGENTS.md "디자인"). [fill]은 그 면의 색이다
 */
fun Modifier.dearbyControlShadow(
    dark: Boolean,
    shape: Shape,
    fill: Color = Color.White,
): Modifier = if (dark) topLine(shape) else softShadow(shape, ControlShadow, 14.dp, 2.dp, fill)

/**
 * 카드 면(누르지 않는 면: 섹션 카드 · 줄 묶음)의 경계(웹 `shadow-card`). 라이트는 조작 면과 같은 흐린 그림자,
 * 다크는 아무것도 그리지 않는다(바깥 0.5dp 선 [dearbyHairline]만 두른다)
 */
fun Modifier.dearbyCardShadow(dark: Boolean, shape: Shape, fill: Color = Color.White): Modifier =
    if (dark) this else softShadow(shape, ControlShadow, 14.dp, 2.dp, fill)

// 면 위쪽 가장자리를 따라 안쪽으로 1dp의 밝은 선을 그린다(CSS `inset 0 1px 0`): 면의 모양에서 1dp 아래로 민 모양을 뺀 초승달
private fun Modifier.topLine(shape: Shape): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val whole = Path().apply { addOutline(outline) }
    val lowered = Path().apply {
        addOutline(outline)
        translate(Offset(0f, 1.dp.toPx()))
    }
    val line = Path.combine(PathOperation.Difference, whole, lowered)
    onDrawWithContent {
        drawContent()
        drawPath(line, DarkTopLine)
    }
}

/** 청록 채움 버튼의 그림자(웹 `shadow-primary`). 다크는 그림자가 없다 */
fun Modifier.dearbyPrimaryShadow(dark: Boolean, shape: Shape): Modifier =
    if (dark) this else softShadow(shape, PrimaryShadow, 16.dp, 4.dp, TealFill)

/** 떠 있는 카드 · 컨트롤에 두르는 0.5dp 선: 라이트는 검정 3%(그림자의 둘째 층), 다크는 흰색 6%(그림자 대신) */
@Composable
fun dearbyHairline(): BorderStroke =
    BorderStroke(0.5.dp, if (isDearbyDark()) DarkHairline else LightHairline)

/**
 * 섹션 카드(웹 Card): 모서리 16. 라이트는 바탕색 면에 그림자, 다크는 한 단계 밝은 카드 면(#171A1B)에 0.5dp 흰색 6% 선이다.
 * 청록 덧칠(tonal elevation)은 없다
 */
@Composable
fun DearbyCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = MaterialTheme.shapes.medium
    val fill = cardFill()
    Surface(
        modifier = modifier.dearbyCardShadow(isDearbyDark(), shape, fill),
        shape = shape,
        color = fill,
        border = dearbyHairline(),
    ) {
        Column(content = content)
    }
}
