package io.wid.dearby.views.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.timetable.Timetable
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbyOutlineButton

private const val PREVIEW_ROWS = 3

/**
 * 활동 상세의 시간표 요약(시안 Event "시간표"): 첫 날의 앞 몇 줄과 `시간표 전체 보기`, 확정된 참가자에게 골라 담을 항목이 있으면 `세션 고르기`.
 * 활동 페이지의 요약은 고르는 화면이 아니라서 골라 담는 항목의 제목은 보이지 않고 같은 시간대의 개수만 적는다(계약)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimetableSummaryCard(timetable: Timetable, onOpen: (choose: Boolean) -> Unit) {
    val items = timetable.sections.flatMap { it.items }
    if (items.isEmpty()) return
    val firstDay = timetable.sections.first { it.items.isNotEmpty() }.let { s ->
        s.items.filter {
            it.start.day ==
                s.items.first().start.day
        }
    }
    // 같은 시간대의 골라 담는 항목은 한 줄로 묶는다
    val rows = firstDay.groupBy {
        if (it.pickable) "p${it.start.minutes}" else it.id
    }.values.take(PREVIEW_ROWS)
    val pickable = items.any { it.pickable }
    DearbyCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.timetable_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            rows.forEach { group ->
                val first = group.first()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        "${first.start.time} ~ ${first.end.time}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        softWrap = false,
                        modifier = Modifier.width(
                            96.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.8f),
                        ),
                    )
                    Text(
                        if (first.pickable) {
                            stringResource(R.string.timetable_parallel, group.size)
                        } else {
                            first.title
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DearbyOutlineButton(onClick = { onOpen(false) }) {
                    Text(stringResource(R.string.timetable_open_all))
                }
                if (timetable.participant && pickable) {
                    DearbyMintButton(onClick = { onOpen(true) }) {
                        Text(stringResource(R.string.timetable_choose_sessions))
                    }
                }
            }
        }
    }
}
