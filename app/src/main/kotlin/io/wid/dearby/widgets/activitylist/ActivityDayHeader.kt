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
import io.wid.dearby.core.dayHeading
import io.wid.dearby.shared.lib.seoulEpochSecond
import io.wid.dearby.shared.lib.toCore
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
    // 글자는 코어의 `dayHeading`이 정한다(`11월 9일` · `월요일` · 읽는 글 `11월 9일 월요일`)
    val heading = dayHeading(day.toCore(), today.seoulEpochSecond()) ?: return
    val spoken = listOfNotNull(heading.text, trailingSpoken).joinToString(" ")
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
        Text(heading.day, style = MaterialTheme.typography.titleLarge)
        Text(
            heading.weekday,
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

/**
 * 날짜 묶음의 소제목 한 글(`오늘` · `내일` · `11월 25일 (수)` · `날짜 없음`): [ActivityDayHeader]와 같은 자리 · 글자 크기로 [title] 하나만 둔다.
 * 내 활동 줄의 날짜 묶음(계약 02)이 쓴다
 */
@Composable
fun ActivityDayTitleHeader(
    title: String,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = DearbySpacing.gutter,
) {
    Text(
        title,
        modifier.fillMaxWidth()
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 18.dp,
                bottom = 2.dp,
            )
            .semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
}
