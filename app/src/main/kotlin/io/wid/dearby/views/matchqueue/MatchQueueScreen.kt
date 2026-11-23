package io.wid.dearby.views.matchqueue

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.matchqueue.MatchQueueState
import io.wid.dearby.entities.matchqueue.MatchQueueStore
import io.wid.dearby.entities.matchqueue.QueueField
import io.wid.dearby.entities.matchqueue.QueueItem
import io.wid.dearby.entities.matchqueue.QueueLoad
import io.wid.dearby.entities.matchqueue.QueueSignal
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyButtonSize
import io.wid.dearby.shared.ui.DearbyDropdownMenu
import io.wid.dearby.shared.ui.DearbyGlass
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbySoftButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.isDearbyDark
import io.wid.dearby.shared.ui.rememberReduceMotion
import io.wid.dearby.widgets.matchqueue.QueueEnd
import io.wid.dearby.widgets.matchqueue.QueueIntro
import io.wid.dearby.widgets.matchqueue.QueueProgramCard
import kotlinx.coroutines.launch

private const val CARD_RATIO = 9f / 16f
private val ReasonRow = 36.dp

// 날짜가 든 이유(`11월 7일 마감` · `12월 1일 모집 시작`)는 깃발, 나머지는 반짝임 아이콘이다
private val DeadlineReason = Regex("""\d{1,2}월 \d{1,2}일 (마감|모집 시작)""")

/**
 * 맞춤 대기열 전체 화면(시안 ㉒-0 → ㉒ → ㉒-b, 서버 대기열. 카드 하나가 시리즈 하나다). 홈 · 발견의 카드를 누르면 열리고 탭 막대가 숨는다.
 * 진입 화면은 오늘 아직 아무 반응이 없고 이번에 처음 들어올 때만이고, 아니면 반응하지 않은 첫 카드부터 연다(없으면 끝 화면).
 * 카드는 세로 9:16이고 위아래로 한 장씩 넘긴다(자동으로 넘어가지 않는다). 위에 닫기 · "3 / 7" · ⋯, 아래에 행동 줄(관심 없음 · 건너뛰기 · 관심 있어요),
 * 마지막 카드 아래 한 장이 끝 화면(더 받기 · 홈으로)이다. 관심 없음(그 시리즈 전체) · 자격은 카드가 위로 날아간 뒤(동작 줄이기면 바로) 묶음에서 빠진다.
 * 카드를 한 번 누르거나 ⓘ를 누르면 그 시리즈 화면이 열린다
 */
