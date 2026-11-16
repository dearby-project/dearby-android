package io.wid.dearby.views.matchqueue

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.matchqueue.MatchQueueState
import io.wid.dearby.entities.matchqueue.MatchQueueStore
import io.wid.dearby.entities.matchqueue.QueueProgram
import io.wid.dearby.entities.matchqueue.QueueSignal
import io.wid.dearby.entities.matchqueue.QueueStage
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyButtonSize
import io.wid.dearby.shared.ui.DearbyDropdownMenu
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.cardFill
import io.wid.dearby.shared.ui.isDearbyDark
import io.wid.dearby.shared.ui.rememberReduceMotion
import io.wid.dearby.widgets.matchqueue.QueueEnd
import io.wid.dearby.widgets.matchqueue.QueueIntro
import io.wid.dearby.widgets.matchqueue.QueueProgramCard
import io.wid.dearby.widgets.matchqueue.QueueProgramSheet

/**
 * 맞춤 대기열 전체 화면(시안 ㉒-0 → ㉒ → ㉒-b). 홈 카드를 누르면 열리고 탭 막대가 숨는다.
 * 진입 화면은 처음 한 번만이고(보다 말고 다시 들어오면 카드로 바로 간다), 카드 단계는 위에 닫기 · "3 / 7" · ⋯, 아래에 행동 줄(관심 없음 · 건너뛰기 · 팔로우),
 * 다 보면 끝 화면(더 받기 · 홈으로)이다. 카드를 넘기면 위로 날아가고(동작 줄이기면 바로 바뀐다) 다음 카드가 나온다.
 * 카드를 한 번 누르거나 ⓘ를 누르면 프로그램 시트가 열린다(앱에 실제 프로그램 화면이 생기기 전까지 대기열 전용 예시 시트)
 */
@Composable
fun MatchQueueScreen(store: MatchQueueStore, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val state by store.state.collectAsState()
    when (state.stage) {
        QueueStage.Intro -> Box(modifier.fillMaxSize()) {
            QueueIntro(state.stack, onStart = store::start)
            CloseButton(onClose, Modifier.align(Alignment.TopEnd).padding(16.dp))
        }

        QueueStage.Cards, QueueStage.End -> QueueBody(state, store, onClose, modifier)
    }
}

@Composable
private fun QueueBody(
    state: MatchQueueState,
    store: MatchQueueStore,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val reduce = rememberReduceMotion()
    val ended = state.stage == QueueStage.End
    // 카드를 넘기는 중(위로 날아가는 중). 카드가 바뀌면 새로 시작한다
    var leaving by remember(state.index) { mutableStateOf(false) }
    // 프로그램 시트가 열려 있는가(카드나 ⓘ를 누르면 열린다)
    var sheet by remember(state.index) { mutableStateOf(false) }
    // 카드를 보기 시작한 때: 건너뛰기가 이른지 가르는 기준
    val shownAt = remember(state.index) { SystemClock.elapsedRealtime() }
    val program = state.program
    // 단계가 바뀌면 TalkBack 초점을 새 단계의 첫 요소(닫기)로 옮긴다
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(state.stage) { closeFocus.requestFocus() }

    fun leave(signal: QueueSignal?) {
        if (program == null || leaving) return
        signal?.let { QueueSignal.send(it, program.id) }
        // 처리 중에는 입력을 막는다(연타로 신호가 겹치거나 카드가 두 장 넘어가지 않게). 동작 줄이기면 바로 다음 카드
        leaving = true
        if (reduce) store.next(state.index)
    }

    fun openSheet() {
        if (program == null) return
        QueueSignal.send(QueueSignal.OPEN_DETAIL, program.id)
        sheet = true
    }

    fun skip() {
        val early =
            SystemClock.elapsedRealtime() - shownAt < QueueSignal.SKIP_EARLY_WITHIN.toMillis()
        leave(if (early) QueueSignal.SKIP_EARLY else QueueSignal.COMPLETE)
    }

    if (sheet && program != null) QueueProgramSheet(program, onDismiss = { sheet = false })
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            TopRow(
                closeFocus = closeFocus,
                position = if (ended) state.total else state.index + 1,
                total = state.total,
                moreEnabled = !ended,
                onClose = onClose,
                onDismiss = { leave(QueueSignal.DISMISS) },
                onLessField = { leave(QueueSignal.LESS_FIELD) },
                onHide = { leave(null) },
            )
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp)) {
                AnimatedContent(
                    targetState = if (ended || program == null) null else program,
                    transitionSpec = { fadeIn(tween(100)) togetherWith fadeOut(tween(0)) },
                    label = "queue-card",
                ) { shown ->
                    if (shown == null) {
                        QueueEnd()
                    } else {
                        CardStage(
                            program = shown,
                            hasNext = state.index + 1 < state.total,
                            leaving = leaving,
                            onFollow = { leave(QueueSignal.LIKE) },
                            onSkip = ::skip,
                            onDismiss = { leave(QueueSignal.DISMISS) },
                            onOpen = ::openSheet,
                            onLeft = { store.next(state.index) },
                        )
                    }
                }
            }
            ActionRow(
                ended = ended,
                onDismiss = { leave(QueueSignal.DISMISS) },
                onSkip = ::skip,
                onFollow = { leave(QueueSignal.LIKE) },
                onRefill = store::refill,
                onHome = onClose,
            )
        }
    }
}

