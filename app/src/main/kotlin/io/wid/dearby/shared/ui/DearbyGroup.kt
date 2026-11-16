package io.wid.dearby.shared.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** 묶음 머리글(환경설정 · 리소스 · 연락처): 보조 13/400(웹 ListGroup 머리글). 첫 묶음 위에는 여백을 두지 않는다 */
@Composable
fun DearbyGroupHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = DearbySpacing.rowInset, top = 24.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}

/**
 * 줄 묶음: 바탕색 면 하나에 줄을 모은다(모서리 12). 면의 경계는 섹션 카드와 같은 방식이다: 라이트는 그림자, 다크는 0.5dp 선
 * (진한 외곽선을 두르지 않는다. 회색 채움도 쓰지 않는다). 줄 사이만 가는 구분선으로 나눈다
 */
@Composable
fun DearbyGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = MaterialTheme.shapes.small
    val color = MaterialTheme.colorScheme.background
    Surface(
        modifier = modifier.fillMaxWidth().dearbyControlShadow(isDearbyDark(), shape, color),
        shape = shape,
        color = color,
        border = dearbyHairline(),
    ) {
        Column(content = content)
    }
}

@Composable
fun DearbyGroupDivider() {
    HorizontalDivider(
        Modifier.padding(start = DearbySpacing.rowInset),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}