@Composable
fun MatchQueueScreen(
    store: MatchQueueStore,
    onOpenActivity: (String) -> Unit,
    onOpenProgram: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by store.state.collectAsState()
    LaunchedEffect(Unit) { store.load() }
    when {
        state.load == QueueLoad.Loaded && state.intro -> Box(modifier.fillMaxSize()) {
            QueueIntro(
                items = state.items,
                personalized = state.personalized,
                total = state.total,
                onStart = store::start,
            )
            CloseButton(onClose, Modifier.align(Alignment.TopEnd).padding(16.dp))
        }

        // 묶음을 새로 받으면 반응하지 않은 첫 카드에서 다시 연다
        state.load == QueueLoad.Loaded -> key(state.generation) {
            QueueBody(state, store, onOpenActivity, onOpenProgram, onClose, modifier)
        }

        else -> Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            CloseButton(onClose, Modifier.align(Alignment.TopEnd).padding(16.dp))
            if (state.load == QueueLoad.Failed) {
                Column(
                    Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        stringResource(R.string.queue_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    DearbyButton(onClick = { store.load(force = true) }) {
                        Text(stringResource(R.string.queue_retry))
                    }
                }
            } else {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
private fun QueueBody(
    state: MatchQueueState,
    store: MatchQueueStore,
    onOpenActivity: (String) -> Unit,
    onOpenProgram: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val reduce = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    val items by rememberUpdatedState(state.items)
    val pager = rememberPagerState(initialPage = state.start) { items.size + 1 }
    val current = items.getOrNull(pager.currentPage)
    val ended = current == null
    // 위로 날아가는 중인 카드와 그 반응. 처리 중에는 입력을 막는다(연타로 반응이 겹치지 않게)
    var leavingId by remember { mutableStateOf<String?>(null) }
    var leavingSignal by remember { mutableStateOf<QueueSignal?>(null) }
    var leavingTag by remember { mutableStateOf<String?>(null) }
    // 다른 반응으로 떠나는 카드는 넘김 신호(끝까지 봄 · 일찍 넘김)를 더 남기지 않는다
    val quiet = remember { mutableSetOf<String>() }
    // 단계가 바뀌면 TalkBack 초점을 첫 요소(닫기)로 옮긴다
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { closeFocus.requestFocus() }

    // 넘김 신호: 앞 카드 뒤로 넘겼을 때만(되돌아가기 · 빠진 카드는 남기지 않는다). 본 지 3초 안이면 일찍 넘김
    LaunchedEffect(pager) {
        var lastId = items.getOrNull(pager.settledPage)?.id
        var shownAt = SystemClock.elapsedRealtime()
        snapshotFlow { items.getOrNull(pager.settledPage)?.id }.collect { id ->
            if (id == lastId) return@collect
            val before = lastId
            val index = before?.let { b -> items.indexOfFirst { it.id == b } } ?: -1
            if (index >= 0 && pager.settledPage > index) {
                val item = items[index]
                if (!item.bookmarked && quiet.add(item.id)) {
                    val early = SystemClock.elapsedRealtime() - shownAt <
                        QueueSignal.SKIP_EARLY_WITHIN.toMillis()
                    store.react(
                        item.id,
                        if (early) QueueSignal.SKIP_EARLY else QueueSignal.COMPLETE,
                    )
                }
            }
            lastId = id
            shownAt = SystemClock.elapsedRealtime()
        }
    }

    fun go(delta: Int) {
        scope.launch {
            val target = (pager.currentPage + delta).coerceIn(0, items.size)
            if (reduce) pager.scrollToPage(target) else pager.animateScrollToPage(target)
        }
    }

    fun finishLeave() {
        val id = leavingId ?: return
        val signal = leavingSignal
        val tag = leavingTag
        leavingId = null
        leavingSignal = null
        leavingTag = null
        if (signal != null) store.react(id, signal, tag)
    }

    // 빼는 반응: 카드가 위로 날아간 뒤(동작 줄이기면 바로) 묶음에서 빠지고 그 자리에 다음 카드가 온다
    fun leave(signal: QueueSignal, tagId: String? = null) {
        val item = current ?: return
        if (leavingId != null) return
        quiet.add(item.id)
        leavingId = item.id
        leavingSignal = signal
        leavingTag = tagId
        if (reduce) finishLeave()
    }

    fun like(toggle: Boolean) {
        val item = current ?: return
        if (leavingId != null) return
        if (item.bookmarked) {
            if (toggle) store.unbookmark(item.id)
        } else {
            // 찜은 카드를 넘기지 않는다(2026-11-24): 그 카드에 머물고 단추만 바뀐다
            quiet.add(item.id)
            store.react(item.id, QueueSignal.BOOKMARK)
        }
    }

    // 자격 안 됨: 시리즈에 다른 기수가 있으면 카드를 남기고 다음 카드로 넘어간다(묶음을 다시 받아 대표가 바뀐다). 하나뿐이면 카드가 빠진다
    fun ineligible() {
        val item = current ?: return
        if (leavingId != null) return
        if (item.activityCount >= 2) {
            quiet.add(item.id)
            store.react(item.id, QueueSignal.INELIGIBLE)
            go(1)
        } else {
            leave(QueueSignal.INELIGIBLE)
        }
    }

    fun lessField(field: QueueField) {
        // 그 카드는 목록에서 빠지고 그 자리에 다음 카드가 온다(위로 되돌아가도 나오지 않는다)
        leave(QueueSignal.LESS_FIELD, field.id)
    }

    // 카드 · ⓘ는 시리즈 화면(program.id)을 연다. 반응 신호는 대표 활동 id로 남긴다
    fun openProgram() {
        val item = current ?: return
        store.react(item.id, QueueSignal.OPEN_DETAIL)
        onOpenProgram(item.program.id)
    }

    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            TopRow(
                closeFocus = closeFocus,
                position = if (ended) state.total else pager.currentPage + 1,
                total = state.total,
                fields = current?.fields.orEmpty(),
                moreEnabled = !ended,
                onClose = onClose,
                onDismiss = { leave(QueueSignal.DISMISS) },
                ineligibleKeepsCard = (current?.activityCount ?: 1) >= 2,
                onIneligible = ::ineligible,
                onLessField = ::lessField,
            )
            VerticalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                key = { items.getOrNull(it)?.id ?: "end" },
                userScrollEnabled = leavingId == null,
            ) { index ->
                val item = items.getOrNull(index)
                if (item == null) {
                    val none = state.exhausted || state.total == 0
                    QueueEnd(
                        title = if (none) {
                            R.string.queue_end_title_none
                        } else {
                            R.string.queue_end_title
                        },
                        sub = R.string.queue_end_sub,
                        bookmarked = items.filter { it.bookmarked },
                        onOpenActivity = onOpenActivity,
                    )
                } else {
                    CardPage(
                        item = item,
                        leaving = leavingId == item.id,
                        onLike = { like(toggle = false) },
                        onSkip = { go(1) },
                        onDismiss = { leave(QueueSignal.DISMISS) },
                        onOpen = ::openProgram,
                        onLeft = ::finishLeave,
                    )
                }
            }
            ActionRow(
                ended = ended,
                item = current,
                bookmarked = current?.bookmarked == true,
                toggling = state.toggling,
                onToggleAlert = { current?.let { store.toggleAlert(it.id) } },
                onToggleFollow = { current?.let { store.toggleFollow(it.id) } },
                refilling = state.refilling,
                refillFailed = state.refillFailed,
                onDismiss = { leave(QueueSignal.DISMISS) },
                onSkip = { go(1) },
                onLike = { like(toggle = true) },
                onRefill = store::refill,
                onHome = onClose,
            )
        }
    }
}

// 이유 칩 줄 → 세로 9:16 카드. 폭은 자리의 폭과 (자리 높이 − 칩 줄) × 9/16 가운데 작은 쪽이고 자리 가운데에 둔다
@Composable
private fun CardPage(
    item: QueueItem,
    leaving: Boolean,
    onLike: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onLeft: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(bottom = 14.dp)) {
        // 큰 글자에서는 이유 칩이 두 줄이 되니 칩 줄도 글자 배율만큼 높인다(카드는 그만큼 줄어든다)
        val reasonRow = ReasonRow * LocalDensity.current.fontScale.coerceIn(1f, 2f)
        val cardWidth = minOf(maxWidth, (maxHeight - reasonRow) * CARD_RATIO)
        Column(Modifier.width(cardWidth).align(Alignment.Center)) {
            Box(
                Modifier.fillMaxWidth().height(reasonRow),
                contentAlignment = Alignment.CenterStart,
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    maxLines = 1,
                ) {
                    item.reasons.forEach {
                        ReasonChip(
                            it,
                            if (DeadlineReason.matches(it)) {
                                Icons.Outlined.Flag
                            } else {
                                Icons.Outlined.AutoAwesome
                            },
                            // 근거형 이유는 22자쯤까지 길어진다: 한 줄을 넘으면 그 칩의 글을 말줄임으로 줄인다
                            Modifier.widthIn(max = cardWidth),
                        )
                    }
                }
            }
            QueueProgramCard(
                item = item,
                leaving = leaving,
                onLike = onLike,
                onSkip = onSkip,
                onDismiss = onDismiss,
                onOpen = onOpen,
                onLeft = onLeft,
                modifier = Modifier.fillMaxWidth().aspectRatio(CARD_RATIO),
            )
        }
    }
}

