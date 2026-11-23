package io.wid.dearby.views.discover

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.wid.dearby.R
import io.wid.dearby.app.navigation.RegionActivitiesRoute
import io.wid.dearby.entities.activity.ActivityFeedState
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.DiscoverApi
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.matchqueue.MatchQueueStore
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.features.follow.SeriesFollowRow
import io.wid.dearby.features.recruitmentalert.RecruitmentAlertButton
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyBackdropHost
import io.wid.dearby.shared.ui.DearbyChip
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyListCard
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTopBarActions
import io.wid.dearby.shared.ui.DearbyTopBarFrame
import io.wid.dearby.shared.ui.DearbyTopBarHeight
import io.wid.dearby.shared.ui.LocalTabBarInset
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.ActivityRow
import io.wid.dearby.widgets.activitylist.ActivityRowStyle
import io.wid.dearby.widgets.activitylist.FeedEmptyLine
import io.wid.dearby.widgets.activitylist.FeedFailure
import io.wid.dearby.widgets.activitylist.FeedSectionTitle
import io.wid.dearby.widgets.activitylist.SeeAllButton
import io.wid.dearby.widgets.activitylist.activityFeedItems
import io.wid.dearby.widgets.matchqueue.MatchQueueCard
import io.wid.dearby.widgets.notificationbell.NotificationBell
import io.wid.dearby.widgets.organizationlist.OrganizationRow
import io.wid.dearby.widgets.programlist.ProgramRow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 발견 탭(계약 "발견"): 공개된 활동과 조직을 둘러본다. 로그인하지 않아도 열린다.
 * 위에서 아래로 검색 → 맞춤 대기열 카드(로그인한 회원만) → 분야로 찾기 → 지역으로 찾기(내 주변 · 온라인 · 시 · 도 칩) → 곧 모집해요(줄마다 "열리면 알림") → 조직.
 * 보여 줄 것이 없는 묶음은 그리지 않는다. 지금 모집 중인 활동의 목록은 홈에 있다.
 * 한 줄은 시리즈(프로그램) 하나와 그 대표 회차이고 누르면 대표 회차의 활동 화면으로 간다. 행 · 묶음 제목 · 빈 묶음은 홈과 같은 부품이다.
 * 검색어를 넣으면 묶음 대신 활동 · 시리즈 · 조직의 이름 검색 결과를 보여 준다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    model: DiscoverViewModel,
    queue: MatchQueueStore,
    signedIn: Boolean,
    onSignIn: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenActivity: (String) -> Unit,
    onOpenProgram: (String) -> Unit,
    onOpenOrganization: (String) -> Unit,
    onOpenRegion: (RegionActivitiesRoute) -> Unit,
    modifier: Modifier = Modifier,
    unreadCount: Int = 0,
    onOpenNotifications: (() -> Unit)? = null,
    onOpenSettings: () -> Unit = {},
) {
    val ui by model.ui.collectAsState()
    val upcoming by model.upcoming.state.collectAsState()
    val fieldFeed by model.fieldFeed.collectAsState()
    val followedSeries by model.followedSeries.collectAsState()
    val seriesBusy by model.seriesBusy.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val now = rememberNow()
    val today by remember { derivedStateOf { seoulToday(now.value) } }
    var refreshing by remember { mutableStateOf(false) }
    // "모두 보기"로 편 묶음. 분야를 바꾸면 다시 접는다
    val feedKey = ui.field?.id ?: ui.allFields.toString()
    var feedExpanded by rememberSaveable(feedKey) { mutableStateOf(false) }
    var organizationsExpanded by rememberSaveable(feedKey) { mutableStateOf(false) }
    val refreshFailed = stringResource(R.string.home_refresh_failed)

    LifecycleResumeEffect(model) {
        model.appear()
        onPauseOrDispose {}
    }
    LaunchedEffect(signedIn) { model.onSession(signedIn) }
    val notice = ui.notice?.let { stringResource(it) }
    LaunchedEffect(notice) {
        if (notice != null) {
            model.noticeShown()
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(notice)
        }
    }

    val field = ui.field
    // 분야나 "전체"를 골랐다: 곧 모집해요 자리에 그 목록이 온다
    val fieldMode = field != null || ui.allFields
    val feed = if (fieldMode) fieldFeed else upcoming
    val searching = ui.query.isNotBlank()
    // 보여 줄 것이 하나도 없다(분야도, 모집 예정인 줄도, 조직도)
    val nothing = !searching && !fieldMode && ui.fields.isEmpty() &&
        ui.organizations.isEmpty() && feed.phase == ActivityFeedState.Phase.Loaded &&
        feed.items.isEmpty()

    val allName = stringResource(R.string.discover_all)
    val feedTitle = if (fieldMode) {
        stringResource(R.string.discover_field_title, field?.name ?: allName)
    } else {
        stringResource(R.string.discover_upcoming)
    }
    val seeAll = stringResource(R.string.see_all_of, feedTitle)
    val fieldEmpty = stringResource(
        if (ui.allFields) R.string.discover_all_empty else R.string.discover_field_empty,
    )

    var searchFocused by remember { mutableStateOf(false) }
    // 검색어가 남아 있으면(다른 탭에 다녀온 뒤 포함) 검색 중이다: 칸이 한 줄 전체로 커지고 알약은 숨는다
    val searchActive = searchFocused || ui.query.isNotEmpty()
    // 시스템 뒤로 가기(제스처 · 단추)도 검색 중에는 검색을 닫는다: 검색어를 비우고 키보드를 내려 발견의 처음 화면으로 돌아간다
    val focus = LocalFocusManager.current
    BackHandler(enabled = searchActive) {
        model.onQueryChange("")
        focus.clearFocus()
    }
    // 떠 있는 앱 막대(시안 ⑬-A): 검색 칸이 남는 폭을 채우고 오른쪽에 설정 · 알림 유리 알약. 검색을 시작하면 알약은 사라지고 칸이 한 줄 전체로 커진다(⑬-A2)
    DearbyBackdropHost(
        modifier = modifier.fillMaxSize(),
        overlay = {
            DearbyTopBarFrame {
                DiscoverSearchBar(
                    query = ui.query,
                    onQueryChange = model::onQueryChange,
                    onActiveChange = { searchFocused = it },
                    modifier = Modifier.weight(1f),
                )
                if (onOpenNotifications != null && !searchActive) {
                    Spacer(Modifier.width(8.dp))
                    DearbyTopBarActions {
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.settings_open),
                            )
                        }
                        NotificationBell(unreadCount, onOpenNotifications)
                    }
                }
            }
            DearbySnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).padding(bottom = LocalTabBarInset.current),
            )
        },
    ) {
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    val ok = try {
                        model.refresh()
                    } finally {
                        refreshing = false
                    }
                    if (!ok && feed.items.isNotEmpty()) {
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar(refreshFailed)
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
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
                contentPadding = PaddingValues(
                    top = DearbyTopBarHeight,
                    bottom = 24.dp + LocalTabBarInset.current,
                ),
            ) {
                if (searching) {
                    item(key = "search-title") {
                        FeedSectionTitle(stringResource(R.string.discover_search_title))
                    }
                    searchResults(
                        search = ui.search,
                        query = ui.query.trim(),
                        today = { today },
                        onRetry = model::retrySearch,
                        onOpenActivity = onOpenActivity,
                        onOpenProgram = onOpenProgram,
                        onOpenOrganization = onOpenOrganization,
                    )
                } else {
                    // 맞춤 대기열의 제자리는 발견 맨 위다(로그인한 회원에게만)
                    if (signedIn) {
                        item(key = "queue") {
                            MatchQueueCard(
                                store = queue,
                                signedIn = true,
                                onOpen = onOpenQueue,
                                onSignIn = onSignIn,
                            )
                        }
                    }
                    if (ui.fields.isNotEmpty()) {
                        item(key = "fields-title") {
                            FeedSectionTitle(stringResource(R.string.discover_fields))
                        }
                        item(key = "fields") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = DearbySpacing.gutter),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                item(key = "all") {
                                    DearbyChip(
                                        label = allName,
                                        selected = ui.allFields,
                                        onClick = model::selectAll,
                                    )
                                }
                                items(ui.fields, key = { it.id }) { item ->
                                    DearbyChip(
                                        label = item.name,
                                        selected = item.id == field?.id,
                                        onClick = { model.selectField(item) },
                                    )
                                }
                            }
                        }
                    }
                    // 지역으로 찾기: 칩을 누르면 그 조건의 목록 화면이 열린다(고른 조건은 기억하지 않는다)
                    item(key = "regions-title") {
                        FeedSectionTitle(stringResource(R.string.discover_regions))
                    }
                    item(key = "regions") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = DearbySpacing.gutter),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item(key = "nearby") {
                                DearbyChip(
                                    label = stringResource(R.string.region_nearby),
                                    selected = false,
                                    onClick = { onOpenRegion(RegionActivitiesRoute("nearby")) },
                                )
                            }
                            item(key = "online") {
                                DearbyChip(
                                    label = stringResource(R.string.region_online),
                                    selected = false,
                                    onClick = { onOpenRegion(RegionActivitiesRoute("online")) },
                                )
                            }
                            items(ui.regions, key = { it.code }) { region ->
                                DearbyChip(
                                    label = region.code,
                                    selected = false,
                                    onClick = {
                                        onOpenRegion(RegionActivitiesRoute("region", region.code))
                                    },
                                )
                            }
                        }
                    }
                    // 곧 모집해요(분야를 고른 동안에는 그 분야의 활동). 받은 줄이 없으면 제목도 그리지 않는다
                    val feedEmpty = feed.phase == ActivityFeedState.Phase.Loaded &&
                        feed.items.isEmpty()
                    if (!feedEmpty || fieldMode) {
                        item(key = "feed-title") {
                            if (fieldMode) {
                                FeedSectionTitle(
                                    feedTitle,
                                    stringResource(R.string.discover_field_sub),
                                )
                            } else {
                                FeedSectionTitle(
                                    stringResource(R.string.discover_upcoming),
                                    stringResource(R.string.home_upcoming_sub),
                                )
                            }
                        }
                    }
                    activityFeedItems(
                        keyPrefix = "feed-${field?.id ?: ui.allFields}",
                        state = feed,
                        status = null,
                        today = { today },
                        onOpenActivity = onOpenActivity,
                        onRetry = model::retryFeed,
                        onLoadMore = model::loadMore,
                        onRetryMore = model::retryLoadMore,
                        limit = DiscoverApi.PREVIEW_SIZE.takeIf { !feedExpanded },
                        seeAllLabel = seeAll,
                        onSeeAll = { feedExpanded = true },
                        empty = if (fieldMode) {
                            { FeedEmptyLine(Icons.Outlined.Explore, fieldEmpty) }
                        } else {
                            null
                        },
                        dayHeaders = false,
                        pastSeries = true,
                        below = { activity ->
                            AlertRow(
                                activity = activity,
                                busy = activity.id in ui.alertBusy,
                                onToggle = { model.toggleAlert(activity) },
                            )
                            SeriesFollowRow(
                                activity = activity,
                                followed = activity.program.id in followedSeries,
                                busy = activity.program.id in seriesBusy,
                                onToggle = { model.toggleSeriesFollow(activity) },
                            )
                        },
                    )
                    if (ui.organizations.isNotEmpty()) {
                        item(key = "organizations") {
                            OrganizationCard(
                                organizations = ui.organizations,
                                expanded = organizationsExpanded,
                                onExpand = { organizationsExpanded = true },
                                onOpen = onOpenOrganization,
                                modifier = Modifier.padding(
                                    start = DearbySpacing.gutter,
                                    top = 16.dp,
                                    end = DearbySpacing.gutter,
                                ),
                            )
                        }
                    }
                    if (nothing) {
                        item(key = "nothing") {
                            FeedEmptyLine(
                                Icons.Outlined.Explore,
                                stringResource(R.string.discover_empty),
                            )
                        }
                    }
                }
            }
        }
    }
}

