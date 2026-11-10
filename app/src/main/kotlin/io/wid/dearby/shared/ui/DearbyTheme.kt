package io.wid.dearby.shared.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalDarkTheme = staticCompositionLocalOf { false }

/** 지금 화면이 다크인가. 시스템이 아니라 앱의 화면 모드를 따르므로 `isSystemInDarkTheme()` 대신 이것을 쓴다 */
@Composable
fun isDearbyDark(): Boolean = LocalDarkTheme.current

// 화면 모드(시스템 · 라이트 · 다크)에 따라 라이트 · 다크를 고른다. 브랜드 청록을 쓰므로 동적 색(Material You)은 쓰지 않는다
@Composable
fun DearbyTheme(mode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    CompositionLocalProvider(LocalDarkTheme provides dark) {
        MaterialTheme(
            colorScheme = if (dark) DearbyDarkColors else DearbyLightColors,
            typography = DearbyTypography,
            shapes = DearbyShapes,
            content = content,
        )
    }
}
