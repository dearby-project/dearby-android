package io.wid.dearby.views.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityFeedState
import io.wid.dearby.entities.activity.ActivityFeedStore
import io.wid.dearby.entities.activity.DiscoverApi
import io.wid.dearby.entities.activity.ui.message
import io.wid.dearby.entities.matchqueue.MatchQueueStore
import io.wid.dearby.entities.myactivity.MyActivitiesState
import io.wid.dearby.entities.myactivity.MyActivitiesStore
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityLabels
import io.wid.dearby.entities.myactivity.MyActivityStatus
import io.wid.dearby.entities.myactivity.StageQuestion
import io.wid.dearby.entities.myactivity.groupedByNextDay
import io.wid.dearby.entities.timetable.TodayCard
import io.wid.dearby.features.liveevent.LiveEventNotifier
import io.wid.dearby.features.liveevent.LiveEventState
import io.wid.dearby.features.todaychanges.TodayChanges
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyBackdropHost
import io.wid.dearby.shared.ui.DearbyFloatingTopBar
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTopBarHeight
import io.wid.dearby.shared.ui.LocalTabBarInset
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.shared.ui.rememberReduceMotion
import io.wid.dearby.views.settings.appNotificationSettings
import io.wid.dearby.widgets.activitylist.ActivityDayTitleHeader
import io.wid.dearby.widgets.activitylist.ActivityRowPlaceholder
import io.wid.dearby.widgets.activitylist.FeedEmptyLine
import io.wid.dearby.widgets.activitylist.FeedFailure
import io.wid.dearby.widgets.activitylist.FeedSectionTitle
import io.wid.dearby.widgets.activitylist.MyActivityRow
import io.wid.dearby.widgets.activitylist.activityFeedItems
import io.wid.dearby.widgets.matchqueue.MatchQueueCard
import io.wid.dearby.widgets.notificationbell.NotificationBell
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

private const val PLACEHOLDER_ROWS = 3