// 모집 예정인 줄 아래의 "열리면 알림" 단추. 글 열의 왼쪽 선(썸네일 64 + 간격 12)에 맞춘다
@Composable
private fun AlertRow(activity: ActivitySummary, busy: Boolean, onToggle: () -> Unit) {
    if (activity.recruitmentStatus != RecruitmentStatus.Upcoming) return
    Row(Modifier.padding(start = DearbySpacing.gutter + 76.dp, bottom = 6.dp)) {
        RecruitmentAlertButton(
            alerted = activity.recruitmentAlert == true,
            onClick = onToggle,
            enabled = !busy,
        )
    }
}

// 조직 묶음(조직 화면의 하위 조직 카드와 같은 부품): 처음 다섯 줄과 "모두 보기". 줄마다 `활동 n개`
@Composable
private fun OrganizationCard(
    organizations: List<Organization>,
    expanded: Boolean,
    onExpand: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.discover_organizations)
    val shown = if (expanded) organizations else organizations.take(DiscoverApi.PREVIEW_SIZE)
    DearbyListCard(title, modifier) {
        shown.forEachIndexed { index, organization ->
            if (index > 0) DearbyGroupDivider()
            OrganizationRow(
                organization,
                onClick = { onOpen(organization.id) },
                detail = organization.activityCount?.let {
                    stringResource(R.string.discover_activity_count, it)
                },
            )
        }
        if (shown.size < organizations.size) {
            SeeAllButton(stringResource(R.string.see_all_of, title), onExpand)
        }
    }
}

