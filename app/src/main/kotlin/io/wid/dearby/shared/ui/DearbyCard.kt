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
 * 시트 · 대화상자 · 메뉴 · 입력칸처럼 그림자가 없는 면의 얇은 테두리 하나(앱의 구분선 색 `outlineVariant` 1dp).
 * 카드 · 줄 묶음 · 타일은 이것이 아니라 [dearbyShadow]로 띄운다
 */
@Composable
fun dearbyHairline(): BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

/**
 * 섹션 카드: 모서리 16. 라이트는 흰 면에 부드러운 그림자, 다크는 한 단계 밝은 카드 면(#202427)에 0.5dp 선([dearbyShadow]).
 * 청록 덧칠(tonal elevation)은 없다
 */
@Composable
fun DearbyCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Surface(
        modifier = modifier.dearbyShadow(shape),
        shape = shape,
        color = cardFill(),
    ) {
        Column(content = content)
    }
}
