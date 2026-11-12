package io.wid.dearby.widgets.matchqueue

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.wid.dearby.R
import io.wid.dearby.entities.matchqueue.QueueProgram
import io.wid.dearby.entities.matchqueue.QueueSample
import io.wid.dearby.entities.matchqueue.queueDday
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.program.ui.programKindIcon
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill

private val CardShape = RoundedCornerShape(20.dp)
private val Glass = Color.White.copy(alpha = 0.22f)
private const val LEAVE_MILLIS = 200
private const val FLY_SPAN = 1.1f
private val SwipeDistance = 60.dp

/**
 * 맞춤 대기열의 프로그램 카드(시안 ㉒): 커버 전면 + 아래 스크림, 그 위에 종류 · 조직 → 프로그램 이름 28/700 → 유리 태그 칩 → 마감 D-day 캡슐.
 * 커버가 없으면 브랜드 색 바탕 위쪽 가운데에 흰 상자의 로고 76을 둔다. 두 번 누르면 [onFollow], 위로 쓸어 넘기면 [onSkip].
 * [leaving]이 되면 위로 날아가고(0.2초) 끝나면 [onLeft]를 부른다. 제스처는 숨은 동작이라 같은 동작이 아래 행동 줄 버튼에도 있다
 */
@Composable
fun QueueProgramCard(
    program: QueueProgram,
    leaving: Boolean,
    onFollow: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fly = remember(program.id) { Animatable(0f) }
    val left = rememberUpdatedState(onLeft)
    LaunchedEffect(leaving) {
        if (leaving) {
            fly.animateTo(1f, tween(LEAVE_MILLIS))
            left.value()
        }
    }
    val swipe = with(LocalDensity.current) { SwipeDistance.toPx() }
    val coverLabel = stringResource(R.string.queue_cover_of, program.title)
    val skipLabel = stringResource(R.string.queue_action_skip)
    val followLabel = stringResource(R.string.queue_action_follow)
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
                    CustomAccessibilityAction(followLabel) {
                        onFollow()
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
            .clip(CardShape)
            .background(Color(program.color ?: DEFAULT_COLOR))
            .pointerInput(program.id) {
                detectTapGestures(onTap = { onOpen() }, onDoubleTap = { onFollow() })
            }
            .pointerInput(program.id) {
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (dragged < -swipe) onSkip() },
                    onVerticalDrag = { _, delta -> dragged += delta },
                )
            },
    ) {
        Cover(program, coverLabel)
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
            KindLine(program)
            Text(
                program.title,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 28.sp,
                    lineHeight = 32.sp,
                ),
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            if (program.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    maxLines = 2,
                ) {
                    program.tags.forEach { TagChip(it.icon, it.text) }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Deadline(program)
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onOpen,
                    modifier = Modifier.size(36.dp).background(Glass, CircleShape),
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

private const val DEFAULT_COLOR = 0xFF007F80

@Composable
private fun Cover(program: QueueProgram, label: String) {
    if (program.cover != null) {
        Image(
            painterResource(program.cover),
            contentDescription = label,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    } else if (program.logo != null) {
        Box(Modifier.fillMaxSize().padding(top = 96.dp), contentAlignment = Alignment.TopCenter) {
            Image(
                painterResource(program.logo),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(10.dp),
            )
        }
    }
}

@Composable
private fun KindLine(program: QueueProgram) {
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
        if (program.logo != null) {
            Image(
                painterResource(program.logo),
                contentDescription = null,
                modifier = Modifier.size(
                    16.dp,
                ).clip(RoundedCornerShape(4.dp)).background(Color.White),
            )
        }
        Text(
            program.organization,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun TagChip(icon: String?, text: String) {
    Row(
        Modifier.clip(
            RoundedCornerShape(percent = 50),
        ).background(Glass).padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        tagIcon(icon)?.let {
            Icon(it, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

// 마감(모집 중) 또는 시작(모집 예정)을 D-day 캡슐로. 모집 예정은 "마감" 없이 같은 D-day만 쓴다(시안 배지 규칙)
@Composable
private fun Deadline(program: QueueProgram) {
    val text = when {
        program.deadline != null ->
            stringResource(R.string.queue_deadline, queueDday(program.deadline, QueueSample.NOW))

        program.opensAt != null -> queueDday(program.opensAt, QueueSample.NOW)

        else -> return
    }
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

private fun tagIcon(name: String?): ImageVector? = when (name) {
    "eligibility" -> Icons.Outlined.School
    "period" -> Icons.Outlined.DateRange
    "free" -> Icons.Outlined.Paid
    "benefit" -> Icons.Outlined.AutoAwesome
    "field" -> Icons.Outlined.Category
    else -> null
}
