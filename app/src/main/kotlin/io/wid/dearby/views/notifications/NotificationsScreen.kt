package io.wid.dearby.views.notifications

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.wid.dearby.R
import io.wid.dearby.entities.activity.toActivityFailure
import io.wid.dearby.entities.notification.AppNotification
import io.wid.dearby.entities.profile.ui.Avatar
import io.wid.dearby.shared.lib.PagedFeed
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.ActivityDayHeader
import io.wid.dearby.widgets.loadstate.MoreFooter
import io.wid.dearby.widgets.loadstate.messageRes
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 알림 목록(시안 ㉗-g · ㉗-g2, 홈 머리의 종): 보낸 날의 날짜 소제목 아래 줄마다 왼쪽 원형 그림(없으면 주어의 첫 글자) · 굵은 주어가
 * 섞인 한 문장 · 보낸 시각, 안 읽었으면 왼쪽 청록 점, 오른쪽에 썸네일(있을 때만). 누르면 읽음으로 하고 열 곳으로 간다(활동 상세 ·
 * 받은 명함 · QR 탭). 앱 막대의 `모두 읽음`은 안 읽은 것이 있을 때만 누를 수 있다. 끝에서 다음 쪽을 이어 받고 당겨서 새로 고친다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    model: NotificationsViewModel,
    unreadCount: Int,
    onOpen: (AppNotification) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by model.feed.state.collectAsState()
    val readHere by model.readHere.collectAsState()
    val allRead by model.allRead.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var refreshing by remember { mutableStateOf(false) }
    val now = rememberNow()
    val today by remember { derivedStateOf { seoulToday(now.value) } }
    val failedAllRead = stringResource(R.string.notifications_mark_all_failed)
    val listState = rememberLazyListState()

    // 끝 줄이 보이면 다음 쪽을 받는다
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            info.totalItemsCount > 0 &&
                (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 3
        }.distinctUntilChanged().filter { it }.collect { model.feed.loadMore() }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.notifications_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    val hasUnread = !allRead && (
                        unreadCount > 0 ||
                            state.items.any { it.unread && it.id !in readHere }
                        )
                    if (state.phase == PagedFeed.Phase.Loaded && state.items.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    if (!model.markAllRead()) {
                                        snackbar.currentSnackbarData?.dismiss()
                                        snackbar.showSnackbar(failedAllRead)
                                    }
                                }
                            },
                            enabled = hasUnread,
                        ) { Text(stringResource(R.string.notifications_mark_all)) }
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
                        model.refresh().join()
                    } finally {
                        refreshing = false
                    }
                }
            },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            when (state.phase) {
                PagedFeed.Phase.Loading -> {
                    val loading = stringResource(R.string.loading)
                    Box(
                        Modifier.fillMaxSize().semantics { contentDescription = loading },
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                }

                PagedFeed.Phase.Failed -> DearbyEmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = stringResource(
                        (state.error?.toActivityFailure())
                            ?.messageRes(R.string.notifications_failed)
                            ?: R.string.notifications_failed,
                    ),
                    modifier = Modifier.fillMaxSize(),
                    actionLabel = stringResource(R.string.retry),
                    onAction = { model.refresh() },
                )

                PagedFeed.Phase.Loaded -> if (state.items.isEmpty()) {
                    // 비었을 때: 종 원과 한 줄(웹과 같다. 안내할 동작이 없어 설명은 두지 않는다)
                    LazyColumn(Modifier.fillMaxSize()) {
                        item {
                            DearbyEmptyState(
                                icon = Icons.Outlined.Notifications,
                                title = stringResource(R.string.notifications_empty),
                                modifier = Modifier.fillMaxWidth().padding(top = 160.dp),
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        notificationItems(
                            items = state.items,
                            today = today,
                            isUnread = { it.unread && !allRead && it.id !in readHere },
                            onClick = { item ->
                                model.open(item)
                                onOpen(item)
                            },
                        )
                        item(key = "more") {
                            MoreFooter(state, R.string.notifications_more, model.feed::loadMore)
                        }
                    }
                }
            }
        }
    }
}

// 보낸 날(서울 날짜)마다 소제목을 두고 그 아래 줄을 놓는다. 서버 순서(최신순) 그대로다
private fun LazyListScope.notificationItems(
    items: List<AppNotification>,
    today: LocalDate,
    isUnread: (AppNotification) -> Boolean,
    onClick: (AppNotification) -> Unit,
) {
    var lastDay: LocalDate? = null
    items.forEach { item ->
        val day = item.sentAt?.atZone(SeoulZone)?.toLocalDate()
        if (day != null && day != lastDay) {
            lastDay = day
            item(key = "d:$day", contentType = "day") { ActivityDayHeader(day, today) }
        }
        item(key = item.id, contentType = "row") {
            NotificationRow(item, unread = isUnread(item), onClick = { onClick(item) })
        }
    }
}

@Composable
private fun NotificationRow(item: AppNotification, unread: Boolean, onClick: () -> Unit) {
    val time = item.sentAt?.atZone(SeoulZone)?.toLocalTime()?.clockText()
    val unreadLabel = stringResource(R.string.notifications_unread)
    val spoken = listOfNotNull(if (unread) unreadLabel else null, item.message, time)
        .joinToString(", ")
    val text = buildAnnotatedString {
        val bold = item.subjectLength
        if (bold > 0) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                append(item.message.substring(0, bold))
            }
        }
        append(item.message.substring(bold))
    }
    Row(
        Modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 8.dp, end = DearbySpacing.gutter, top = 12.dp, bottom = 12.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.Top,
    ) {
        // 안 읽음 점(색만으로 알리지 않는다: 화면 읽기는 "읽지 않음"을 먼저 읽는다)
        Box(Modifier.padding(top = 18.dp).size(8.dp)) {
            if (unread) {
                Box(
                    Modifier.fillMaxSize().clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
        Spacer(Modifier.size(8.dp))
        Avatar(
            item.subject.ifBlank { "?" },
            size = 44.dp,
            textStyle = MaterialTheme.typography.titleMedium,
            imageUrl = item.iconUrl,
        )
        Column(
            Modifier.weight(1f).padding(start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 4)
            if (time != null) {
                Text(
                    time,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val thumbnail = item.thumbnailUrl?.takeIf { it.startsWith("https://") }
        if (thumbnail != null) {
            AsyncImage(
                model = thumbnail,
                contentDescription = null,
                modifier = Modifier.size(48.dp).clip(MaterialTheme.shapes.small),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
