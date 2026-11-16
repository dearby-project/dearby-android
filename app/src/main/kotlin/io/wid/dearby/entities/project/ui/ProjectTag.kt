package io.wid.dearby.entities.project.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 관련 앱 줄에 붙는 작은 글자 캡슐(시안 `출시` `직접 입력`). 회색 채움 대신 `출시`는 청록 옅은 바탕([released]),
 * `직접 입력`은 테두리만 쓴다
 */
@Composable
fun ProjectTag(text: String, released: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = if (released) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        border = if (released) {
            null
        } else {
            BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
            )
        },
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = if (released) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}
