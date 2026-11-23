package io.wid.dearby.widgets.matchqueue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.matchqueue.QueueItem
import io.wid.dearby.entities.matchqueue.queueStatusText
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.entities.program.ui.ProgramCover
import io.wid.dearby.shared.ui.controlFill
import io.wid.dearby.shared.ui.dearbySheetOutline
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.ActivityRow

/**
 * 대기열 카드의 프로그램 시트(시안 ㉒): 배너 → 이름 → 조직 · 종류 → 소개 → 분야 칩 → 개수 → 상태 제목(모집 중 · 모집 예정 · 모집 마감) 아래 행(이 카드의 활동).
 * 팔로우는 행동 줄과 겹쳐 두지 않는다. 모집 중 행을 누르면 그 활동의 상세를 연다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueProgramSheet(item: QueueItem, onOpenActivity: (String) -> Unit, onDismiss: () -> Unit) {
    val program = item.program
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = dearbySheetOutline(),
        containerColor = controlFill(),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ProgramCover(program)
            Text(
                program.name,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                listOfNotNull(
                    ProgramKind.label(program.kind),
                    program.hostName,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            program.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            val chips = (program.tags.map { it.name } + item.fields.map { it.name }).distinct()
            if (chips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    chips.forEach { Chip(it) }
                }
            }
            program.activityCounts?.let {
                Text(
                    stringResource(R.string.queue_counts, it.open, it.upcoming, it.closed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val now by rememberNow()
            Text(
                queueStatusText(item.activity, now) ?: stringResource(R.string.queue_open_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            )
            ActivityRow(
                activity = item.activity,
                onClick = { onOpenActivity(item.id) },
                horizontalPadding = 0.dp,
            )
        }
    }
}

@Composable
private fun Chip(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    )
}
