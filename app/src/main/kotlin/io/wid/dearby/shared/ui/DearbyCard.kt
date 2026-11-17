package io.wid.dearby.shared.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 면의 경계: 그림자 · 유리 없이 평평한 면에 얇은 테두리 하나(앱의 구분선 색 `outlineVariant` 1dp, 두 모드 같다).
 * 카드 · 줄 묶음 · 타일 · 바탕색 버튼이 모두 이것을 두른다(2026-11-17 결정: Material 기본 모양 대신 Dearby 디자인 하나)
 */
@Composable
fun dearbyHairline(): BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

/**
 * 섹션 카드(웹 Card): 모서리 16. 라이트는 바탕색, 다크는 한 단계 밝은 카드 면(#171A1B)에 [dearbyHairline] 테두리를 두른다.
 * 그림자 · 청록 덧칠(tonal elevation)은 없다
 */
@Composable
fun DearbyCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = cardFill(),
        border = dearbyHairline(),
    ) {
        Column(content = content)
    }
}
