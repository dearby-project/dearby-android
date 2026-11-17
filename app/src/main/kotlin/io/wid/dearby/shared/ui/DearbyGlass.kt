package io.wid.dearby.shared.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

// 시안의 `.glass`(`rgba(255,255,255,.74)` + `blur(18px)` + 0.5px 선 + 그림자)와 다크 `rgba(36,40,43,.72)`.
// 흐림은 Android 12(API 31) 이상의 RenderEffect로 그린다: 흐리게 할 화면 내용을 [DearbyBackdropHost]가 한 번 더 녹화해 두고,
// 유리 면이 자기 자리의 조각을 흐려 깐다. 시안의 `saturate(1.6)`은 따르지 않는다. 12 미만이거나 뒤 화면을 모를 때(시트 위 등)는
// 같은 색을 더 진하게 올린 반투명 면으로 근사한다(README "테마")

/** 유리 뒤에 흐려 보일 화면 내용의 녹화본 */
@Stable
class DearbyBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
}

private val LocalDearbyBackdrop = staticCompositionLocalOf<DearbyBackdrop?> { null }

/**
 * 뒤 화면을 흐리게 보이는 유리 면의 바탕이 되는 영역. [content]는 녹화되어 [overlay]의 유리 면([DearbyGlass])에 흐려 비치고,
 * [overlay]는 녹화되지 않아 자기 자신을 비추는 순환이 없다. 둘 다 같은 크기의 칸을 채운다
 */
@Composable
fun DearbyBackdropHost(
    modifier: Modifier = Modifier,
    overlay: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val layer = rememberGraphicsLayer()
    val backdrop = remember(layer) { DearbyBackdrop(layer) }
    Box(modifier.onGloballyPositioned { backdrop.origin = it.positionInRoot() }) {
        Box(
            Modifier.matchParentSize().drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            },
            content = content,
        )
        CompositionLocalProvider(LocalDearbyBackdrop provides backdrop) { overlay() }
    }
}

private const val BLUR_DP = 18

/**
 * 떠 있는 유리 면. [shape]로 잘라 [DearbyElevation.Float] 그림자를 두르고 흐린 뒤 화면 + 반투명 색 + 0.5dp 선을 겹친다.
 * 안쪽 내용은 흐려지지 않는다
 */
@Composable
fun DearbyGlass(
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdrop = LocalDearbyBackdrop.current
    val blur = backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dark = isDearbyDark()
    // 흐림이 있으면 시안 값 그대로, 없으면 뒤 내용이 비치지 않도록 불투명에 가깝게
    val tint = when {
        dark && blur -> Color(0xB8242A2B)
        dark -> Color(0xF2242A2B)
        blur -> Color(0xBDFFFFFF)
        else -> Color(0xF5FFFFFF)
    }
    var position by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier
            .dearbyShadow(shape, DearbyElevation.Float)
            .clip(shape)
            .onGloballyPositioned { position = it.positionInRoot() },
    ) {
        if (blur && backdrop != null) {
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        val radius = BLUR_DP.dp.toPx()
                        renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                    }
                    .drawBehind {
                        val shift = position - backdrop.origin
                        translate(-shift.x, -shift.y) {
                            drawLayer(backdrop.layer)
                        }
                    },
            )
        }
        Box(Modifier.matchParentSize().background(tint).border(0.5.dp, glassEdge(), shape))
        content()
    }
}
