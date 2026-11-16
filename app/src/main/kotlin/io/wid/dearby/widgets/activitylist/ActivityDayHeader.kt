package io.wid.dearby.widgets.activitylist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.wid.dearby.shared.lib.dayText
import io.wid.dearby.shared.lib.weekdayText
import io.wid.dearby.shared.ui.DearbySpacing
import java.time.LocalDate

/**
 * 날짜 소제목(시안 `dh`): `11월 9일` 17/600 뒤에 `월요일` 13 보조색. 참여 이력은 오른쪽 끝에 청록 [trailing](`D-5`)을 더한다.
 * 화면 읽기에는 한 덩어리 제목이다([trailingSpoken]이 있으면 그 글을 읽는다)
 */
@Composable
fun ActivityDayHeader(
    day: LocalDate,
    today: LocalDate,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    trailingSpoken: String? = trailing,
    horizontalPadding: Dp = DearbySpacing.gutter,
) {
    val spoken = listOfNotNull(day.dayText(today), day.weekdayText(), trailingSpoken)
        .joinToString(" ")
    Row(
        modifier.fillMaxWidth()
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 18.dp,
                bottom = 2.dp,
            )
            .semantics(mergeDescendants = true) {
                heading()
                contentDescription = spoken
            },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(day.dayText(today), style = MaterialTheme.typography.titleLarge)
        Text(
            day.weekdayText(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (trailing != null) {
            Text(
                trailing,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
            )
        }
    }
}
