package io.wid.dearby.views.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityFeedState
import io.wid.dearby.entities.activity.ActivityFeedStore
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.activity.ui.message
import io.wid.dearby.shared.lib.dayText
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.lib.weekdayText
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.ActivityRow
import io.wid.dearby.widgets.activitylist.ActivityRowPlaceholder
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val PLACEHOLDER_ROWS = 3

/**
 * 홈 탭(시안 ① ②): 앱 막대 `홈` 아래 "지원할 수 있는 활동"(마감이 가까운 순)과 "모집 예정인 활동"(시작이 가까운 순).
 * 두 목록은 로그인 없이 병렬로 받고, 날짜 소제목(마감일 · 시작일, 서울 날짜)으로 묶는다. 목록 끝에서 다음 쪽을 이어 받고
 * 아래로 당겨 두 목록을 다시 받는다. 행을 누르면 활동 상세로 간다.
 *
 * 비는 경우: 한쪽 목록이 비면 그 묶음을 그리지 않고(안내할 동작이 없다), 둘 다 비면 빈 상태 하나만 둔다.
 * 한쪽만 실패하면 그 묶음 자리에 다시 시도 줄을, 둘 다 실패하면 전체 오류를 둔다.
 * 맞춤 대기열(맞춤 대기열 이슈)과 내 활동(서버 #104)은 이 목록 위에 붙는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    open: ActivityFeedStore,
    upcoming: ActivityFeedStore,
    onOpenActivity: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val openState by open.state.collectAsState()
    val upcomingState by upcoming.state.collectAsState()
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

    // 모집 예정에서 이미 지원할 수 있는 활동은 뺀다(두 목록을 따로 받는 사이 시작 분이 지나면 양쪽에 들 수 있다)
    val upcomingItems = remember(openState.items, upcomingState.items) {
        val openIds = openState.items.mapTo(HashSet()) { it.id }
        upcomingState.items.filter { it.id !in openIds }
    }
    val bothFailed = openState.phase == ActivityFeedState.Phase.Failed &&
        upcomingState.phase == ActivityFeedState.Phase.Failed
    val hasNoItems = openState.phase == ActivityFeedState.Phase.Loaded &&
        upcomingState.phase == ActivityFeedState.Phase.Loaded &&
        openState.items.isEmpty() && upcomingItems.isEmpty()

    // 두 목록을 병렬로 다시 받는다. 보이던 목록이 있었는데 실패한 쪽이 있으면 알린다
    // (없던 쪽은 그 자리의 다시 시도 줄이 말한다)
    val refreshAll: () -> Unit = {
        scope.launch {
            refreshing = true
            var failedWithList = false
            try {
                val hadOpen = openState.items.isNotEmpty()
                val hadUpcoming = upcomingState.items.isNotEmpty()
                val (openOk, upcomingOk) = coroutineScope {
                    awaitAll(async { open.refresh() }, async { upcoming.refresh() })
                }
                failedWithList = (!openOk && hadOpen) || (!upcomingOk && hadUpcoming)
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
                    Text(
                        stringResource(R.string.tab_home),
                        modifier = Modifier.semantics { heading() },
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        // 안전 영역은 바깥 DearbyApp이 비웠다(안쪽 Scaffold가 다시 더하지 않게)
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (bothFailed) {
                FullFailure(
                    message = openState.failure?.message().orEmpty(),
                    // 자리 표시 행 위에 당김 표시가 또 돌지 않게 표시 플래그 없이 다시 받는다
                    onRetry = {
                        scope.launch { open.refresh() }
                        scope.launch { upcoming.refresh() }
                    },
                )
            } else {
                PullToRefreshBox(isRefreshing = refreshing, onRefresh = refreshAll) {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        feedSection(
                            keyPrefix = "o",
                            title = R.string.home_open_title,
                            sub = R.string.home_open_sub,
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
                    if (hasNoItems) EmptyState()
                }
            }
        }
    }
}

// 한 묶음: 큰 제목과 보조 줄 → 날짜 소제목과 행 → 이어 받기 줄. 불러오는 중 · 실패 · 빈 묶음은 상태에 맞게 그린다
private fun LazyListScope.feedSection(
    keyPrefix: String,
    title: Int,
    sub: Int,
    store: ActivityFeedStore,
    state: ActivityFeedState,
    items: List<ActivitySummary>,
    today: () -> LocalDate,
    onOpenActivity: (String) -> Unit,
    onRetry: () -> Unit,
) {
    when (state.phase) {
        // 안내할 동작이 없는 빈 묶음은 그리지 않는다
        ActivityFeedState.Phase.Loaded -> if (items.isEmpty()) return

        else -> Unit
    }
    item(key = "$keyPrefix-title") { SectionTitle(title, sub) }
    when (state.phase) {
        ActivityFeedState.Phase.Loaded -> {
            val lastId = items.last().id
            ActivityLabels.groupByDay(items, store.status).forEach { group ->
                group.day?.let { day ->
                    item(key = "$keyPrefix-day-$day") { DayHeader(day, today()) }
                }
                itemsIndexedKeyed(group.items, keyPrefix) { index, activity ->
                    if (index > 0) {
                        HorizontalDivider(
                            Modifier.padding(start = 92.dp),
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

// 큰 섹션 제목(시안 `h2`, 22/700)과 보조 줄
@Composable
private fun SectionTitle(title: Int, sub: Int) {
    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    ) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(sub),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// 날짜 소제목(시안 `dh`): `11월 9일` 17/600 뒤에 `월요일` 13 보조색. 화면 읽기에는 한 덩어리 제목이다
@Composable
private fun DayHeader(day: LocalDate, today: LocalDate) {
    val spoken = "${day.dayText(today)} ${day.weekdayText()}"
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 2.dp)
            .semantics(mergeDescendants = true) {
                heading()
                contentDescription = spoken
            },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(day.dayText(today), style = MaterialTheme.typography.titleLarge)
        Text(
            day.weekdayText(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

// 두 목록이 모두 실패했다: 화면 가운데 오류와 다시 시도
@Composable
private fun FullFailure(message: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(
            stringResource(R.string.activities_load_failed_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = onRetry,
            modifier = Modifier.height(48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TealFill,
                contentColor = OnTealFill,
            ),
        ) {
            Text(stringResource(R.string.retry), fontWeight = FontWeight.SemiBold)
        }
    }
}

// 둘 다 비었다: 안내할 동작이 없어 글 하나만 둔다
@Composable
private fun EmptyState() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            stringResource(R.string.home_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
