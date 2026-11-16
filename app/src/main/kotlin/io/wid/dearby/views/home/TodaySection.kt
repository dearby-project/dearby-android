package io.wid.dearby.views.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewTimeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.OccurrenceMark
import io.wid.dearby.entities.activity.ScheduleChanges
import io.wid.dearby.entities.activity.ScheduleNotes
import io.wid.dearby.entities.activity.ui.OccurrenceMarkBadge
import io.wid.dearby.entities.timetable.TimetableEntry
import io.wid.dearby.entities.timetable.TodayCard
import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.lib.weekdayText
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbySpacing
import java.time.LocalDate

/**
 * 홈 맨 위의 "오늘"(계약 "홈의 오늘과 내 활동", 서버 timetable.md "오늘 카드", 시안 MyApps): 빠른 단추 `오늘 시간표`(진행 중인 칸이 있으면
 * LIVE 점)와 오늘 걸친 칸의 카드(둘까지). 카드는 `오늘` · 날짜, 활동 이름, 시각 · 장소, 진행 중이면 `LIVE`, 그 아래 `지금` · `다음` 줄.
 * 고를 시간대는 제목 없이 "고를 항목 n개"와 `고르기`(계약). 카드를 누르면 그 활동의 시간표(내 일정), 고르기는 전체로 간다.
 * 카드가 없으면 이 묶음 전체를 그리지 않는다. 고친 회차는 `바뀐 일정`, 보강 일정은 `보강`을 붙인다([notes], 활동 id별)
 */
@Composable
internal fun TodaySection(
    cards: List<TodayCard>,
    notes: Map<String, ScheduleNotes>,
    today: LocalDate,
    onOpenMyTimetable: () -> Unit,
    onOpenTimetable: (activityId: String, choose: Boolean) -> Unit,
) {
    if (cards.isEmpty()) return
    Column(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DearbyMintButton(onClick = onOpenMyTimetable) {
            if (cards.any { it.live }) {
                Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.error, CircleShape))
                Spacer(Modifier.width(6.dp))
            }
            Icon(
                Icons.Outlined.ViewTimeline,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.home_today_timetable))
        }
        cards.take(2).forEach { card ->
            TodayCardView(card, notes[card.block.activityId], today, onOpenTimetable)
        }
    }
}

@Composable
private fun TodayCardView(
    card: TodayCard,
    note: ScheduleNotes?,
    today: LocalDate,
    onOpenTimetable: (String, Boolean) -> Unit,
) {
    // 고친 회차면 `바뀐 일정`과 바꾼 제목 · 장소, 보강 일정이면 `보강`(서버 칸은 일정의 제목 · 장소를 싣는다)
    val schedule = note?.let { ScheduleChanges.schedule(it.activity, card.block.scheduleId) }
    val change = ScheduleChanges.exceptionOn(schedule, card.block.from?.date)
        ?.takeIf { !it.cancelled }
    val block = card.block.copy(
        title = ActivityLabels.nonEmpty(change?.title) ?: card.block.title,
        place = change?.place ?: card.block.place,
    )
    DearbyCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().clickable { onOpenTimetable(block.activityId, false) }
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        R.string.home_today,
                        today.monthValue,
                        today.dayOfMonth,
                        today.weekdayText(),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (change != null) {
                    OccurrenceMarkBadge(OccurrenceMark.Changed)
                    Spacer(Modifier.width(6.dp))
                }
                if (schedule?.makeup == true) {
                    DearbyBadge(ScheduleChanges.MAKEUP, kind = DearbyBadgeKind.Mint)
                    Spacer(Modifier.width(6.dp))
                }
                if (card.live) DearbyBadge(stringResource(R.string.home_today_live))
            }
            Text(
                listOfNotNull(block.activityName, block.title).joinToString(" · "),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val line = listOfNotNull(
                listOfNotNull(block.from?.time?.clockText(), block.to?.time?.clockText())
                    .joinToString(" ~ ").ifEmpty { null },
                block.place?.let {
                    ActivityLabels.nonEmpty(it.name)
                        ?: ActivityLabels.nonEmpty(it.short)
                },
            ).joinToString(" · ")
            if (line.isNotEmpty()) {
                Text(
                    line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (card.state == "ENDED") {
                Text(
                    stringResource(R.string.home_today_ended),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            card.current?.let {
                NowLine(R.string.home_today_now, it) { onOpenTimetable(block.activityId, true) }
            }
            card.next?.let {
                NowLine(R.string.home_today_next, it) { onOpenTimetable(block.activityId, true) }
            }
        }
    }
}

// `지금` · `다음` 한 줄: 제목(고를 시간대면 "고를 항목 n개"와 고르기)과 시각
@Composable
private fun NowLine(label: Int, entry: TimetableEntry, onChoose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(36.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                if (entry.isChoice) {
                    stringResource(R.string.timetable_choice_count, entry.count ?: 0)
                } else {
                    entry.item?.title.orEmpty()
                },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(entry.start?.time, entry.end?.time).joinToString(" ~ "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (entry.isChoice) {
            DearbyMintButton(onClick = onChoose) { Text(stringResource(R.string.timetable_choose)) }
        }
    }
}
