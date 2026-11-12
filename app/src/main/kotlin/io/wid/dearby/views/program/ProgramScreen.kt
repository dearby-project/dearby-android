package io.wid.dearby.views.program

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityApi
import io.wid.dearby.entities.program.ProgramApi
import io.wid.dearby.shared.lib.dearbyWebUrl
import io.wid.dearby.shared.lib.displayHost
import io.wid.dearby.shared.lib.openExternal
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.lib.shareLink
import io.wid.dearby.shared.lib.webUrlOrNull
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.loadstate.messageRes
import kotlinx.coroutines.launch

/**
 * 프로그램 화면(시안 ⑤ ⑥): 머리(배너 · 로고 · 이름 · 조직 줄 · 종류 · 태그 · 개수) → 활동 세 묶음 → 공식 사이트.
 * `GET /v1/programs/{id}`와 `GET /v1/activities?programId=`를 로그인 없이 병렬로 받는다. 없는 프로그램(404)은 글 하나만 둔다.
 * 아래로 당겨 다시 받고, 오른쪽 위 공유는 웹 주소를 보낸다. 탭 막대는 숨는 안쪽 화면이다. 불러오기는 [ProgramViewModel]이 맡는다
 */
@Composable
fun ProgramScreen(
    programId: String,
    programs: ProgramApi,
    activities: ActivityApi,
    onBack: () -> Unit,
    onOpenOrganization: (String) -> Unit,
    onOpenActivity: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = viewModel(key = programId) { ProgramViewModel(programId, programs, activities) }
    val state by model.uiState.collectAsState()
    ProgramContent(
        programId = programId,
        state = state,
        onBack = onBack,
        onRefresh = model::refresh,
        onRetryHead = model::retryHead,
        onRetryActivities = model::retryActivities,
        onMoreActivities = model::loadMoreActivities,
        onRetryMoreActivities = model::retryLoadMoreActivities,
        onOpenOrganization = onOpenOrganization,
        onOpenActivity = onOpenActivity,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgramContent(
    programId: String,
    state: ProgramUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetryHead: () -> Unit,
    onRetryActivities: () -> Unit,
    onMoreActivities: () -> Unit,
    onRetryMoreActivities: () -> Unit,
    onOpenOrganization: (String) -> Unit,
    onOpenActivity: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val shareFailed = stringResource(R.string.share_failed)
    val openFailed = stringResource(R.string.link_open_failed)
    val notify: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }
    val head = state.head
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.program_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    if (head is ProgramHead.Loaded) {
                        IconButton(
                            onClick = {
                                if (!context.shareLink(dearbyWebUrl("/programs/$programId"))) {
                                    notify(shareFailed)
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
                ProgramHead.Loading -> {
                    val loading = stringResource(R.string.loading)
                    Box(
                        Modifier.fillMaxSize().semantics { contentDescription = loading },
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }

                ProgramHead.NotFound -> DearbyEmptyState(
                    icon = Icons.Outlined.Search,
                    title = stringResource(R.string.program_not_found),
                    modifier = Modifier.fillMaxSize(),
                )

                is ProgramHead.Failed -> DearbyEmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = stringResource(head.failure.messageRes(R.string.program_load_failed)),
                    modifier = Modifier.fillMaxSize(),
                    actionLabel = stringResource(R.string.retry),
                    onAction = onRetryHead,
                )

                is ProgramHead.Loaded -> PullToRefreshBox(
                    isRefreshing = state.refreshing,
                    onRefresh = onRefresh,
                ) {
                    val now by rememberNow()
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ProgramHeadView(head.program, onOpenOrganization)
                        ProgramActivityGroups(
                            state = state.activities,
                            today = seoulToday(now),
                            onOpenActivity = onOpenActivity,
                            onRetry = onRetryActivities,
                            onMore = onMoreActivities,
                            onRetryMore = onRetryMoreActivities,
                        )
                        webUrlOrNull(head.program.websiteUrl)?.let { url ->
                            OfficialSiteCard(
                                url,
                                onOpen = { if (!context.openExternal(url)) notify(openFailed) },
                            )
                        }
                    }
                }
            }
        }
    }
}

// 공식 사이트 줄(시안 `link`): 이름 옆에 도메인. 누르면 바깥 브라우저로 연다
@Composable
private fun OfficialSiteCard(url: String, onOpen: () -> Unit) {
    DearbyCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(
                    onClickLabel = stringResource(R.string.project_open_link),
                    role = Role.Button,
                    onClick = onOpen,
                )
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.program_official_site),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            displayHost(url)?.let {
                Text(
                    it,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                painterResource(R.drawable.ic_arrow_outward),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
