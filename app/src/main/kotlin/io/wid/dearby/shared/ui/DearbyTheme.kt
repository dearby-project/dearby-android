package io.wid.dearby.shared.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// 시스템 설정을 따라 라이트·다크를 고른다. 색·글꼴은 아직 Material 3 기본값이고, 시안의 값은 화면을 만들 때 옮긴다
@Composable
fun DearbyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}
