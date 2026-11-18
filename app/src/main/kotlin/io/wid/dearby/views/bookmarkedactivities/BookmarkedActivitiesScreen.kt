package io.wid.dearby.views.bookmarkedactivities

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.FeedEmptyLine
import io.wid.dearby.widgets.activitylist.activityFeedItems
import kotlinx.coroutines.launch

/**
 * 찜한 활동(계약 "팔로우", 내 프로필): 북마크로 찜한 활동을 찜한 때의 최근 순으로, 끝 행이 나타나면 다음 쪽을 커서로 이어 받는다.
 * 줄은 활동 목록과 같은 부품이고 누르면 활동 상세로 가며, 왼쪽으로 밀면 찜을 취소한다. 모집이 끝난 활동도 남는다(줄이 상태를 말한다)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarkedActivitiesScreen(
    model: BookmarkedActivitiesViewModel,
    onBack: () -> Unit,
    onOpenActivity: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val open = model.feed
    val state by open.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val cancelFailed = stringResource(R.string.bookmark_cancel_failed)
    val cancelled = stringResource(R.string.bookmark_cancel_done)
    val undoLabel = stringResource(R.string.undo)
    val now = rememberNow()
    val today by remember { derivedStateOf { seoulToday(now.value) } }
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(open) { open.loadIfNeeded() }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.bookmarked_title)) },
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
        snackbarHost = { DearbySnackbarHost(snackbar) },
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
                            stringResource(R.string.bookmarked_empty),
                        )
                    },
                    // 서버 순서(찜한 때의 최근 순)를 지키고 줄에 날짜를 쓴다
                    dayHeaders = false,
                    // 밀어서 찜 취소(iOS와 같다). 화면 읽기에는 줄의 보조 동작 "찜 취소"로도 있다
                    rowWrapper = { activity, rowModifier, row ->
                        val cancel: () -> Unit = {
                            scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                val done = model.cancel(activity.id)
                                if (done == null) {
                                    snackbar.showSnackbar(cancelFailed)
                                    return@launch
                                }
                                // 되돌리기: 다시 찜하고 목록 제자리에 돌려놓는다
                                val result = snackbar.showSnackbar(
                                    cancelled,
                                    actionLabel = undoLabel,
                                    duration = SnackbarDuration.Long,
                                )
                                if (result == SnackbarResult.ActionPerformed && !done.undo()) {
                                    snackbar.showSnackbar(cancelFailed)
                                }
                            }
                        }
                        CancelableRow(rowModifier, cancel, row)
                    },
                )
            }
        }
    }
}

// 왼쪽으로 밀면 찜 취소(iOS와 같다). 뒤에 "찜 취소"가 드러나고, 줄은 페이지 바탕색으로 덮어 밀리는 동안 비치지 않게 한다
@Composable
private fun CancelableRow(
    modifier: Modifier,
    onCancel: () -> Unit,
    content: @Composable () -> Unit,
) {
    val label = stringResource(R.string.bookmark_cancel)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onCancel()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Row(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.BookmarkRemove,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
                Text(
                    label,
                    modifier = Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
    ) {
        Box(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).semantics {
                customActions = listOf(
                    CustomAccessibilityAction(label) {
                        onCancel()
                        true
                    },
                )
            },
        ) { content() }
    }
}
