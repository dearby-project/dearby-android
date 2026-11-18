package io.wid.dearby.shared.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** 글자 크기 배율의 상한(탭 라벨 · 달력 칸처럼 칸 크기가 정해진 곳). 이 배율에서도 글자는 칸 안에 온전히 들어간다 */
const val CAPPED_FONT_SCALE = 1.3f

/** [content] 안의 글자 배율(기기의 글자 크기 설정)을 [max]까지만 키운다. 그보다 큰 설정은 [max]로 본다 */
@Composable
fun CapTextScale(max: Float = CAPPED_FONT_SCALE, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    if (density.fontScale <= max) {
        content()
    } else {
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, max),
            content = content,
        )
    }
}
