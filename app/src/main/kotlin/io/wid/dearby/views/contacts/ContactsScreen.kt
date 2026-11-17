package io.wid.dearby.views.contacts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.entities.card.ClaimNotice
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.LocalTabBarInset
import io.wid.dearby.shared.ui.rememberNow

/**
 * 연락처 탭(계약 02 "QR 교환": 받은 명함은 연락처 탭에 모인다): 찾기 칸(닉네임 · 실명 · 소속) 아래 받은 명함 목록.
 * 줄을 누르면 이 탭 위에 받은 명함 상세가 열린다. 로그아웃이면 로그인, 프로필이 없으면 프로필 만들기, 불러오지 못했으면 다시 시도
 * (QR 탭과 같다). 웹에서 받아 둔 명함을 옮기는 동안과 뒤의 알림도 여기서 보인다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    cards: CardApi,
    signedIn: Boolean,
    canSignIn: Boolean,
    profile: MyProfileState,
    onSignIn: () -> Unit,
    onCreateProfile: () -> Unit,
    onRetryProfile: () -> Unit,
    onOpenReceived: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** 웹에서 받아 둔 명함 옮기기의 진행과 결과. 토스트로 알리고 [onClaimNoticeShown]으로 비운다 */
    claimNotice: ClaimNotice? = null,
    onClaimNoticeShown: () -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }
    val ready = signedIn && profile is MyProfileState.Loaded
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    DearbyScreenTitle(
                        stringResource(R.string.tab_contacts),
                        Modifier.padding(start = DearbySpacing.titleInset),
                    )
                },
            )
        },
        snackbarHost = { DearbySnackbarHost(snackbar) },
        // 안전 영역은 바깥 DearbyApp이 비웠다(안쪽 Scaffold가 다시 더하지 않게)
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        val fill = Modifier.fillMaxSize().padding(padding)
        when {
            !signedIn -> Box(fill.padding(DearbySpacing.gutter)) {
                if (canSignIn) {
                    DearbyButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.sign_in))
                    }
                }
            }

            ready -> ContactsContent(
                model = viewModel { ContactsViewModel(cards) },
                snackbar = snackbar,
                onOpenReceived = onOpenReceived,
                claimNotice = claimNotice,
                onClaimNoticeShown = onClaimNoticeShown,
                modifier = fill,
            )

            profile == MyProfileState.Missing -> DearbyEmptyState(
                icon = Icons.Outlined.AccountCircle,
                title = stringResource(R.string.profile_none),
                modifier = fill,
                description = stringResource(R.string.cards_profile_needed),
                actionLabel = stringResource(R.string.create_profile),
                onAction = onCreateProfile,
            )

            profile == MyProfileState.Failed -> DearbyEmptyState(
                icon = Icons.Outlined.AccountCircle,
                title = stringResource(R.string.profile_load_failed),
                modifier = fill,
                actionLabel = stringResource(R.string.retry),
                onAction = onRetryProfile,
            )

            else -> Box(fill, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
    }
}

@Composable
private fun ContactsContent(
    model: ContactsViewModel,
    snackbar: SnackbarHostState,
    onOpenReceived: (String) -> Unit,
    claimNotice: ClaimNotice?,
    onClaimNoticeShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val received by model.received.collectAsState()
    val now = rememberNow()
    var query by rememberSaveable { mutableStateOf("") }

    // 탭에 올 때마다 다시 받는다(상세에서 뺐거나 QR로 새로 받았을 수 있다)
    LifecycleResumeEffect(model) {
        model.load()
        onPauseOrDispose {}
    }

    // 웹에서 받아 둔 명함 옮기기: 옮기는 동안은 끝날 때까지, 실패는 읽을 수 있게 오래 둔다. 끝나면 받은 명함을 다시 읽는다.
    // 받은 알림은 이 화면이 맡아(부른 쪽은 비운다) 토스트가 다 보일 때까지 쥔다
    var claim by remember { mutableStateOf<ClaimNotice?>(null) }
    LaunchedEffect(claimNotice) {
        if (claimNotice != null) {
            claim = claimNotice
            onClaimNoticeShown()
        }
    }
    val claimText = when (val notice = claim) {
        null -> null
        ClaimNotice.Moving -> stringResource(R.string.claim_moving)
        is ClaimNotice.Moved -> stringResource(R.string.claim_moved, notice.count)
        ClaimNotice.Failed -> stringResource(R.string.claim_failed)
    }
    LaunchedEffect(claim) {
        val notice = claim ?: return@LaunchedEffect
        if (notice != ClaimNotice.Moving) model.load()
        // 옮긴 명함이 거르기에 가리지 않게 찾는 글을 비운다
        if (notice is ClaimNotice.Moved) query = ""
        snackbar.currentSnackbarData?.dismiss()
        // 0장이면 토스트 없이 목록만 새로 읽는다
        if (claimText == null || (notice is ClaimNotice.Moved && notice.count == 0)) {
            return@LaunchedEffect
        }
        snackbar.showSnackbar(
            claimText,
            duration = when (notice) {
                ClaimNotice.Moving -> SnackbarDuration.Indefinite
                ClaimNotice.Failed -> SnackbarDuration.Long
                is ClaimNotice.Moved -> SnackbarDuration.Short
            },
        )
    }

    val shown = received.items.matching(query)
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(
            start = DearbySpacing.gutter,
            top = 8.dp,
            end = DearbySpacing.gutter,
            bottom = 24.dp + LocalTabBarInset.current,
        ),
    ) {
        // 받은 명함이 하나도 없으면 찾을 것이 없어 칸을 두지 않는다
        if (received.items.isNotEmpty() || query.isNotEmpty()) {
            item(key = "search") {
                DearbyTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    placeholder = { Text(stringResource(R.string.contacts_search)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    Icons.Filled.Clear,
                                    contentDescription = stringResource(
                                        R.string.contacts_search_clear,
                                    ),
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                )
            }
        }
        item(key = "received") {
            if (query.isNotBlank() && received.items.isNotEmpty() && shown.isEmpty()) {
                Text(
                    stringResource(R.string.contacts_search_empty, query.trim()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                )
            } else {
                ReceivedList(
                    state = received.copy(items = shown),
                    now = now.value,
                    onOpen = onOpenReceived,
                    onRetry = model::load,
                )
            }
        }
    }
}
