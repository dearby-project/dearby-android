package io.wid.dearby.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** 개수 줄의 한 칸: `1 모집 중`의 `1`과 `모집 중` */
data class DearbyCount(val count: Int, val label: String)

/** 개수 줄(시안 `cnts`): 숫자는 굵은 본문색, 이름은 보조색 13. 좁으면 줄을 바꾼다 */
@Composable
fun DearbyCountLine(counts: List<DearbyCount>, modifier: Modifier = Modifier) {
    val numberColor = MaterialTheme.colorScheme.onSurface
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        counts.forEach { item ->
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = numberColor)) {
                        append(item.count.toString())
                    }
                    append(" ${item.label}")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
