package io.wid.dearby.views.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.myactivity.ActivityTasks
import io.wid.dearby.entities.myactivity.ApplyingProgress
import io.wid.dearby.entities.myactivity.CardBadge
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityCardLabels
import io.wid.dearby.entities.myactivity.StageCell
import io.wid.dearby.entities.myactivity.TrackState
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.TealFill
import java.time.Instant
import java.time.LocalDate

/** 구역 소제목(시안 14): 제목 오른쪽에 보조 글이 같은 줄에 놓인다 */
@Composable
internal fun HomeSectionHeader(title: String, sub: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(
            start = DearbySpacing.gutter,
            end = DearbySpacing.gutter,
            top = 16.dp,
            bottom = 4.dp,
        ),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        if (!sub.isNullOrEmpty()) {
            Text(
                sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 지원 중 카드(시안 14): 종류 · 주최, 활동 이름, 오른쪽에 `D-3 · 발표`. 선발 단계가 여럿이면 가로 진행 막대(지난 단계 채움, 지금 단계 빗금,
 * 아래에 이름 줄), 하나뿐이거나 앱 참여 승인 대기면 `승인 대기`와 "결과가 나오면 알려 드려요". 카드 전체가 그 활동의 상세로 가는 버튼이다
 */
@Composable
internal fun ApplyingCard(item: MyActivity, now: Instant, onClick: () -> Unit) {
    val badge = MyActivityCardLabels.applyingBadge(item, now)
    val progress = MyActivityCardLabels.progress(item)
    val stages = (progress as? ApplyingProgress.Stages)?.cells
    val pendingText = stringResource(R.string.home_card_pending)
    val notifyText = stringResource(R.string.home_card_pending_note)
    val spoken = listOfNotNull(
        item.activity.name,
        badge?.spoken,
        stages?.let(MyActivityCardLabels::stagesSpoken) ?: "$pendingText, $notifyText",
    ).joinToString(", ")
    CardFrame(item, onClick, spoken) {
        CardHead(item) {
            if (badge != null) {
                DearbyBadge(badge.text, spoken = badge.spoken)
            } else if (stages == null) {
                PendingPill(pendingText)
            }
        }
        if (stages != null) {
            StageBar(stages)
        } else {
            Text(
                notifyText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 참가 중 카드(시안 14): 종류 · 주최, 활동 이름, 오른쪽에 `D-4 · 과제`, 아래에 "3주차 과제 4개 중 1개를 냈어요" 한 줄 */
@Composable
internal fun ParticipatingCard(
    item: MyActivity,
    tasks: ActivityTasks?,
    today: LocalDate,
    now: Instant,
    onClick: () -> Unit,
) {
    val badge = MyActivityCardLabels.participatingBadge(item, tasks, now)
    val line = MyActivityCardLabels.participatingLine(item, tasks, today)
    val spoken = listOfNotNull(item.activity.name, badge?.spoken, line).joinToString(", ")
    CardFrame(item, onClick, spoken) {
        CardHead(item) { badge?.let { DearbyBadge(it.text, spoken = it.spoken) } }
        line?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CardFrame(
    item: MyActivity,
    onClick: () -> Unit,
    spoken: String,
    content: @Composable () -> Unit,
) {
    DearbyCard(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter, vertical = 5.dp),
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clickable(
                    onClickLabel = stringResource(R.string.activity_open_detail),
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(16.dp)
                .clearAndSetSemantics { contentDescription = spoken },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
        }
    }
}

// 머리 줄: 종류 · 주최(작은 글), 활동 이름, 오른쪽 위 배지
@Composable
private fun CardHead(item: MyActivity, badge: @Composable () -> Unit) {
    val program = item.activity.program
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            val meta = listOfNotNull(ProgramKind.label(program.kind), program.hostName)
                .joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(
                    meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                item.activity.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(Modifier.padding(top = 2.dp)) { badge() }
    }
}

// 승인 대기 알약: 선만(회색 테두리, 보조 글자)
@Composable
private fun PendingPill(text: String) {
    Surface(
        shape = RoundedCornerShape(percent = 50),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1,
        )
    }
}

// 선발 진행 막대: 지난 단계는 청록 채움, 지금 단계는 청록 빗금, 남은 단계는 옅은 면. 아래에 단계 이름 줄(지금 단계는 굵게)
@Composable
private fun StageBar(cells: List<StageCell>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            cells.forEach { StageSegment(it.state, Modifier.weight(1f)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            cells.forEach { cell ->
                Text(
                    cell.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (cell.state == TrackState.Upcoming) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    fontWeight = if (cell.state == TrackState.Current) FontWeight.Bold else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StageSegment(state: TrackState, modifier: Modifier) {
    val light = MaterialTheme.colorScheme.primaryContainer
    val shape = RoundedCornerShape(3.dp)
    val base = modifier.height(6.dp).clip(shape)
    when (state) {
        TrackState.Past -> Row(base.background(TealFill)) {}

        TrackState.Upcoming -> Row(base.background(light)) {}

        // 빗금: 135도 방향의 청록 줄(굵기 4, 간격 8)이 옅은 면 위에 반복된다
        TrackState.Current -> Row(
            base.background(light).drawWithContent {
                drawContent()
                val stroke = 4.dp.toPx()
                val step = 8.dp.toPx()
                clipRect {
                    var x = -size.height
                    while (x < size.width) {
                        drawLine(
                            TealFill,
                            Offset(x, size.height),
                            Offset(x + size.height, 0f),
                            strokeWidth = stroke,
                        )
                        x += step
                    }
                }
            },
        ) {}
    }
}