// 이유 칩 줄 → 카드(뒤에 살짝 보이는 다음 카드 포함)
@Composable
private fun CardStage(
    program: QueueProgram,
    hasNext: Boolean,
    leaving: Boolean,
    onFollow: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onLeft: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(top = 4.dp, bottom = 14.dp)) {
        FlowRow(
            Modifier.padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            program.reasons.forEach {
                ReasonChip(
                    it.text,
                    if (it.follow) Icons.Outlined.AutoAwesome else Icons.Outlined.FavoriteBorder,
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (hasNext) {
                Box(
                    Modifier.matchParentSize().padding(start = 12.dp, end = 12.dp, top = 14.dp)
                        .background(cardFill(), MaterialTheme.shapes.large)
                        .border(
                            0.5.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            MaterialTheme.shapes.large,
                        ),
                )
            }
            QueueProgramCard(
                program = program,
                leaving = leaving,
                onFollow = onFollow,
                onSkip = onSkip,
                onDismiss = onDismiss,
                onOpen = onOpen,
                onLeft = onLeft,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun ReasonChip(text: String, icon: ImageVector) {
    Row(
        Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

// 닫기 · "3 / 7" · ⋯. 보이는 글은 "3 / 7", 읽히는 글은 "7개 중 3번째"이고 카드를 넘기면 바뀐 순서를 알린다
@Composable
private fun TopRow(
    closeFocus: FocusRequester,
    position: Int,
    total: Int,
    moreEnabled: Boolean,
    onClose: () -> Unit,
    onDismiss: () -> Unit,
    onLessField: () -> Unit,
    onHide: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val spoken = stringResource(R.string.queue_position_spoken, total, position)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        CloseButton(onClose, Modifier.focusRequester(closeFocus))
        Surface(
            shape = RoundedCornerShape(percent = 50),
            // 테두리 배지: 다크에서는 면을 올리지 않고 선만 둔다
            color = if (isDearbyDark()) Color.Transparent else MaterialTheme.colorScheme.background,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Text(
                "$position / $total",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .clearAndSetSemantics {
                        contentDescription = spoken
                        liveRegion = LiveRegionMode.Polite
                    },
            )
        }
        Box {
            IconButton(onClick = { menu = true }, enabled = moreEnabled) {
                Icon(
                    Icons.Outlined.MoreHoriz,
                    contentDescription = stringResource(R.string.queue_more),
                )
            }
            DearbyDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.queue_menu_dismiss)) },
                    onClick = {
                        menu = false
                        onDismiss()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.queue_menu_less_field)) },
                    onClick = {
                        menu = false
                        onLessField()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.queue_menu_hide)) },
                    onClick = {
                        menu = false
                        onHide()
                    },
                )
            }
        }
    }
}

@Composable
private fun CloseButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClose, modifier = modifier) {
        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.queue_close))
    }
}

// 행동 줄: 카드 단계는 관심 없음 · 건너뛰기 · 팔로우, 끝 화면은 더 받기 · 홈으로
@Composable
private fun ActionRow(
    ended: Boolean,
    onDismiss: () -> Unit,
    onSkip: () -> Unit,
    onFollow: () -> Unit,
    onRefill: () -> Unit,
    onHome: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter).padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (ended) {
            QuietAction(R.string.queue_refill, null, onRefill, Modifier.weight(1f))
            FilledAction(R.string.queue_home, null, onHome, Modifier.weight(1f))
        } else {
            QuietAction(
                R.string.queue_dismiss,
                Icons.Outlined.Close,
                onDismiss,
                Modifier.weight(1f),
            )
            QuietAction(
                R.string.queue_skip,
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                onSkip,
                Modifier.weight(1f),
            )
            FilledAction(
                R.string.queue_follow,
                Icons.Outlined.AddCircleOutline,
                onFollow,
                Modifier.weight(1f),
            )
        }
    }
}

// 세 칸이 한 줄에 놓여 좁다: 높이 52 · 모서리 14(큰 버튼)에 글자는 컨트롤 라벨 13/600, 좌우 안쪽 여백은 8로 줄인다
private val ActionPadding = PaddingValues(horizontal = 8.dp)

@Composable
private fun QuietAction(label: Int, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier) {
    DearbyOutlineButton(
        onClick = onClick,
        modifier = modifier,
        size = DearbyButtonSize.Large,
        contentPadding = ActionPadding,
    ) { ActionLabel(label, icon) }
}

@Composable
private fun FilledAction(label: Int, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier) {
    DearbyButton(
        onClick = onClick,
        modifier = modifier,
        size = DearbyButtonSize.Large,
        contentPadding = ActionPadding,
    ) { ActionLabel(label, icon) }
}

@Composable
private fun ActionLabel(label: Int, icon: ImageVector?) {
    icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(18.dp)) }
    Text(
        stringResource(label),
        modifier = Modifier.padding(start = if (icon != null) 4.dp else 0.dp),
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
    )
}
