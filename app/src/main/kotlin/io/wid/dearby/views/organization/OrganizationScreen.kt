package io.wid.dearby.views.organization

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.organization.OrganizationSummary
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramApi
import io.wid.dearby.shared.lib.PagedFeed
import io.wid.dearby.shared.lib.dearbyWebUrl
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.lib.shareLink
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyListCard
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.ActivityRowPlaceholder
import io.wid.dearby.widgets.loadstate.LoadFailureRow
import io.wid.dearby.widgets.loadstate.MoreFooter
import io.wid.dearby.widgets.loadstate.messageRes
import io.wid.dearby.widgets.organizationlist.OrganizationRow
import io.wid.dearby.widgets.programlist.ProgramRow
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val PLACEHOLDER_ROWS = 3

/**
 * 조직 화면(시안 ⑦): 머리(배너 · 로고 · 이름 · 경로 줄 · 지역 · 개수) → 프로그램 → 하위 조직.
 * `GET /v1/organizations/{id}`와 그 `/programs`(최근 활동 순) · `/children`을 로그인 없이 병렬로 받고, 두 목록은 20개씩 이어 받는다.
 * 프로그램이나 하위 조직이 없으면 그 묶음은 안내할 동작이 없어 그리지 않는다(시안의 "하위 조직이 없어요" 줄도 같다).
 * 없는 조직(404)은 글 하나만 둔다. 아래로 당겨 다시 받고, 오른쪽 위 공유는 웹 주소를 보낸다. 불러오기는 [OrganizationViewModel]이 맡는다
 */
@Composable
fun OrganizationScreen(
    organizationId: String,
    organizations: OrganizationApi,
    programs: ProgramApi,
    onBack: () -> Unit,
    onOpenOrganization: (String) -> Unit,
    onOpenProgram: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = viewModel(key = organizationId) {
        OrganizationViewModel(organizationId, organizations, programs)
    }
    val state by model.uiState.collectAsState()
    OrganizationContent(
        organizationId = organizationId,
        state = state,
        model = model,
        onBack = onBack,
        onOpenOrganization = onOpenOrganization,
        onOpenProgram = onOpenProgram,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrganizationContent(
    organizationId: String,
    state: OrganizationUiState,
    model: OrganizationViewModel,
    onBack: () -> Unit,
    onOpenOrganization: (String) -> Unit,
    onOpenProgram: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val shareFailed = stringResource(R.string.share_failed)
    val head = state.head
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.organization_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    if (head is OrganizationHead.Loaded) {
                        IconButton(
                            onClick = {
                                if (!context.shareLink(
                                        dearbyWebUrl("/organizations/$organizationId"),
                                    )
                                ) {
                                    scope.launch {
                                        snackbar.currentSnackbarData?.dismiss()
                                        snackbar.showSnackbar(shareFailed)
                                    }
                                }
                            },
                        ) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.share),
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        // 안전 영역은 바깥 DearbyApp이 비웠다(안쪽 Scaffold가 다시 더하지 않게)
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (head) {
                OrganizationHead.Loading -> {
                    val loading = stringResource(R.string.loading)
                    Box(
                        Modifier.fillMaxSize().semantics { contentDescription = loading },
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }

                OrganizationHead.NotFound -> DearbyEmptyState(
                    icon = Icons.Outlined.Search,
                    title = stringResource(R.string.organization_not_found),
                    modifier = Modifier.fillMaxSize(),
                )

                is OrganizationHead.Failed -> DearbyEmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = stringResource(
                        head.failure.messageRes(R.string.organization_load_failed),
                    ),
                    modifier = Modifier.fillMaxSize(),
                    actionLabel = stringResource(R.string.retry),
                    onAction = model::retryHead,
                )

                is OrganizationHead.Loaded -> PullToRefreshBox(
                    isRefreshing = state.refreshing,
                    onRefresh = model::refresh,
                ) {
                    val now by rememberNow()
                    val today = seoulToday(now)
                    val programsLoaded = state.programs.phase == PagedFeed.Phase.Loaded
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        OrganizationHeadView(
                            organization = head.organization,
                            programCount = state.programs.totalCount.takeIf { programsLoaded },
                            counts = state.counts,
                            onOpenOrganization = onOpenOrganization,
                        )
                        ProgramsCard(state.programs, today, model, onOpenProgram)
                        ChildrenCard(state.children, model, onOpenOrganization)
                    }
                }
            }
        }
    }
}

// 프로그램 묶음: 받는 동안은 자리 표시 행, 실패하면 다시 시도, 비었으면 그리지 않는다
@Composable
private fun ProgramsCard(
    feed: PagedFeed.State<Program>,
    today: LocalDate,
    model: OrganizationViewModel,
    onOpenProgram: (String) -> Unit,
) {
    val title = stringResource(R.string.organization_section_programs)
    when (feed.phase) {
        PagedFeed.Phase.Loading -> DearbyListCard(title) {
            repeat(PLACEHOLDER_ROWS) { ActivityRowPlaceholder(announcesLoading = it == 0) }
        }

        PagedFeed.Phase.Failed -> DearbyListCard(title) {
            LoadFailureRow(
                feed.error,
                R.string.organization_programs_load_failed,
                model::retryPrograms,
            )
        }

        PagedFeed.Phase.Loaded -> if (feed.items.isNotEmpty()) {
            DearbyListCard(title) {
                feed.items.forEachIndexed { index, program ->
                    if (index > 0) RowDivider()
                    ProgramRow(program, today, onClick = { onOpenProgram(program.id) })
                }
                MoreFooter(
                    feed,
                    R.string.more_programs,
                    model::loadMorePrograms,
                    model::retryLoadMorePrograms,
                )
            }
        }
    }
}

// 하위 조직 묶음: 받는 동안과 비었을 때는 그리지 않고, 실패하면 다시 시도
@Composable
private fun ChildrenCard(
    feed: PagedFeed.State<OrganizationSummary>,
    model: OrganizationViewModel,
    onOpenOrganization: (String) -> Unit,
) {
    val title = stringResource(R.string.organization_section_children)
    when (feed.phase) {
        PagedFeed.Phase.Loading -> Unit

        PagedFeed.Phase.Failed -> DearbyListCard(title) {
            LoadFailureRow(
                feed.error,
                R.string.organization_children_load_failed,
                model::retryChildren,
            )
        }

        PagedFeed.Phase.Loaded -> if (feed.items.isNotEmpty()) {
            DearbyListCard(title) {
                feed.items.forEachIndexed { index, child ->
                    if (index > 0) RowDivider()
                    OrganizationRow(child, onClick = { onOpenOrganization(child.id) })
                }
                MoreFooter(
                    feed,
                    R.string.more_children,
                    model::loadMoreChildren,
                    model::retryLoadMoreChildren,
                )
            }
        }
    }
}

// 행 사이 구분선: 썸네일 아래에서 시작한다(16 + 64 + 12)
@Composable
private fun RowDivider() {
    HorizontalDivider(
        Modifier.padding(start = 92.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}