/**
 * 홈 탭(시안 ① ②): 앱 막대 `홈` 아래 "내 활동" → "지원할 수 있는 활동"(마감이 가까운 순) → "모집 예정인 활동"(시작이 가까운 순).
 * 세 묶음은 비어도 항상 제목과 함께 보인다. 공개 두 목록은 로그인 없이 병렬로 받고, 날짜 소제목(마감일 · 시작일, 서울 날짜)으로
 * 묶는다. 내 활동은 로그인했을 때만 받고 줄마다의 다음 날짜(`D-n · 무엇`과 같은 날)로 묶어 날짜 소제목을 둔다. 공개 목록은 끝에서 다음 쪽을 이어 받고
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
    mine: MyActivitiesStore,
    queue: MatchQueueStore,
    signedIn: Boolean,
    onSignIn: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenMyActivities: () -> Unit,
    onOpenAllActivities: () -> Unit,
    onOpenActivity: (String) -> Unit,
    modifier: Modifier = Modifier,
    unreadCount: Int = 0,
    onOpenNotifications: (() -> Unit)? = null,
    todayCards: List<TodayCard> = emptyList(),
    todayChanges: TodayChanges = TodayChanges(),
    onOpenMyTimetable: () -> Unit = {},
    onOpenTimetable: (activityId: String, choose: Boolean) -> Unit = { _, _ -> },
    liveEvent: LiveEventNotifier? = null,
    onOpenNotificationSettings: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val openState by open.state.collectAsState()
    val mineState by mine.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val reduceMotion = rememberReduceMotion()
    // 카드가 생기고 줄이 빠지는 전환은 기본 `animateItem`이고, 동작 줄이기면 바로 바뀐다
    val itemMotion: LazyItemScope.() -> Modifier = {
        if (reduceMotion) Modifier else Modifier.animateItem()
    }
    var explainingOff by remember { mutableStateOf(false) }
    val liveState by (liveEvent?.state ?: remember { MutableStateFlow(LiveEventState()) })
        .collectAsState()
    // 시스템 설정에서 알림을 켜고 돌아오면 단추 상태를 다시 읽는다
    LifecycleResumeEffect(liveEvent) {
        liveEvent?.render()
        onPauseOrDispose {}
    }
    val snackbar = remember { SnackbarHostState() }
    var refreshing by remember { mutableStateOf(false) }
    val now = rememberNow()
    val today by remember { derivedStateOf { seoulToday(now.value) } }
    val listState = rememberLazyListState()
    val minePhaseLoaded = mineState.phase == ActivityFeedState.Phase.Loaded
    // 계약 "맞춤 대기열의 자리": 오늘 · 지원 중 · 참가 중이 모두 비어 있을 때만 홈에도 보여 준다
    val showQueue = !signedIn ||
        (minePhaseLoaded && mineState.items.isEmpty() && todayCards.isEmpty())
    // 대기열 카드는 내 활동을 받은 뒤에 맨 위에 끼어든다. 목록은 보이던 첫 줄을 붙들어 끼어든 줄이 위로
    // 가려지므로, 아직 맨 위 근처면 맨 위로 되돌린다(아래로 내려가 읽는 중이면 건드리지 않는다)
    LaunchedEffect(showQueue) {
        if (listState.firstVisibleItemIndex <= 2 && !listState.isScrollInProgress) {
            listState.scrollToItem(0)
        }
    }
    val refreshFailed = stringResource(R.string.home_refresh_failed)
    val seeAllOpen = stringResource(R.string.home_open_see_all)
    val stageFailed = stringResource(R.string.stage_record_failed_network)

    // 화면이 나타날 때: 처음이거나 실패했거나 오래됐을 때만 받는다(상세에서 돌아올 때마다 목록 순서가 바뀌지 않게)
    LaunchedEffect(Unit) {
        open.loadIfNeeded()
    }
    // 홈에 들어올 때마다(상세에서 돌아올 때 포함) 내 활동을 다시 받는다. 받아 둔 목록(빈 목록 포함)은 받는 동안 그대로 둔다
    LaunchedEffect(signedIn) { if (signedIn) mine.refresh() }

    // 보이는 목록을 병렬로 다시 받는다. 보이던 목록이 있었는데 실패한 쪽이 있으면 알린다
    // (없던 쪽은 그 자리의 다시 시도 줄이 말한다)
    val refreshAll: () -> Unit = {
        scope.launch {
            refreshing = true
            var failedWithList = false
            try {
                val hadOpen = openState.items.isNotEmpty()
                val hadMine = mineState.items.isNotEmpty()
                val (openOk, mineOk) = coroutineScope {
                    awaitAll(
                        async { open.refresh() },
                        async { if (signedIn) mine.refresh() else true },
                    )
                }
                failedWithList = (!openOk && hadOpen) || (!mineOk && hadMine)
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

    if (explainingOff) {
        LiveOffDialog(
            liveState,
            onOpenSettings = {
                explainingOff = false
                // 시스템 알림이 꺼져 있으면 시스템 설정, "행사 진행 중 표시"가 꺼져 있으면 앱의 알림 설정
                if (liveState.permitted) {
                    onOpenNotificationSettings()
                } else {
                    context.startActivity(appNotificationSettings(context))
                }
            },
            onDismiss = { explainingOff = false },
        )
    }
    // 떠 있는 앱 막대(시안 `.nav`): 목록이 막대 아래로 지나가고 위 가장자리에서 바래며, 단추 알약만 유리로 뜬다
    DearbyBackdropHost(
        modifier = modifier.fillMaxSize(),
        overlay = {
            DearbyFloatingTopBar(
                title = stringResource(R.string.tab_home),
                actions = if (onOpenNotifications != null) {
                    {
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.settings_open),
                            )
                        }
                        NotificationBell(unreadCount, onOpenNotifications)
                    }
                } else {
                    null
                },
            )
            DearbySnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = LocalTabBarInset.current),
            )
        },
    ) {
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = refreshAll,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = rememberPullToRefreshState(),
                    isRefreshing = refreshing,
                    modifier = Modifier.align(
                        Alignment.TopCenter,
                    ).padding(top = DearbyTopBarHeight),
                )
            },
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(
                    top = DearbyTopBarHeight,
                    bottom = 24.dp + LocalTabBarInset.current,
                ),
            ) {
                // 맨 위(계약 "홈의 오늘과 내 활동" · "앱의 Live 카드"): 빠른 단추 `오늘 시간표`, 그 아래 Live가 켜진 활동의 카드(잠금 화면 모양).
                // 켜진 것이 없으면 카드 자리는 없다. `QR 교환`은 QR 탭이 탭 막대에 생겨 뺐다
                if (todayCards.isNotEmpty()) {
                    item(key = "today") {
                        TodayShortcut(todayCards, onOpenMyTimetable)
                    }
                }
                liveState.view?.let { view ->
                    val id = view.card.block.activityId
                    item(key = "live-card") {
                        LiveCard(
                            view,
                            onOpen = { onOpenTimetable(id, false) },
                            onChoose = { onOpenTimetable(id, true) },
                            onStop = { liveEvent?.pin(id, false) },
                            onElapsed = { liveEvent?.render() },
                            modifier = itemMotion(),
                        )
                    }
                }
                // 오늘의 변경(계약 "Live 카드" 절): Live 카드 아래, 내 활동 줄 위. 오늘 걸친 쉬는 날 줄과 오늘 취소된 회차 카드. 둘 다 없으면 자리가 없다
                if (signedIn && !todayChanges.isEmpty) {
                    item(key = "today-changes") {
                        TodayChangesSection(
                            todayChanges,
                            seoulToday(now.value),
                            onOpenActivity,
                            itemMotion(),
                        )
                    }
                }
                // 맞춤 대기열의 제자리는 발견 맨 위다. 홈에는 내 활동이 하나도 없을 때만 함께 보여 준다
                // (로그아웃 상태 포함. 받는 중에는 깜빡이지 않게 그리지 않는다)
                if (showQueue) {
                    item(key = "queue") {
                        MatchQueueCard(
                            store = queue,
                            signedIn = signedIn,
                            onOpen = onOpenQueue,
                            onSignIn = onSignIn,
                        )
                    }
                }
                mineSection(
                    signedIn = signedIn,
                    state = mineState,
                    now = now,
                    onOpenAll = onOpenMyActivities,
                    onOpenActivity = onOpenActivity,
                    onRetry = { scope.launch { mine.refresh() } },
                    // Live 카드에 나온 활동도 줄에 남는다. 오늘 일정이 남은(또는 Live가 켜진) 활동의 줄에는 로고 아래 LIVE 알약 토글이 붙는다
                    liveIds = todayCards.filter { !it.block.cancelled && it.state != "ENDED" }
                        .map { it.block.activityId }.toSet() + setOfNotNull(liveState.showing),
                    liveSlot = { id ->
                        LivePillToggle(id, liveState, { activity, on ->
                            liveEvent?.pin(activity, on)
                        }) {
                            explainingOff = true
                        }
                    },
                    itemMotion = itemMotion,
                    onAnswer = { question, passed ->
                        scope.launch {
                            val ok = mine.recordStage(
                                question.scheduleId,
                                if (passed) question.passedOptionId else question.failedOptionId,
                            )
                            if (!ok) {
                                snackbar.currentSnackbarData?.dismiss()
                                snackbar.showSnackbar(stageFailed)
                            }
                        }
                    },
                )
                // 지원할 수 있는 활동: 처음 다섯 줄과 "모두 보기"(전체 목록 화면). 지금 모집 중인 목록은 홈에만 있다
                item(key = "o-title") {
                    FeedSectionTitle(
                        stringResource(R.string.home_open_title),
                        stringResource(R.string.home_open_sub),
                    )
                }
                activityFeedItems(
                    keyPrefix = "o",
                    state = openState,
                    status = open.status,
                    today = { today },
                    onOpenActivity = onOpenActivity,
                    onRetry = { scope.launch { open.refresh() } },
                    onLoadMore = open::loadMore,
                    onRetryMore = open::retryLoadMore,
                    limit = DiscoverApi.PREVIEW_SIZE,
                    seeAllLabel = seeAllOpen,
                    onSeeAll = onOpenAllActivities,
                    empty = {
                        FeedEmptyLine(
                            Icons.Outlined.Inbox,
                            stringResource(R.string.home_open_empty),
                        )
                    },
                )
            }
        }
    }
}

// 내 활동 묶음(시안 ①): `내 활동 ›` 아래에 간결 행을 줄마다의 다음 날짜로 묶어(날짜 소제목, 같은 날 안은 서버 순서) 둔다. 맨 위 Live 카드에 나온 활동도 줄에 그대로 남고,
// 오늘 일정이 있는 활동([liveIds])의 줄에는 로고 아래 LIVE 알약 토글([liveSlot])을 붙인다. 로그아웃 상태도 빈 표시만 둔다
// (로그인 안내는 맞춤 대기열 카드가 맡는다)
private fun LazyListScope.mineSection(
    signedIn: Boolean,
    state: MyActivitiesState,
    now: State<Instant>,
    liveIds: Set<String>,
    liveSlot: @Composable (String) -> Unit,
    itemMotion: LazyItemScope.() -> Modifier,
    onOpenAll: () -> Unit,
    onOpenActivity: (String) -> Unit,
    onRetry: () -> Unit,
    onAnswer: (StageQuestion, Boolean) -> Unit,
) {
    // 로그인했을 때만 `내 활동 ›`이 참여 이력으로 간다(로그아웃 상태는 갈 곳이 없다)
    item(key = "m-title") {
        FeedSectionTitle(
            stringResource(R.string.home_mine_title),
            onClick = onOpenAll.takeIf { signedIn },
        )
    }
    if (!signedIn) {
        item(key = "m-empty") {
            FeedEmptyLine(
                Icons.AutoMirrored.Outlined.EventNote,
                stringResource(R.string.home_mine_empty),
            )
        }
        return
    }
    when (state.phase) {
        ActivityFeedState.Phase.Loaded -> {
            val rows = state.items
            if (rows.isEmpty()) {
                item(key = "m-empty") {
                    FeedEmptyLine(
                        Icons.AutoMirrored.Outlined.EventNote,
                        stringResource(R.string.home_mine_empty),
                    )
                }
            } else {
                // 줄마다의 다음 날짜(줄 오른쪽 `D-n · 무엇`과 같은 날)로 묶어 날짜 소제목을 둔다(계약 02 "내 활동 줄의 날짜 묶음")
                val today = seoulToday(now.value)
                rows.groupedByNextDay(now.value, state.tasks).forEach { group ->
                    item(key = "m-day:${group.date}") {
                        ActivityDayTitleHeader(
                            MyActivityLabels.dayTitle(group.date, today),
                            itemMotion(),
                        )
                    }
                    group.items.forEachIndexed { index, item ->
                        item(key = "m:${item.activityId}") {
                            Column(itemMotion()) {
                                if (index > 0) {
                                    HorizontalDivider(
                                        Modifier.padding(start = DearbySpacing.gutter + 76.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                }
                                MyActivityRow(
                                    item,
                                    now,
                                    onClick = { onOpenActivity(item.activityId) },
                                    liveSlot = if (item.activityId in liveIds) {
                                        { liveSlot(item.activityId) }
                                    } else {
                                        null
                                    },
                                    onAnswer = onAnswer,
                                    taskLine = state.tasks[item.activityId]
                                        ?.takeIf { item.isParticipating() }
                                        ?.let(MyActivityLabels::taskValue),
                                )
                            }
                        }
                    }
                }
            }
        }

        ActivityFeedState.Phase.Failed -> item(key = "m-failed") {
            FeedFailure(state.failure?.message().orEmpty(), onRetry)
        }

        ActivityFeedState.Phase.Idle, ActivityFeedState.Phase.Loading ->
            repeat(PLACEHOLDER_ROWS) { index ->
                item(key = "m-placeholder-$index") {
                    ActivityRowPlaceholder(announcesLoading = index == 0)
                }
            }
    }
}

private fun MyActivity.isParticipating() =
    status == MyActivityStatus.Participating || status == MyActivityStatus.Waiting
