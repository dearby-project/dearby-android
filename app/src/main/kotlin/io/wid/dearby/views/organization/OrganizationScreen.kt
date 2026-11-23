package io.wid.dearby.views.organization

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.DiscoverApi
import io.wid.dearby.entities.follow.FollowApi
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramApi
import io.wid.dearby.entities.region.RegionQuery
import io.wid.dearby.shared.lib.DetailState
import io.wid.dearby.shared.lib.PagedFeed
import io.wid.dearby.shared.lib.dearbyWebUrl
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.lib.shareLink
import io.wid.dearby.shared.ui.DearbyCoverScaffold
import io.wid.dearby.shared.ui.DearbyListCard
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTopBarHeight
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.ActivityRow
import io.wid.dearby.widgets.activitylist.ActivityRowPlaceholder
import io.wid.dearby.widgets.activitylist.SeeAllButton
import io.wid.dearby.widgets.loadstate.DetailStatus
import io.wid.dearby.widgets.loadstate.LoadFailureRow
import io.wid.dearby.widgets.loadstate.MoreFooter
import io.wid.dearby.widgets.organizationlist.OrganizationRow
import io.wid.dearby.widgets.programlist.ProgramRow
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val PLACEHOLDER_ROWS = 3

/**
 * 조직 화면(시안 ⑦): 머리(배너 · 로고와 팔로우 단추 · 이름 · 경로 줄 · 지역 · 팔로워 수 · 개수) → 프로그램 → 하위 조직.
 * `GET /v1/organizations/{id}`와 그 `/programs`(최근 활동 순) · `/children`을 로그인 없이 병렬로 받고, 두 목록은 20개씩 이어 받는다.
 * 프로그램이나 하위 조직이 없으면 그 묶음은 안내할 동작이 없어 그리지 않는다(시안의 "하위 조직이 없어요" 줄도 같다).
 * 없는 조직(404)은 글 하나만 둔다. 아래로 당겨 다시 받고, 오른쪽 위 공유는 웹 주소를 보낸다. 불러오기는 [OrganizationViewModel]이 맡는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizationScreen(
    organizationId: String,
    organizations: OrganizationApi,
    discover: DiscoverApi,
    programs: ProgramApi,
    follows: FollowApi,
    signedIn: Boolean,
    requireSignIn: suspend () -> Boolean,
    onBack: () -> Unit,
    onOpenOrganization: (String) -> Unit,
    onOpenProgram: (String) -> Unit,
    onOpenActivity: (String) -> Unit,
    onOpenNearby: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = viewModel(key = organizationId) {
        OrganizationViewModel(
            organizationId,
            organizations,
            discover,
            programs,
            follows,
            requireSignIn,
        )
    }
    val state by model.uiState.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val followFailed = stringResource(R.string.follow_failed)
    val unfollowFailed = stringResource(R.string.unfollow_failed)
    // 로그인하거나 로그아웃하면 머리의 `following`을 다시 받는다(처음 그릴 때는 이미 받는 중이다)
    var seenSignedIn by remember { mutableStateOf(signedIn) }
    LaunchedEffect(signedIn) {
        if (signedIn != seenSignedIn) {
            seenSignedIn = signedIn
            model.onSessionChanged()
        }
    }
    DearbyCoverScaffold(
        onBack = onBack,
        modifier = modifier,
        actions = (state.head as? DetailState.Loaded)?.let { loaded ->
            {
                IconButton(
                    onClick = {
                        context.shareLink(
                            loaded.value.name,
                            dearbyWebUrl("/organizations/$organizationId"),
                        )
                    },
                ) {
                    Icon(
                        Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.share),
                    )
                }
            }
        },
        snackbarHost = { DearbySnackbarHost(snackbar) },
    ) { padding ->
        DetailStatus(
            state = state.head,
            notFound = R.string.organization_not_found,
            failed = R.string.organization_load_failed,
            onRetry = { model.loadHead() },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) { organization ->
            PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = model::refresh) {
                val now by rememberNow()
                val programsLoaded = state.programs.phase == PagedFeed.Phase.Loaded
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(
                            start = DearbySpacing.gutter,
                            end = DearbySpacing.gutter,
                            top = DearbyTopBarHeight,
                            bottom = 24.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    OrganizationHeadView(
                        organization = organization,
                        programCount = state.programs.totalCount.takeIf { programsLoaded },
                        counts = state.counts,
                        onOpenOrganization = onOpenOrganization,
                        onToggleFollow = {
                            model.toggleFollow { unfollow ->
                                scope.launch {
                                    snackbar.currentSnackbarData?.dismiss()
                                    snackbar.showSnackbar(
                                        if (unfollow) unfollowFailed else followFailed,
                                    )
                                }
                            }
                        },
                        followBusy = state.followBusy,
                    )
                    NearbyCard(state.nearby, state.nearbyMore, onOpenActivity, onOpenNearby)
                    ProgramsCard(
                        state.programs,
                        seoulToday(now),
                        model.programFeed,
                        onOpenProgram,
                    )
                    RegisteredCard(
                        state.registered,
                        seoulToday(now),
                        onRetry = { model.loadRegistered() },
                        onOpenProgram = onOpenProgram,
                    )
                    ChildrenCard(state.children, model.childFeed, onOpenOrganization)
                }
            }
        }
    }
}

/**
 * "주변 활동"(계약 "발견" › "지역으로 찾기"): 이 조직 위치에서 반경 10km 안의 활동을 가까운 순으로 처음 몇 줄. 줄마다 거리가 붙고
 * 더 있으면 "모두"로 전체 목록(반경 3 · 10 · 30km 고르기)을 연다. 비었거나 조직 위치를 모르면 그리지 않는다
 */