// 검색 결과: 활동(홈의 행) → 시리즈(프로그램 행) → 조직(조직 행). 찾는 동안은 진행 표시, 하나도 없으면 한 줄로 알린다
private fun androidx.compose.foundation.lazy.LazyListScope.searchResults(
    search: DiscoverSearch,
    query: String,
    today: () -> LocalDate,
    onRetry: () -> Unit,
    onOpenActivity: (String) -> Unit,
    onOpenProgram: (String) -> Unit,
    onOpenOrganization: (String) -> Unit,
) {
    when {
        search.failed -> item(key = "s-failed") {
            FeedFailure(stringResource(R.string.discover_search_failed), onRetry)
        }

        // 앞 검색어의 결과는 새 결과가 올 때까지 보이지 않게 한다
        search.loading || search.query != query -> item(key = "s-loading") {
            val loading = stringResource(R.string.loading)
            Box(
                Modifier.fillMaxWidth().padding(vertical = 32.dp)
                    .semantics { contentDescription = loading },
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        search.isEmpty -> item(key = "s-empty") {
            Text(
                stringResource(R.string.discover_search_empty, query),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = DearbySpacing.gutter, vertical = 32.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        else -> {
            if (search.activities.isNotEmpty()) {
                item(key = "s-a-title") {
                    FeedSectionTitle(stringResource(R.string.discover_search_activities))
                }
                // 서버 순서 그대로(모집 중 → 모집 예정 → 지난 활동). 줄에 남은 날과 시작 날짜를 쓴다(웹과 같다).
                // 모집이 끝난 활동은 지난 활동의 상태 줄로 그린다(검색은 끝난 활동도 찾는다)
                search.activities.forEachIndexed { index, activity ->
                    item(key = "s-a:${activity.id}") {
                        if (index > 0) {
                            HorizontalDivider(
                                Modifier.padding(start = DearbySpacing.gutter + 76.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                        ActivityRow(
                            activity,
                            onClick = { onOpenActivity(activity.id) },
                            style = if (activity.recruitmentStatus == RecruitmentStatus.Closed) {
                                ActivityRowStyle.Past
                            } else {
                                ActivityRowStyle.Recruiting
                            },
                            showDate = true,
                        )
                    }
                }
            }
            if (search.programs.isNotEmpty()) {
                item(key = "s-programs") {
                    DearbyListCard(
                        stringResource(R.string.discover_search_programs),
                        Modifier.padding(
                            start = DearbySpacing.gutter,
                            top = 16.dp,
                            end = DearbySpacing.gutter,
                        ),
                    ) {
                        search.programs.forEachIndexed { index, program ->
                            if (index > 0) DearbyGroupDivider()
                            ProgramRow(program, today(), onClick = { onOpenProgram(program.id) })
                        }
                    }
                }
            }
            if (search.organizations.isNotEmpty()) {
                item(key = "s-organizations") {
                    DearbyListCard(
                        stringResource(R.string.discover_organizations),
                        Modifier.padding(
                            start = DearbySpacing.gutter,
                            top = 16.dp,
                            end = DearbySpacing.gutter,
                        ),
                    ) {
                        search.organizations.forEachIndexed { index, organization ->
                            if (index > 0) DearbyGroupDivider()
                            OrganizationRow(
                                organization,
                                onClick = { onOpenOrganization(organization.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}
