package io.wid.dearby.views.userprofile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.block.BlockStore
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.profile.ui.ProfileSummary
import io.wid.dearby.features.block.BlockMenuItems
import io.wid.dearby.features.block.Person
import io.wid.dearby.features.block.rememberBlockPrompt
import io.wid.dearby.shared.lib.dearbyWebUrl
import io.wid.dearby.shared.lib.shareLink
import io.wid.dearby.shared.ui.DearbyDropdownMenu
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import kotlinx.coroutines.launch

/**
 * 다른 사람 프로필(시안 ㉗-i 교환 전, 웹 /users/{핸들}): 주인이 공개로 켠 항목만 보인다. 로그인 없이도 열 수 있는 경로라
 * Bearer를 붙이지 않는다. 로그인했고 내 프로필이 아니면 앱 막대 메뉴에 차단하기(확인 뒤) · 차단 풀기가 있다.
 * 이 화면으로 들어오는 곳(명함 교환 링크 등)은 뒤 이슈가 만든다. 불러오기는 [UserProfileViewModel]이 맡고 이 진입 Composable만 닿는다
 */
@Composable
fun UserProfileScreen(
    handle: String,
    profiles: ProfileApi,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** 로그인했고 내 프로필이 아니면 앱 막대 메뉴에 차단하기 · 차단 풀기를 둔다. 아니면 null */
    blocks: BlockStore? = null,
) {
    val model = viewModel { UserProfileViewModel(handle, profiles) }
    val state by model.uiState.collectAsState()
    UserProfileContent(
        state = state,
        blocks = blocks,
        onRetry = model::retry,
        onBack = onBack,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UserProfileContent(
    state: UserProfileUiState,
    blocks: BlockStore?,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }
    val blockPrompt = blocks?.let { rememberBlockPrompt(it, showMessage) }
    var menuOpen by remember { mutableStateOf(false) }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.profile_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    val found = state as? UserProfileUiState.Found
                    if (found != null && found.profile.handle.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                context.shareLink(
                                    found.profile.name,
                                    dearbyWebUrl("/users/${found.profile.handle}"),
                                )
                            },
                        ) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.share),
                            )
                        }
                    }
                    if (blockPrompt != null && found != null) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = stringResource(R.string.profile_more),
                                )
                            }
                            DearbyDropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
                                BlockMenuItems(
                                    blockPrompt,
                                    Person(found.profile.handle, found.profile.name),
                                    onDismissMenu = { menuOpen = false },
                                )
                            }
                        }
                    }
                },
            )
        },
        snackbarHost = { DearbySnackbarHost(snackbar) },
    ) { padding ->
        when (state) {
            UserProfileUiState.Loading -> Box(
                Modifier.fillMaxSize().padding(padding),
                Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            is UserProfileUiState.Found -> Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                    .padding(horizontal = DearbySpacing.gutter, vertical = 24.dp),
            ) {
                ProfileSummary(state.profile, showMessage = showMessage)
            }

            UserProfileUiState.NotFound -> DearbyEmptyState(
                icon = Icons.Outlined.Search,
                title = stringResource(R.string.profile_not_found),
                modifier = Modifier.fillMaxSize().padding(padding),
            )

            UserProfileUiState.Failed -> DearbyEmptyState(
                icon = Icons.Outlined.AccountCircle,
                title = stringResource(R.string.profile_load_failed),
                modifier = Modifier.fillMaxSize().padding(padding),
                actionLabel = stringResource(R.string.retry),
                onAction = onRetry,
            )
        }
    }
}
