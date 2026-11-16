package io.wid.dearby.views.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityFeedState
import io.wid.dearby.entities.activity.ActivityFeedStore
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.activity.ui.message
import io.wid.dearby.entities.matchqueue.MatchQueueStore
import io.wid.dearby.entities.myactivity.MyActivitiesState
import io.wid.dearby.entities.myactivity.MyActivitiesStore
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.mintFill
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.ActivityDayHeader
import io.wid.dearby.widgets.activitylist.ActivityRow
import io.wid.dearby.widgets.activitylist.ActivityRowPlaceholder
import io.wid.dearby.widgets.activitylist.MyActivityRow
import io.wid.dearby.widgets.matchqueue.QueueEntryCard
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

private const val PLACEHOLDER_ROWS = 3

/**
 * 홈 탭(시안 ① ②): 앱 막대 `홈` 아래 "내 활동" → "지원할 수 있는 활동"(마감이 가까운 순) → "모집 예정인 활동"(시작이 가까운 순).
 * 세 묶음은 비어도 항상 제목과 함께 보인다. 공개 두 목록은 로그인 없이 병렬로 받고, 날짜 소제목(마감일 · 시작일, 서울 날짜)으로
 * 묶는다. 내 활동은 로그인했을 때만 받고(서버가 정한 상태 순) 날짜 소제목 없이 행만 둔다. 공개 목록은 끝에서 다음 쪽을 이어 받고
 * 아래로 당겨 보이는 목록을 모두 다시 받는다. 행을 누르면 활동 상세로 간다.
 *
 * 비는 경우: 묶음마다 한 줄 빈 표시를 둔다(홈 전체 빈 상태는 없다).
 * 실패는 그 묶음 자리에 다시 시도 줄을 둔다.
 * 맞춤 대기열 카드는 이 목록 맨 위에 붙는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    open: ActivityFeedStore,
    upcoming: ActivityFeedStore,
    mine: MyActivitiesStore,
    queue: MatchQueueStore,
    signedIn: Boolean,
    /** 빠른 단추 `QR 교환`을 보일지: 로그인했고 프로필이 있을 때 */
    canExchange: Boolean,
    onSignIn: () -> Unit,
    onOpenQrExchange: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenMyActivities: () -> Unit,
    onOpenActivity: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val openState by open.state.collectAsState()
    val upcomingState by upcoming.state.collectAsState()
    val mineState by mine.state.collectAsState()
    val queueState by queue.state.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var refreshing by remember { mutableStateOf(false) }
    val now = rememberNow()
    val today by remember { derivedStateOf { seoulToday(now.value) } }
    val listState = rememberLazyListState()
    val refreshFailed = stringResource(R.string.home_refresh_failed)

    // 화면이 나타날 때: 처음이거나 실패했거나 오래됐을 때만 받는다(상세에서 돌아올 때마다 목록 순서가 바뀌지 않게)
    LaunchedEffect(Unit) {
        coroutineScope {
            launch { open.loadIfNeeded() }
            launch { upcoming.loadIfNeeded() }
        }
    }
    // 홈에 들어올 때마다(상세에서 돌아올 때 포함) 내 활동을 다시 받는다. 받아 둔 목록(빈 목록 포함)은 받는 동안 그대로 둔다
    LaunchedEffect(signedIn) { if (signedIn) mine.refresh() }

    // 모집 예정에서 이미 지원할 수 있는 활동은 뺀다(두 목록을 따로 받는 사이 시작 분이 지나면 양쪽에 들 수 있다)
    val upcomingItems = remember(openState.items, upcomingState.items) {
        val openIds = openState.items.mapTo(HashSet()) { it.id }
        upcomingState.items.filter { it.id !in openIds }
    }

    // 보이는 목록을 병렬로 다시 받는다. 보이던 목록이 있었는데 실패한 쪽이 있으면 알린다
    // (없던 쪽은 그 자리의 다시 시도 줄이 말한다)
    val refreshAll: () -> Unit = {
        scope.launch {
            refreshing = true
            var failedWithList = false
            try {
                val hadOpen = openState.items.isNotEmpty()
                val hadUpcoming = upcomingState.items.isNotEmpty()
                val hadMine = mineState.items.isNotEmpty()
                val (openOk, upcomingOk, mineOk) = coroutineScope {
                    awaitAll(
                        async { open.refresh() },
                        async { upcoming.refresh() },
                        async { if (signedIn) mine.refresh() else true },
                    )
                }
                failedWithList = (!openOk && hadOpen) || (!upcomingOk && hadUpcoming) ||
                    (!mineOk && hadMine)
            } finally {
                refreshing = false
            }
            // 당김 표시는 먼저 내리고 알린다(알림이 닫힐 때까지 표시가 돌지 않게)
            if (failedWithList) {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(refreshFailed)
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    DearbyScreenTitle(
                        stringResource(R.string.tab_home),
                        Modifier.padding(start = DearbySpacing.titleInset),
                    )
                },
            )
        },
        snackbarHost = { DearbySnackbarHost(snackbar) },
        // 안전 영역은 바깥 DearbyApp이 비웠다(안쪽 Scaffold가 다시 더하지 않게)
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            PullToRefreshBox(isRefreshing = refreshing, onRefresh = refreshAll) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    if (canExchange) {
                        item(key = "quick") { QuickButtons(onOpenQrExchange) }
                    }
                    item(key = "queue") {
                        QueueEntryCard(
                            signedIn = signedIn,
                            covers = queueState.covers,
                            seen = queueState.seen,
                            total = queueState.total,
                            onOpen = onOpenQueue,
                            onSignIn = onSignIn,
                        )
                    }
                    mineSection(
                        signedIn = signedIn,
                        state = mineState,
                        now = now,
                        onOpenAll = onOpenMyActivities,
                        onOpenActivity = onOpenActivity,
                        onRetry = { scope.launch { mine.refresh() } },
                    )
                    feedSection(
                        keyPrefix = "o",
                        title = R.string.home_open_title,
                        sub = R.string.home_open_sub,
                        empty = R.string.home_open_empty,
                        icon = Icons.Outlined.Inbox,
                        store = open,
                        state = openState,
                        items = openState.items,
                        today = { today },
                        onOpenActivity = onOpenActivity,
                        onRetry = { scope.launch { open.refresh() } },
                    )
                    feedSection(
                        keyPrefix = "u",
                        title = R.string.home_upcoming_title,
                        sub = R.string.home_upcoming_sub,
                        empty = R.string.home_upcoming_empty,
                        icon = Icons.Outlined.Schedule,
                        store = upcoming,
                        state = upcomingState,
                        items = upcomingItems,
                        today = { today },
                        onOpenActivity = onOpenActivity,
                        onRetry = { scope.launch { upcoming.refresh() } },
                    )
                    // 아래 막대가 숨은 만큼은 안전 영역을 챙긴다. 바깥 NavHost가 소비한 만큼은 빠져(막대가 보이면 0,
                    // 완전히 숨으면 내비게이션 막대 높이 전체) 두 번 더해지지 않는다
                    item(key = "bottom-inset") {
                        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                    }
                }
            }
        }
    }
}