@Composable
private fun NearbyCard(
    items: List<ActivitySummary>,
    more: Boolean,
    onOpenActivity: (String) -> Unit,
    onOpenAll: () -> Unit,
) {
    if (items.isEmpty()) return
    val title = stringResource(R.string.organization_section_nearby)
    DearbyListCard(title) {
        Text(
            stringResource(R.string.organization_nearby_sub, RegionQuery.DEFAULT_RADIUS_KM),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = DearbySpacing.cardInset,
                end = DearbySpacing.cardInset,
                bottom = 4.dp,
            ),
        )
        items.forEachIndexed { index, activity ->
            if (index > 0) RowDivider()
            ActivityRow(
                activity,
                onClick = { onOpenActivity(activity.id) },
                horizontalPadding = DearbySpacing.cardInset,
                showDate = true,
            )
        }
        if (more) {
            SeeAllButton(
                stringResource(R.string.organization_nearby_all),
                onOpenAll,
                label = stringResource(R.string.organization_nearby_more),
            )
        }
    }
}

// 프로그램 묶음: 받는 동안은 자리 표시 행, 실패하면 다시 시도, 비었으면 그리지 않는다
@Composable
private fun ProgramsCard(
    state: PagedFeed.State<Program>,
    today: LocalDate,
    feed: PagedFeed<Program>,
    onOpenProgram: (String) -> Unit,
) {
    val title = stringResource(R.string.organization_section_programs)
    when (state.phase) {
        PagedFeed.Phase.Loading -> DearbyListCard(title) {
            repeat(PLACEHOLDER_ROWS) {
                ActivityRowPlaceholder(
                    announcesLoading = it == 0,
                    horizontalPadding = DearbySpacing.cardInset,
                )
            }
        }

        PagedFeed.Phase.Failed -> DearbyListCard(title) {
            LoadFailureRow(
                state.error,
                R.string.organization_programs_load_failed,
                onRetry = { feed.refresh() },
            )
        }

        PagedFeed.Phase.Loaded -> if (state.items.isNotEmpty()) {
            DearbyListCard(title) {
                state.items.forEachIndexed { index, program ->
                    if (index > 0) RowDivider()
                    ProgramRow(program, today, onClick = { onOpenProgram(program.id) })
                }
                MoreFooter(state, R.string.more_programs, feed::loadMore)
            }
        }
    }
}

/**
 * "이 조직에 등록된 활동"(계약 02 "활동 등록" · "조직 페이지", 서버 affiliation.md): 이 조직과 하위 조직에 소속 회원이 등록한 공개
 * 프로그램. 기관이 공식으로 연 것이 아니라서 아래에 "소속 회원이 연 활동이에요…"를 둔다. 받는 동안 · 비었을 때는 그리지 않고 실패하면
 * 다시 시도
 */
@Composable
private fun RegisteredCard(
    state: DetailState<List<Program>>,
    today: LocalDate,
    onRetry: () -> Unit,
    onOpenProgram: (String) -> Unit,
) {
    val title = stringResource(R.string.organization_section_registered)
    when (state) {
        is DetailState.Failed -> DearbyListCard(title) {
            LoadFailureRow(state.error, R.string.organization_registered_load_failed, onRetry)
        }

        is DetailState.Loaded -> if (state.value.isNotEmpty()) {
            DearbyListCard(title) {
                state.value.forEachIndexed { index, program ->
                    if (index > 0) RowDivider()
                    ProgramRow(program, today, onClick = { onOpenProgram(program.id) })
                }
                Text(
                    stringResource(R.string.organization_registered_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        start = DearbySpacing.cardInset,
                        end = DearbySpacing.cardInset,
                        top = 8.dp,
                    ),
                )
            }
        }

        else -> Unit
    }
}

// 하위 조직 묶음: 받는 동안과 비었을 때는 그리지 않고, 실패하면 다시 시도
@Composable
private fun ChildrenCard(
    state: PagedFeed.State<Organization>,
    feed: PagedFeed<Organization>,
    onOpenOrganization: (String) -> Unit,
) {
    val title = stringResource(R.string.organization_section_children)
    when (state.phase) {
        PagedFeed.Phase.Loading -> Unit

        PagedFeed.Phase.Failed -> DearbyListCard(title) {
            LoadFailureRow(
                state.error,
                R.string.organization_children_load_failed,
                onRetry = { feed.refresh() },
            )
        }

        PagedFeed.Phase.Loaded -> if (state.items.isNotEmpty()) {
            DearbyListCard(title) {
                state.items.forEachIndexed { index, child ->
                    if (index > 0) RowDivider()
                    OrganizationRow(child, onClick = { onOpenOrganization(child.id) })
                }
                MoreFooter(state, R.string.more_children, feed::loadMore)
            }
        }
    }
}

// 행 사이 구분선: 썸네일 아래에서 시작한다(카드 안쪽 여백 + 64 + 12)
@Composable
private fun RowDivider() {
    HorizontalDivider(
        Modifier.padding(start = DearbySpacing.cardInset + 76.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}
