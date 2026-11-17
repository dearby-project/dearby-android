package io.wid.dearby.views.likedactivities

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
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
 * 관심 표시한 활동(계약 "팔로우"의 "관심 표시한 활동", 내 프로필): 하트를 남긴 활동을 최근 순으로, 끝 행이 나타나면 다음 쪽을 커서로 이어 받는다.
 * 줄은 활동 목록과 같은 부품이고 누르면 활동 상세로 간다. 모집이 끝난 활동도 남는다(줄이 상태를 말한다)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LikedActivitiesScreen(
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
                title = { DearbyScreenTitle(stringResource(R.string.liked_title)) },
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
                    keyPrefix = "l",
                    state = state,
                    status = open.status,
                    today = { today },
                    onOpenActivity = onOpenActivity,
                    onRetry = { scope.launch { open.refresh() } },
                    onLoadMore = open::loadMore,
                    onRetryMore = open::retryLoadMore,
                    empty = {
                        FeedEmptyLine(
                            Icons.Outlined.FavoriteBorder,
                            stringResource(R.string.liked_empty),
                        )
                    },
                    // 서버 순서(최근 관심 순)를 지키고 줄에 날짜를 쓴다
                    dayHeaders = false,
                )
            }
        }
    }
}
