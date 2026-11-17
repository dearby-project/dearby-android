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
 * 줄 묶음(시안 `.igrp`): 옅은 트랙색 면 하나에 줄을 모은다(모서리 12, 그림자 없음. 라이트 `#F1F1F4`, 다크 `#1A1D1F`).
 * 줄 사이만 가는 구분선으로 나눈다
 */
@Composable
fun DearbyGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = trackFill(),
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
