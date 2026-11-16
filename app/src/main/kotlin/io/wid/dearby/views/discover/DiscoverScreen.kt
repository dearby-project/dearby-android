package io.wid.dearby.views.discover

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import io.wid.dearby.entities.activity.ActivityFeedState
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.DiscoverApi
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.matchqueue.MatchQueueStore
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.features.recruitmentalert.RecruitmentAlertButton
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyChip
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyListCard
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.ActivityDayHeader
import io.wid.dearby.widgets.activitylist.ActivityRow
import io.wid.dearby.widgets.activitylist.ActivityRowStyle
import io.wid.dearby.widgets.activitylist.FeedEmptyLine
import io.wid.dearby.widgets.activitylist.FeedFailure
import io.wid.dearby.widgets.activitylist.FeedSectionTitle
import io.wid.dearby.widgets.activitylist.SeeAllButton
import io.wid.dearby.widgets.activitylist.activityFeedItems
import io.wid.dearby.widgets.matchqueue.QueueEntryCard
import io.wid.dearby.widgets.organizationlist.OrganizationRow
import io.wid.dearby.widgets.programlist.ProgramRow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 발견 탭(계약 "발견"): 공개된 활동과 조직을 둘러본다. 로그인하지 않아도 열린다.
 * 위에서 아래로 검색 → 맞춤 대기열 카드(로그인한 회원만) → 분야로 찾기 → 곧 모집해요(줄마다 "열리면 알림") → 조직.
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
    modifier: Modifier = Modifier,
) {
    val ui by model.ui.collectAsState()
    val upcoming by model.upcoming.state.collectAsState()
    val fieldFeed by model.fieldFeed.collectAsState()
    val queueState by queue.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val now = rememberNow()
    val today by remember { derivedStateOf { seoulToday(now.value) } }
    var refreshing by remember { mutableStateOf(false) }
    // "모두 보기"로 편 묶음. 분야를 바꾸면 다시 접는다
    var feedExpanded by rememberSaveable(ui.field?.id) { mutableStateOf(false) }
    var organizationsExpanded by rememberSaveable(ui.field?.id) { mutableStateOf(false) }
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
    val feed = if (field != null) fieldFeed else upcoming
    val searching = ui.query.isNotBlank()
    // 보여 줄 것이 하나도 없다(분야도, 모집 예정인 줄도, 조직도)
    val nothing = !searching && field == null && ui.fields.isEmpty() &&
        ui.organizations.isEmpty() && feed.phase == ActivityFeedState.Phase.Loaded &&
        feed.items.isEmpty()

    val feedTitle = field?.let { stringResource(R.string.discover_field_title, it.name) }
        ?: stringResource(R.string.discover_upcoming)
    val seeAll = stringResource(R.string.see_all_of, feedTitle)
    val fieldEmpty = stringResource(R.string.discover_field_empty)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    DearbyScreenTitle(
                        stringResource(R.string.tab_discover),
                        Modifier.padding(start = DearbySpacing.titleInset),
                    )
                },
            )
        },
        snackbarHost = { DearbySnackbarHost(snackbar) },
        // 안전 영역은 바깥 DearbyApp이 비웠다(안쪽 Scaffold가 다시 더하지 않게)
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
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
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item(key = "search") { SearchField(ui.query, model::onQueryChange) }
                if (searching) {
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
                            QueueEntryCard(
                                signedIn = true,
                                covers = queueState.covers,
                                seen = queueState.seen,
                                total = queueState.total,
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
                    // 곧 모집해요(분야를 고른 동안에는 그 분야의 활동). 받은 줄이 없으면 제목도 그리지 않는다
                    val feedEmpty = feed.phase == ActivityFeedState.Phase.Loaded &&
                        feed.items.isEmpty()
                    if (!feedEmpty || field != null) {
                        item(key = "feed-title") {
                            if (field != null) {
                                FeedSectionTitle(
                                    stringResource(R.string.discover_field_title, field.name),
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
                        keyPrefix = "feed-${field?.id}",
                        state = feed,
                        status = if (field == null) RecruitmentStatus.Upcoming else null,
                        today = { today },
                        onOpenActivity = onOpenActivity,
                        onRetry = model::retryFeed,
                        onLoadMore = model::loadMore,
                        onRetryMore = model::retryLoadMore,
                        limit = DiscoverApi.PREVIEW_SIZE.takeIf { !feedExpanded },
                        seeAllLabel = seeAll,
                        onSeeAll = { feedExpanded = true },
                        empty = if (field != null) {
                            { FeedEmptyLine(Icons.Outlined.Explore, fieldEmpty) }
                        } else {
                            null
                        },
                        below = { activity ->
                            AlertRow(
                                activity = activity,
                                busy = activity.id in ui.alertBusy,
                                onToggle = { model.toggleAlert(activity) },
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
                // 아래 막대가 숨은 만큼은 안전 영역을 챙긴다(홈과 같다)
                item(key = "bottom-inset") {
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
        }
    }
}

// 맨 위 검색 칸: 활동 · 시리즈 · 조직의 이름을 찾는다. 글자를 넣으면 아래 묶음 대신 검색 결과를 보여 준다
@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val label = stringResource(R.string.discover_search)
    val focus = LocalFocusManager.current
    DearbyTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = DearbySpacing.gutter, vertical = 4.dp)
            .semantics { contentDescription = label },
        placeholder = { Text(label) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.discover_search_clear),
                    )
                }
            }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
    )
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
                // 행의 모집 줄은 시각만 쓰므로 모집 중 · 모집 예정인 활동은 날짜 소제목으로 묶는다(홈과 같다).
                // 모집이 끝난 활동은 지난 활동의 상태 줄로 그린다(검색은 끝난 활동도 찾는다)
                val (closed, recruiting) = search.activities
                    .partition { it.recruitmentStatus == RecruitmentStatus.Closed }
                ActivityLabels.groupByDay(recruiting, null).forEach { group ->
                    group.day?.let { day ->
                        item(key = "s-a-day-${group.upcoming}-$day") {
                            ActivityDayHeader(day, today())
                        }
                    }
                    group.items.forEach { activity ->
                        item(key = "s-a:${activity.id}") {
                            ActivityRow(activity, onClick = { onOpenActivity(activity.id) })
                        }
                    }
                }
                closed.forEach { activity ->
                    item(key = "s-a:${activity.id}") {
                        ActivityRow(
                            activity,
                            onClick = { onOpenActivity(activity.id) },
                            style = ActivityRowStyle.Past(today()),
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