// 내 활동 묶음: 제목만 두고(보조 줄 없음) 행은 서버가 정한 상태 순 그대로 둔다. 로그아웃 상태도 빈 표시만 둔다(로그인 안내는 맞춤 대기열 카드가 맡는다)
private fun LazyListScope.mineSection(
    signedIn: Boolean,
    state: MyActivitiesState,
    now: State<Instant>,
    onOpenAll: () -> Unit,
    onOpenActivity: (String) -> Unit,
    onRetry: () -> Unit,
) {
    // 로그인했을 때만 `내 활동 ›`이 참여 이력으로 간다(로그아웃 상태는 갈 곳이 없다)
    item(key = "m-title") {
        SectionTitle(R.string.home_mine_title, null, onClick = onOpenAll.takeIf { signedIn })
    }
    if (!signedIn) {
        item(key = "m-empty") {
            EmptyLine(
                Icons.AutoMirrored.Outlined.EventNote,
                stringResource(R.string.home_mine_empty),
            )
        }
        return
    }
    when (state.phase) {
        ActivityFeedState.Phase.Loaded ->
            if (state.items.isEmpty()) {
                item(key = "m-empty") {
                    EmptyLine(
                        Icons.AutoMirrored.Outlined.EventNote,
                        stringResource(R.string.home_mine_empty),
                    )
                }
            } else {
                state.items.forEachIndexed { index, item ->
                    item(key = "m:${item.activityId}") {
                        if (index > 0) {
                            HorizontalDivider(
                                Modifier.padding(start = DearbySpacing.gutter + 76.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                        MyActivityRow(item, now, onClick = { onOpenActivity(item.activityId) })
                    }
                }
            }

        ActivityFeedState.Phase.Failed -> item(key = "m-failed") {
            Failure(state.failure?.message().orEmpty(), onRetry)
        }

        ActivityFeedState.Phase.Idle, ActivityFeedState.Phase.Loading ->
            repeat(PLACEHOLDER_ROWS) { index ->
                item(key = "m-placeholder-$index") {
                    ActivityRowPlaceholder(announcesLoading = index == 0)
                }
            }
    }
}

// 한 묶음: 큰 제목과 보조 줄 → 날짜 소제목과 행 → 이어 받기 줄. 불러오는 중 · 실패 · 빈 묶음은 상태에 맞게 그린다
private fun LazyListScope.feedSection(
    keyPrefix: String,
    title: Int,
    sub: Int,
    empty: Int,
    icon: ImageVector,
    store: ActivityFeedStore,
    state: ActivityFeedState,
    items: List<ActivitySummary>,
    today: () -> LocalDate,
    onOpenActivity: (String) -> Unit,
    onRetry: () -> Unit,
) {
    item(key = "$keyPrefix-title") { SectionTitle(title, sub) }
    when (state.phase) {
        // 빈 묶음은 제목 아래 한 줄로 알린다
        ActivityFeedState.Phase.Loaded -> if (items.isEmpty()) {
            item(key = "$keyPrefix-empty") { EmptyLine(icon, stringResource(empty)) }
        } else {
            val lastId = items.last().id
            ActivityLabels.groupByDay(items, store.status).forEach { group ->
                group.day?.let { day ->
                    item(key = "$keyPrefix-day-$day") { ActivityDayHeader(day, today()) }
                }
                itemsIndexedKeyed(group.items, keyPrefix) { index, activity ->
                    if (index > 0) {
                        HorizontalDivider(
                            Modifier.padding(start = DearbySpacing.gutter + 76.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                    ActivityRow(activity, onClick = { onOpenActivity(activity.id) })
                    // 목록 끝 행이 나타나면 다음 쪽을 이어 받는다
                    if (activity.id == lastId) {
                        LaunchedEffect(items.size, state.hasMore, state.more) { store.loadMore() }
                    }
                }
            }
            when (state.more) {
                ActivityFeedState.More.Idle -> Unit

                ActivityFeedState.More.Loading -> item(key = "$keyPrefix-more") { MoreLoading() }

                ActivityFeedState.More.Failed -> item(key = "$keyPrefix-more") {
                    Failure(stringResource(R.string.home_more_failed), store::retryLoadMore)
                }
            }
        }

        ActivityFeedState.Phase.Failed -> item(key = "$keyPrefix-failed") {
            Failure(state.failure?.message().orEmpty(), onRetry)
        }

        ActivityFeedState.Phase.Idle, ActivityFeedState.Phase.Loading ->
            repeat(PLACEHOLDER_ROWS) { index ->
                item(key = "$keyPrefix-placeholder-$index") {
                    ActivityRowPlaceholder(announcesLoading = index == 0)
                }
            }
    }
}

// 같은 id의 행이 목록 사이에서 겹치지 않게 접두사를 붙인 키로 그린다
private fun LazyListScope.itemsIndexedKeyed(
    items: List<ActivitySummary>,
    keyPrefix: String,
    content: @Composable (index: Int, activity: ActivitySummary) -> Unit,
) {
    items.forEachIndexed { index, activity ->
        item(key = "$keyPrefix:${activity.id}") { content(index, activity) }
    }
}

// 큰 섹션 제목(시안 `h2`, 22/700)과 보조 줄. [onClick]이 있으면 제목 뒤에 꺾쇠가 붙은 이동 버튼이다(`내 활동 ›`)
@Composable
private fun SectionTitle(title: Int, sub: Int?, onClick: (() -> Unit)? = null) {
    val tap = onClick?.let { Modifier.clickable(role = Role.Button, onClick = it) } ?: Modifier
    Column(
        Modifier.fillMaxWidth().padding(
            start = DearbySpacing.gutter,
            end = DearbySpacing.gutter,
            top = 16.dp,
            bottom = 4.dp,
        ),
    ) {
        Row(tap, verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            if (onClick != null) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (sub != null) {
            Text(
                stringResource(sub),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MoreLoading() {
    val loading = stringResource(R.string.home_more_loading)
    Box(
        Modifier.fillMaxWidth().padding(vertical = 16.dp)
            .semantics { contentDescription = loading },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

// 말 한 줄과 다시 시도(한 묶음 자리 또는 이어 받기 줄)
@Composable
private fun Failure(message: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            message,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DearbyOutlineButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

// 묶음이 비었다: 안내할 동작이 없어 아이콘(위)과 글 한 줄만 가운데에 둔다(묶음 안에 들어가는 작은 크기)
@Composable
private fun EmptyLine(icon: ImageVector, message: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EmptyIcon(icon)
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EmptyIcon(icon: ImageVector) {
    Icon(
        icon,
        contentDescription = null,
        modifier = Modifier.size(36.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// 빠른 단추(계약 "홈의 오늘과 내 활동", 홈의 맨 위): `QR 교환`은 누르면 명함 탭의 내 QR로 간다.
// `오늘 시간표`는 시간표가 생기면 이 줄 앞에 더한다. 민트 면에 청록 글자의 작은 캡슐 버튼이다(웹 Button `mint` · `sm`)
@Composable
private fun QuickButtons(onOpenQrExchange: () -> Unit) {
    Row(Modifier.padding(horizontal = DearbySpacing.gutter, vertical = 4.dp)) {
        Button(
            onClick = onOpenQrExchange,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = mintFill(),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        ) {
            Icon(
                Icons.Outlined.QrCode2,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(
                stringResource(R.string.home_qr_exchange),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
