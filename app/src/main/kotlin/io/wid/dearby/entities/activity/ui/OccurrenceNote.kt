package io.wid.dearby.entities.activity.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.wid.dearby.entities.activity.OccurrenceMark
import io.wid.dearby.entities.activity.ScheduleChanges
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind

/**
 * 반복 일정 아래의 회차 한 줄: 고친 회차는 `바뀜` 배지와 날짜 · 제목 · 바뀐 시각 · 장소, 취소한 회차는 `취소`(빨강 배지)와 줄 그은 날짜 · 제목.
 * 색만으로 알리지 않게 글자를 함께 둔다
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OccurrenceNoteLine(note: ScheduleChanges.Note) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // 일정 카드 줄은 웹과 같이 `바뀜`(민트) · `취소`(빨강), 시간표 칸은 [OccurrenceMarkBadge]의 `바뀐 일정`
        when (note.mark) {
            OccurrenceMark.Changed -> DearbyBadge(
                ScheduleChanges.CHANGED_SHORT,
                kind = DearbyBadgeKind.Mint,
            )

            OccurrenceMark.Cancelled -> OccurrenceMarkBadge(note.mark)
        }
        Text(
            note.text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textDecoration = if (note.mark == OccurrenceMark.Cancelled) {
                TextDecoration.LineThrough
            } else {
                null
            },
        )
    }
}

/** 회차 표시: 바뀐 일정은 선 배지, 취소는 빨강 배지(웹 Badge `destructive`) */
@Composable
fun OccurrenceMarkBadge(mark: OccurrenceMark) {
    when (mark) {
        OccurrenceMark.Changed -> DearbyBadge(
            ScheduleChanges.CHANGED,
            kind = DearbyBadgeKind.Outline,
        )

        OccurrenceMark.Cancelled -> DearbyBadge(
            ScheduleChanges.CANCELLED,
            kind = DearbyBadgeKind.Destructive,
        )
    }
}