@Composable
private fun ReasonChip(text: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(
        modifier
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
            // 큰 글자에서는 두 줄로 접는다
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// 닫기 · "3 / 7" · ⋯. 보이는 글은 "3 / 7", 읽히는 글은 "7개 중 3번째"이고 카드를 넘기면 바뀐 순서를 알린다
@Composable
private fun TopRow(
    closeFocus: FocusRequester,
    position: Int,
    total: Int,
    fields: List<QueueField>,
    moreEnabled: Boolean,
    ineligibleKeepsCard: Boolean,
    onClose: () -> Unit,
    onDismiss: () -> Unit,
    onIneligible: () -> Unit,
    onLessField: (QueueField) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val spoken = stringResource(R.string.queue_position_spoken, total, position)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        CloseButton(onClose, Modifier.focusRequester(closeFocus))
        // 유리 캡슐(시안 ㉒): 닫기 · ⋯와 같은 떠 있는 면
        DearbyGlass(RoundedCornerShape(percent = 50)) {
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
            DearbyGlass(CircleShape) {
                IconButton(onClick = { menu = true }, enabled = moreEnabled) {
                    Icon(
                        Icons.Outlined.MoreHoriz,
                        contentDescription = stringResource(R.string.queue_more),
                    )
                }
            }
            DearbyDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = {
                        // 관심 없어요는 그 시리즈를 다시 보여 주지 않는다(시리즈 숨기기와 같은 결과라 숨기기 항목은 따로 두지 않는다)
                        Column {
                            Text(stringResource(R.string.queue_menu_dismiss))
                            Text(
                                stringResource(R.string.queue_menu_dismiss_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = {
                        menu = false
                        onDismiss()
                    },
                )
                DropdownMenuItem(
                    text = {
                        // 시리즈에 다른 기수가 있으면 이 기수만 빠지고 카드는 남는다
                        Column {
                            Text(stringResource(R.string.queue_menu_ineligible))
                            if (ineligibleKeepsCard) {
                                Text(
                                    stringResource(R.string.queue_menu_ineligible_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    onClick = {
                        menu = false
                        onIneligible()
                    },
                )
                fields.forEach { field ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.queue_menu_less_field, field.name)) },
                        onClick = {
                            menu = false
                            onLessField(field)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CloseButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    DearbyGlass(CircleShape, modifier) {
        IconButton(onClick = onClose) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.queue_close))
        }
    }
}

// 행동 줄(2026-11-23, 웹 · iOS · Android 같게): 카드 단계는 [모집 예정이면 관심 없음 · 건너뛰기 · 찜(북마크) · [모집 예정이면 "열리면 알림", 모집 마감 · 끝났으면 "시리즈 팔로우"],
// 끝 화면은 더 받기 · 홈으로. "열리면 알림" · "시리즈 팔로우"는 행동 줄의 맨 끝(주된) 칸이고, 있으면 그 칸이 남는 폭을 쓰며 앞의 셋은 선 단추로 아이콘만 남는다
// (iOS의 "주된 행동만 글" 단계). 모집 중은 단추 없이 셋이 폭을 나눈다. 더 받기는 늘 누를 수 있다(받는 동안만 막는다)
@Composable
private fun ActionRow(
    ended: Boolean,
    item: QueueItem?,
    bookmarked: Boolean,
    toggling: Set<String>,
    onToggleAlert: () -> Unit,
    onToggleFollow: () -> Unit,
    refilling: Boolean,
    refillFailed: Boolean,
    onDismiss: () -> Unit,
    onSkip: () -> Unit,
    onLike: () -> Unit,
    onRefill: () -> Unit,
    onHome: () -> Unit,
) {
    val toggle = if (ended) {
        null
    } else {
        item?.let {
            statusToggle(it, toggling, onToggleAlert, onToggleFollow)
        }
    }
    ActionButtons(
        ended,
        toggle,
        bookmarked,
        refilling,
        refillFailed,
        onDismiss,
        onSkip,
        onLike,
        onRefill,
        onHome,
    )
}

@Composable
private fun ActionButtons(
    ended: Boolean,
    toggle: StatusToggleSpec?,
    bookmarked: Boolean,
    refilling: Boolean,
    refillFailed: Boolean,
    onDismiss: () -> Unit,
    onSkip: () -> Unit,
    onLike: () -> Unit,
    onRefill: () -> Unit,
    onHome: () -> Unit,
) {
    val bookmarkedState = stringResource(R.string.queue_bookmarked_state)
    // 큰 글자(1.5배부터)에서는 세 칸이 한 줄에 못 들어가니 찜을 위 한 줄에 크게, 관심 없어요 · 건너뛰기를 아래 한 줄에 둔다
    val stacked = !ended && LocalDensity.current.fontScale >= 1.5f
    if (stacked) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val bookmarkIcon =
                if (bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder
            val bookmarkModifier = Modifier.fillMaxWidth().semantics {
                if (bookmarked) stateDescription = bookmarkedState
            }
            if (toggle == null) {
                FilledAction(R.string.queue_bookmark, bookmarkIcon, onLike, bookmarkModifier)
            } else {
                QuietAction(R.string.queue_bookmark, bookmarkIcon, onLike, bookmarkModifier)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
            }
            toggle?.let { StatusToggle(it, Modifier.fillMaxWidth()) }
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter).padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (ended) {
            DearbySoftButton(
                onClick = onRefill,
                modifier = Modifier.weight(1f),
                enabled = !refilling,
                size = DearbyButtonSize.Large,
                contentPadding = ActionPadding,
            ) {
                ActionLabel(
                    if (refillFailed) R.string.queue_refill_again else R.string.queue_refill,
                    null,
                )
            }
            FilledAction(R.string.queue_home, null, onHome, Modifier.weight(1f))
        } else if (toggle != null) {
            // 앞의 셋은 선 단추로 아이콘만 남고(이름은 화면 읽기 이름), 주된 칸이 남는 폭을 쓴다
            IconAction(R.string.queue_dismiss, Icons.Outlined.Close, onDismiss, filled = false)
            IconAction(
                R.string.queue_skip,
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                onSkip,
                filled = false,
            )
            IconAction(
                R.string.queue_bookmark,
                if (bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                onLike,
                filled = false,
                state = if (bookmarked) bookmarkedState else null,
            )
            StatusToggle(toggle, Modifier.weight(1f))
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
                R.string.queue_bookmark,
                if (bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                onLike,
                Modifier.weight(1f).semantics {
                    if (bookmarked) stateDescription = bookmarkedState
                },
            )
        }
    }
}

// 행동 줄 첫 칸(iOS와 같은 라벨 · 모양): 모집 예정이면 "열리면 알림"(`recruitmentAlert`), 모집 마감 · 끝났으면 "시리즈 팔로우"(`programFollowed`).
// 꺼짐은 청록 채움, 켜짐은 민트 면이고 아이콘 · 글이 함께 바뀐다(색만으로 알리지 않는다). 화면 읽기 이름은 늘 같고 켜짐 · 꺼짐을 따로 읽는다.
// 서버에 보내는 동안은 막는다
private data class StatusToggleSpec(
    val on: Boolean,
    val busy: Boolean,
    val label: Int,
    val name: Int,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

private fun statusToggle(
    item: QueueItem,
    toggling: Set<String>,
    onToggleAlert: () -> Unit,
    onToggleFollow: () -> Unit,
): StatusToggleSpec? {
    val upcoming = item.activity.recruitmentStatus == RecruitmentStatus.Upcoming
    val closed = item.activity.recruitmentStatus == RecruitmentStatus.Closed
    return when {
        upcoming -> item.recruitmentAlert.let { on ->
            StatusToggleSpec(
                on,
                item.id in toggling,
                if (on) R.string.alert_on else R.string.alert_off,
                R.string.alert_off,
                if (on) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationsNone,
                onToggleAlert,
            )
        }

        closed -> item.programFollowed.let { on ->
            StatusToggleSpec(
                on,
                item.program.id in toggling,
                if (on) R.string.queue_program_follow_on else R.string.queue_program_follow_off,
                R.string.queue_program_follow_off,
                if (on) Icons.Outlined.Check else Icons.Outlined.Add,
                onToggleFollow,
            )
        }

        else -> null
    }
}

@Composable
private fun StatusToggle(spec: StatusToggleSpec, modifier: Modifier) {
    val name = stringResource(spec.name)
    val state = stringResource(if (spec.on) R.string.queue_toggle_on else R.string.queue_toggle_off)
    val semantic = modifier.clearAndSetSemantics {
        contentDescription = name
        stateDescription = state
        role = Role.Button
        if (!spec.busy) {
            onClick {
                spec.onClick()
                true
            }
        }
    }
    if (spec.on) {
        DearbySoftButton(
            onClick = spec.onClick,
            modifier = semantic,
            enabled = !spec.busy,
            size = DearbyButtonSize.Large,
            contentPadding = ActionPadding,
        ) { ActionLabel(spec.label, spec.icon) }
    } else {
        FilledAction(spec.label, spec.icon, spec.onClick, semantic, enabled = !spec.busy)
    }
}

// 아이콘만 있는 단추(너비 52): 글은 화면 읽기 이름으로만 남는다
@Composable
private fun IconAction(
    label: Int,
    icon: ImageVector,
    onClick: () -> Unit,
    filled: Boolean,
    state: String? = null,
) {
    val name = stringResource(label)
    val modifier = Modifier.width(52.dp).semantics {
        contentDescription = name
        state?.let { stateDescription = it }
    }
    val content: @Composable RowScope.() -> Unit = {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
    }
    if (filled) {
        DearbyButton(
            onClick,
            modifier,
            size = DearbyButtonSize.Large,
            contentPadding = PaddingValues(0.dp),
            content = content,
        )
    } else {
        DearbyOutlineButton(
            onClick,
            modifier,
            size = DearbyButtonSize.Large,
            contentPadding = PaddingValues(0.dp),
            content = content,
        )
    }
}

// 세 칸이 한 줄에 놓여 좁다: 높이 52 · 모서리 14(큰 버튼)에 글자는 컨트롤 라벨 13/600, 좌우 안쪽 여백은 8로 줄인다
private val ActionPadding = PaddingValues(horizontal = 8.dp)

@Composable
private fun QuietAction(
    label: Int,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean = true,
) {
    DearbyOutlineButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        size = DearbyButtonSize.Large,
        contentPadding = ActionPadding,
    ) { ActionLabel(label, icon) }
}

@Composable
private fun FilledAction(
    label: Int,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean = true,
) {
    DearbyButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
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
        style = MaterialTheme.typography.titleMedium,
        // 큰 글자에서는 두 줄로 접는다(말없이 잘리지 않는다)
        textAlign = TextAlign.Center,
        maxLines = 2,
    )
}
