package io.wid.dearby.shared.ui

import androidx.compose.foundation.BorderStroke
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

/** 줄 묶음(웹 ItemGroup): 바탕색에 1dp 선을 두른 모서리 12의 면 하나에 줄을 모은다(회색 채움은 쓰지 않는다) */
@Composable
fun DearbyGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
