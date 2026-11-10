package io.wid.dearby.shared.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

// 시스템 설정을 따라 라이트 · 다크를 고른다(앱 안 따로 켜는 설정 없음). 브랜드 청록을 쓰므로 동적 색(Material You)은 쓰지 않는다
@Composable
fun DearbyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DearbyDarkColors else DearbyLightColors,
        typography = DearbyTypography,
        shapes = DearbyShapes,
        content = content,
    )
}
