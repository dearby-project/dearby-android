package io.wid.dearby.views.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ScheduleChanges
import io.wid.dearby.entities.timetable.TimetableBlock
import io.wid.dearby.features.todaychanges.HolidayNote
import io.wid.dearby.features.todaychanges.TodayChanges
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbySpacing
import java.time.LocalDate

/**
 * 홈의 오늘의 변경(계약 02 "Live 카드", 웹 `TodaySection`의 "오늘의 변경"과 같다): 쉬는 날 줄들과 취소된 회차 카드들을 모두 쌓는다.
 * 쉬는 날은 눌리지 않고, 취소된 회차는 누르면 활동 상세(바뀐 일정이 보인다)로 간다
 */
@Composable
internal fun TodayChangesSection(
    changes: TodayChanges,
    today: LocalDate,
    onOpenActivity: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        changes.holidays.forEach { HolidayLine(it, today) }
        changes.cancelled.forEach { block ->
            CancelledCard(block) { onOpenActivity(block.activityId) }
        }
    }
}

// "쉬는 날" 배지, 활동 이름(굵게), 날짜(여러 날이면 기간) · 이름. 한 덩어리로 읽는다
@Composable
private fun HolidayLine(note: HolidayNote, today: LocalDate) {
    val date = ScheduleChanges.holidayText(note.holiday, today)
    val spoken = "${ScheduleChanges.HOLIDAY}, ${note.activityName}, $date"
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        DearbyBadge(ScheduleChanges.HOLIDAY, kind = DearbyBadgeKind.Outline)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(note.activityName) }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                    append(" ")
                    append(date)
                }
            },
            modifier = Modifier.weight(1f).padding(top = 3.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

// 줄 그은 "활동 이름 · 일정 제목"(흐린 색), 아래 "이 날 일정이 취소됐어요", 오른쪽 "취소" 배지. 한 단추로 읽는다
@Composable
private fun CancelledCard(block: TimetableBlock, onClick: () -> Unit) {
    val title = listOfNotNull(block.activityName, block.title?.takeIf { it.isNotBlank() })
        .joinToString(" · ")
    val note = stringResource(R.string.my_timetable_cancelled)
    val spoken = listOfNotNull(
        ScheduleChanges.CANCELLED,
        block.activityName,
        block.title?.takeIf { it.isNotBlank() },
        note,
    ).joinToString(", ")
    DearbyCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = spoken
                    role = Role.Button
                },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textDecoration = TextDecoration.LineThrough,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DearbyBadge(ScheduleChanges.CANCELLED, kind = DearbyBadgeKind.Destructive)
        }
    }
}
