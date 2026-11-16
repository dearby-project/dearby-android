package io.wid.dearby.views.openactivities

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityFeedStore
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.FeedEmptyLine
import io.wid.dearby.widgets.activitylist.activityFeedItems
import kotlinx.coroutines.launch

/**
 * 지원할 수 있는 활동의 전체 목록(홈의 "모두 보기", 계약 "홈의 오늘과 내 활동"): 지금 모집 중인 줄을 마감이 가까운 순으로,
 * 끝 행이 나타나면 다음 쪽을 커서로 이어 받는다. 홈과 같은 목록([open])을 나눠 써서 홈에서 본 다섯 줄이 그대로 이어진다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenActivitiesScreen(
    open: ActivityFeedStore,
    onBack: () -> Unit,
    onOpenActivity: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by open.state.collectAsState()
    val now = rememberNow()
    val today by remember { derivedStateOf { seoulToday(now.value) } }
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(open) { open.loadIfNeeded() }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.home_open_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    try {
                        open.refresh()
                    } finally {
                        refreshing = false
                    }
                }
            },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                activityFeedItems(
                    keyPrefix = "o",
                    state = state,
                    status = open.status,
                    today = { today },
                    onOpenActivity = onOpenActivity,
                    onRetry = { scope.launch { open.refresh() } },
                    onLoadMore = open::loadMore,
                    onRetryMore = open::retryLoadMore,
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
