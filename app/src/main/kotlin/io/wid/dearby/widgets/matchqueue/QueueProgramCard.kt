package io.wid.dearby.widgets.matchqueue

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ContextualFlowRow
import androidx.compose.foundation.layout.ContextualFlowRowOverflow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.matchqueue.QueueItem
import io.wid.dearby.entities.matchqueue.queueDday
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.entities.program.ui.programKindIcon
import io.wid.dearby.shared.lib.EndOfDay
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.dearbyShadow
import io.wid.dearby.shared.ui.rememberNow
import java.time.LocalDateTime

private val CardShape = RoundedCornerShape(20.dp)

// 카드 위 칩 · ⓘ 단추: 반투명 유리 대신 불투명한 어두운 면에 얇은 테두리(그림자 · 유리 없이 평평하게)
private val ChipFill = Color(0xFF26292B)
private val ChipBorder = Color(0xFF454A4D)
private const val LEAVE_MILLIS = 200
private const val FLY_SPAN = 1.1f

/**
 * 맞춤 대기열의 카드 한 장(시안 ㉒): 커버 전면 + 아래 스크림, 그 위에 종류 · 여는 쪽 → 활동 이름 → 유리 칩(활동 기간 · 장소 ·
 * 이유 칩에 없는 분야, 두 줄까지) → 마감 D-day 캡슐 · ⓘ. 커버가 없으면 브랜드 색 바탕에 로고. 한 번 누르면 [onOpen], 두 번 누르면 [onLike](찜).
 * 넘기는 것은 바깥의 세로 페이저가 맡는다. [leaving]이 되면 위로 날아가고(0.2초) 끝나면 [onLeft]를 부른다.
 * 제스처는 숨은 동작이라 같은 동작이 아래 행동 줄과 TalkBack 사용자 지정 동작에도 있다
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun QueueProgramCard(
    item: QueueItem,
    leaving: Boolean,
    onLike: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val program = item.program
    val fly = remember(item.id) { Animatable(0f) }
    val left = rememberUpdatedState(onLeft)
    LaunchedEffect(leaving) {
        if (leaving) {
            fly.animateTo(1f, tween(LEAVE_MILLIS))
            left.value()
        }
    }
    val skipLabel = stringResource(R.string.queue_action_skip)
    val likeLabel = stringResource(R.string.queue_action_bookmark)
    val dismissLabel = stringResource(R.string.queue_action_dismiss)
    val infoLabel = stringResource(R.string.queue_info)
    Box(
        modifier
            .graphicsLayer {
                translationY = -size.height * FLY_SPAN * fly.value
                alpha = 1f - fly.value
            }
            .semantics {
                // 제스처 대신 TalkBack용 사용자 지정 동작
                customActions = listOf(
                    CustomAccessibilityAction(skipLabel) {
                        onSkip()
                        true
                    },
                    CustomAccessibilityAction(likeLabel) {
                        onLike()
                        true
                    },
                    CustomAccessibilityAction(dismissLabel) {
                        onDismiss()
                        true
                    },
                    CustomAccessibilityAction(infoLabel) {
                        onOpen()
                        true
                    },
                )
            }
            .dearbyShadow(CardShape)
            .clip(CardShape)
            // 눌림 표시(리플)가 있는 한 번 누르기 · 두 번 누르기
            .combinedClickable(onClick = onOpen, onDoubleClick = onLike),
    ) {
        QueueCover(program, logoSize = 76.dp, modifier = Modifier.matchParentSize())
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.3f to Color.Black.copy(alpha = 0.8f),
                        1f to Color.Black.copy(alpha = 0.85f),
                    ),
                )
                .padding(start = 18.dp, end = 18.dp, top = 40.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KindLine(item)
            Text(
                item.activity.name,
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
            )
            val chips = chips(item)
            if (chips.isNotEmpty()) {
                // 두 줄에 안 들어가는 칩은 말없이 사라지지 않고 "+n" 칩으로 센다
                ContextualFlowRow(
                    itemCount = chips.size,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    maxLines = 2,
                    overflow = ContextualFlowRowOverflow.expandIndicator {
                        TagChip(null, "+${totalItemCount - shownItemCount}")
                    },
                ) { index ->
                    chips[index].let { TagChip(it.first, it.second) }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Deadline(item)
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onOpen,
                    modifier = Modifier.size(36.dp).background(ChipFill, CircleShape)
                        .border(1.dp, ChipBorder, CircleShape),
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = infoLabel,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

// 카드의 유리 칩: 활동 기간 · 장소 · 이유 칩에 없는 분야(공백 · 가운뎃점을 빼고 견준다)
@Composable
private fun chips(item: QueueItem): List<Pair<ImageVector?, String>> {
    val now by rememberNow()
    val today = seoulToday(now)
    val reasons = item.reasons.map(::squash)
    return buildList {
        ActivityLabels.headPeriod(item.activity.period, today)?.let {
            add(Icons.Outlined.DateRange to it)
        }
        item.activity.place?.let { place ->
            (place.short ?: place.name)?.takeIf { it.isNotBlank() }
                ?.let { add(Icons.Outlined.Place to it) }
        }
        item.fields.filter { squash(it.name) !in reasons }.forEach { add(null to it.name) }
    }
}

private fun squash(text: String) = text.filter { it.isLetterOrDigit() }.lowercase()

@Composable
private fun KindLine(item: QueueItem) {
    val program = item.program
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            painterResource(programKindIcon(program.kind)),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.size(14.dp),
        )
        Text(
            "${ProgramKind.label(program.kind).orEmpty()} ·",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.8f),
        )
        ProgramThumbnail(program, 16.dp)
        Text(
            program.hostName ?: program.name,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun TagChip(icon: ImageVector?, text: String) {
    Row(
        Modifier.clip(
            RoundedCornerShape(percent = 50),
        ).background(ChipFill).border(1.dp, ChipBorder, RoundedCornerShape(percent = 50))
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        icon?.let {
            Icon(it, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

// 모집 마감(모집 예정이면 시작)을 D-day 캡슐로 `D-3 · 마감`. 날짜를 모르거나 그 시각이 지났으면 캡슐이 없다
@Composable
private fun Deadline(item: QueueItem) {
    val now by rememberNow()
    val text = queueDday(item.activity.recruitmentStatus, item.activity.recruitment, now)
        ?: return
    Row(
        Modifier.clip(
            RoundedCornerShape(percent = 50),
        ).background(TealFill).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            Icons.Outlined.Flag,
            contentDescription = null,
            tint = OnTealFill,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = OnTealFill,
            fontWeight = FontWeight.Bold,
        )
    }
}
