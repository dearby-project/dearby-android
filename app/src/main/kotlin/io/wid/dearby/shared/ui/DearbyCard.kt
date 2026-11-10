package io.wid.dearby.shared.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 상세 · 프로그램 · 조직 화면의 섹션 카드(시안: 모서리 16, 라이트는 ElevatedCard elevation 1).
 * 다크는 그림자 대신 0.5dp 흰색 6% 테두리로 경계를 내고 면은 바탕보다 한 단계 밝은 surfaceContainerHigh다
 */
@Composable
fun DearbyCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val dark = isSystemInDarkTheme()
    val shape = MaterialTheme.shapes.medium
    ElevatedCard(
        modifier = if (dark) modifier.border(0.5.dp, DarkCardBorder, shape) else modifier,
        shape = shape,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = if (dark) 0.dp else 1.dp),
        content = content,
    )
}

private val DarkCardBorder = Color.White.copy(alpha = 0.06f)
