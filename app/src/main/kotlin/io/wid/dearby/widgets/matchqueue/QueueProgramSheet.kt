package io.wid.dearby.widgets.matchqueue

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.matchqueue.QueueActivity
import io.wid.dearby.entities.matchqueue.QueueProgram
import io.wid.dearby.entities.matchqueue.QueueSample
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.shared.ui.dearbySheetOutline
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DeadlineFormat = DateTimeFormatter.ofPattern("M월 d일 (E) HH:mm", Locale.KOREAN)

/**
 * 대기열 카드의 프로그램 시트(웹 ProgramScreen과 같은 조립, 시안 ㉒): 배너 → 이름 → 조직 → 종류 → 태그 · 분야 → 개수 → 모집 중 행.
 * 앱에 실제 프로그램 화면이 생기기 전까지 대기열 전용으로 예시 데이터로 만든다. 팔로우는 행동 줄과 겹쳐 두지 않고,
 * 모집 중 행은 서버에 없는 예시 활동이라 눌러도 열리지 않는다(표시만)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueProgramSheet(program: QueueProgram, onDismiss: () -> Unit) {
    val open = program.activityIds.mapNotNull { id ->
        QueueSample.activities.firstOrNull { it.id == id && it.deadline.isAfter(QueueSample.NOW) }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = dearbySheetOutline(),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier.verticalScroll(
                rememberScrollState(),
            ).padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Banner(program)
            Text(
                program.title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "${ProgramKind.label(program.kind).orEmpty()} · ${program.organization}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (program.desc.isNotEmpty()) {
                Text(
                    program.desc,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            val chips = program.tags.map { it.text } + program.fields
            if (chips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    chips.forEach { Chip(it) }
                }
            }
            Text(
                stringResource(
                    R.string.queue_counts,
                    program.counts[0],
                    program.counts[1],
                    program.counts[2],
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (open.isNotEmpty()) {
                Text(
                    stringResource(R.string.queue_open_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                )
                open.forEachIndexed { index, activity ->
                    if (index >
                        0
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    ActivityLine(activity)
                }
            }
        }
    }
}

@Composable
private fun Banner(program: QueueProgram) {
    val shape = MaterialTheme.shapes.large
    val logoShape = MaterialTheme.shapes.small
    val logoTile = MaterialTheme.colorScheme.background
    Box(
        Modifier.fillMaxWidth().height(
            160.dp,
        ).clip(shape).background(Color(program.color ?: 0xFF007F80)),
        contentAlignment = Alignment.Center,
    ) {
        if (program.cover != null) {
            Image(
                painterResource(program.cover),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(160.dp),
            )
        } else if (program.logo != null) {
            Image(
                painterResource(program.logo),
                contentDescription = null,
                modifier = Modifier.size(
                    76.dp,
                ).clip(logoShape).background(logoTile).padding(10.dp),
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

// 모집 중 예시 활동 한 줄: 썸네일 · 조직 · 이름 · 마감 · 장소(표시만)
@Composable
private fun ActivityLine(activity: QueueActivity) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val shape = MaterialTheme.shapes.small
        val logoShape = MaterialTheme.shapes.extraSmall
        val logoTile = MaterialTheme.colorScheme.background
        Box(
            Modifier.size(64.dp).clip(shape).background(Color(activity.color ?: 0xFF007F80)),
            contentAlignment = Alignment.Center,
        ) {
            if (activity.cover != null) {
                Image(
                    painterResource(activity.cover),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp),
                )
            } else if (activity.logo != null) {
                Image(
                    painterResource(activity.logo),
                    contentDescription = null,
                    modifier = Modifier.size(
                        36.dp,
                    ).clip(logoShape).background(logoTile).padding(4.dp),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                activity.host,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                activity.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(
                    R.string.queue_activity_deadline,
                    activity.deadline.format(DeadlineFormat),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            activity.placeShort?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
