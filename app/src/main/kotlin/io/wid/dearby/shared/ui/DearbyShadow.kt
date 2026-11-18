package io.wid.dearby.shared.ui

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 면이 뜬 정도(시안의 그림자 셋). 모서리 · 면 색은 부르는 쪽이 정한다 */
enum class DearbyElevation(internal val dp: Dp, internal val alpha: Float) {
    /** 카드 · 줄 묶음 · 칩 · 타일: 시안 `0 2px 14px rgba(20,32,31,.08)` + `0 0 0 .5px rgba(0,0,0,.03)` */
    Card(8.dp, 0.16f),

    /** 떠 있는 유리 면(탭 막대 · 앱 막대 단추 묶음): 시안 `0 4px 16px rgba(0,0,0,.08)` */
    Float(10.dp, 0.20f),

    /** iOS 시스템 탭 막대의 아주 옅은 그림자(측정: 막대 아래 10pt 안에서 #FCFCFC → 흰색). 다크는 그림자가 없다 */
    Tab(6.dp, 0.08f),

    /** 청록 채움 단추의 청록빛 그림자: 시안 `0 8px 22px rgba(0,127,128,.3)` */
    Teal(10.dp, 0.40f),
}

private val Ambient = Color(0xFF14201F)
private val TealGlow = Color(0xFF007F80)

/**
 * 시안의 부드러운 그림자(2026-11-17 결정: 평평한 면 + 테두리 대신 시안 그대로). 라이트는 면 아래에 옅은 그림자,
 * 다크는 그림자가 보이지 않아 0.5dp 흰 선(6%)으로 윤곽을 준다(시안 `.dk`).
 * Android의 `Modifier.shadow`(고도 그림자)로 CSS의 번짐 그림자를 근사한 것이다. 면 색은 [shape] 안쪽에 부르는 쪽이 칠한다
 */
@Composable
fun Modifier.dearbyShadow(
    shape: Shape,
    elevation: DearbyElevation = DearbyElevation.Card,
    // Modifier.shadow의 기본처럼 안쪽 내용을 [shape]로 자른다. false면 그림자만 그리고 내용은 자르지 않는다
    clip: Boolean = true,
): Modifier = if (isDearbyDark()) {
    // 탭 막대(iOS 모양)는 유리 면이 직접 윤곽선을 그린다
    if (elevation == DearbyElevation.Tab) this else this.border(0.5.dp, DarkEdge, shape)
} else {
    val tint = if (elevation == DearbyElevation.Teal) TealGlow else Ambient
    this.shadow(
        elevation = elevation.dp,
        shape = shape,
        clip = clip,
        ambientColor = tint.copy(alpha = elevation.alpha * 0.5f),
        spotColor = tint.copy(alpha = elevation.alpha),
    ).then(
        // 시안의 `0 0 0 .5px rgba(0,0,0,.03)`: 흰 바탕 위에서 면의 가장자리를 또렷하게 하는 가는 선
        if (elevation ==
            DearbyElevation.Teal
        ) {
            Modifier
        } else {
            Modifier.border(0.5.dp, LightEdge, shape)
        },
    )
}

private val LightEdge = Color(0x0A000000)

private val DarkEdge = Color(0x0FFFFFFF)

/** 바깥 화면 바탕과 같은 색(스크롤 가장자리 페이드 · 떠 있는 막대 아래 가림에 쓴다) */
@Composable
internal fun pageColor(): Color = MaterialTheme.colorScheme.background
