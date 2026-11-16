package io.wid.dearby.views.cards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.BuildConfig
import io.wid.dearby.R
import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.entities.card.ClaimNotice
import io.wid.dearby.entities.card.ui.CardPickerSheet
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.features.cardexchange.KeepScreenBright
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyChoice
import io.wid.dearby.shared.ui.DearbyChoiceSheet
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySegmented
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.rememberNow
import kotlinx.coroutines.flow.first

internal enum class CardsMode(val label: Int) {
    Mine(R.string.cards_mode_mine),
    Scan(R.string.cards_mode_scan),
}

/**
 * 명함 탭(계약 "QR 교환" · 시안 Qr): 탭을 열면 내 QR이 먼저 나오고 그 아래에 받은 명함(연락처함)이 이어진다.
 * 맨 위 분할 전환으로 "내 QR"과 "찍기"를 한 화면에서 바꾼다. 코드는 이 탭이 보이고 "내 QR"일 때에만 만들고, 그동안 화면 밝기를 올린다.
 * 로그아웃 상태면 로그인, 프로필이 없으면 프로필 만들기, 불러오지 못했으면 다시 시도를 보인다(내 프로필 탭과 같다).
 * 앱 막대 오른쪽 단추가 내 명함 관리를 연다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardsScreen(
    cards: CardApi,
    myActivities: MyActivityApi,
    signedIn: Boolean,
    canSignIn: Boolean,
    profile: MyProfileState,
    onSignIn: () -> Unit,
    onCreateProfile: () -> Unit,
    onRetryProfile: () -> Unit,
    onOpenReceived: (id: String, justReceived: Boolean) -> Unit,
    onOpenMyCards: () -> Unit,
    modifier: Modifier = Modifier,
    /** 명함 QR 링크(`https://<웹 주소>/x#<코드>`)로 앱이 열려 받은 코드. 바로 받고 [onIncomingCodeHandled]로 비운다 */
    incomingCode: String? = null,
    onIncomingCodeHandled: () -> Unit = {},
    /** 웹에서 받아 둔 명함 옮기기의 진행과 결과. 토스트로 알리고 [onClaimNoticeShown]으로 비운다 */
    claimNotice: ClaimNotice? = null,
    onClaimNoticeShown: () -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }
    val mine = (profile as? MyProfileState.Loaded)?.profile?.takeIf { signedIn }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    DearbyScreenTitle(
                        stringResource(R.string.tab_cards),
                        Modifier.padding(start = DearbySpacing.titleInset),
                    )
                },
                actions = {
                    if (mine != null) {
                        IconButton(onClick = onOpenMyCards) {
                            Icon(
                                Icons.Outlined.Style,
                                contentDescription = stringResource(R.string.cards_manage),
                            )
                        }
                    }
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
                // 쓸 수 있는 제공자가 없으면 버튼만 빈 시트를 열지 않게 숨긴다
                if (canSignIn) {
                    DearbyButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.sign_in))
                    }
                }
            }

            mine != null -> CardsContent(
                profile = mine,
                model = viewModel {
                    CardsViewModel(cards, myActivities, BuildConfig.DEARBY_WEB_ORIGIN)
                },
                snackbar = snackbar,
                onOpenReceived = onOpenReceived,
                onOpenMyCards = onOpenMyCards,
                incomingCode = incomingCode,
                onIncomingCodeHandled = onIncomingCodeHandled,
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
private fun CardsContent(
    profile: MyProfile,
    model: CardsViewModel,
    snackbar: SnackbarHostState,
    onOpenReceived: (id: String, justReceived: Boolean) -> Unit,
    onOpenMyCards: () -> Unit,
    incomingCode: String?,
    onIncomingCodeHandled: () -> Unit,
    claimNotice: ClaimNotice?,
    onClaimNoticeShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val qr by model.qr.collectAsState()
    val scan by model.scan.collectAsState()
    val received by model.received.collectAsState()
    val now = rememberNow()
    var mode by rememberSaveable { mutableStateOf(CardsMode.Mine) }
    var pickingCard by rememberSaveable { mutableStateOf(false) }
    var pickingPlace by rememberSaveable { mutableStateOf(false) }
    // 이 탭이 지금 보이는가(다른 탭 · 안쪽 화면 · 앱이 뒤로 가면 false)
    var showing by remember { mutableStateOf(false) }

    // 탭에 올 때마다 받은 명함과 내 명함 목록을 다시 받는다(상세에서 뺐거나 명함 관리에서 바꿨을 수 있다)
    LifecycleResumeEffect(model) {
        showing = true
        model.setResumed(true)
        model.loadReceived()
        model.reloadCards()
        onPauseOrDispose {
            showing = false
            model.setResumed(false)
        }
    }
    // 코드는 탭이 보이고 "내 QR"일 때에만 만든다. 가려지면 안 쓴 코드를 끈다
    LifecycleResumeEffect(model, mode) {
        if (mode == CardsMode.Mine) model.show()
        onPauseOrDispose { model.hide() }
    }
    KeepScreenBright(active = showing && mode == CardsMode.Mine)

    // 기기 카메라로 찍은 QR 링크로 들어왔으면 앱에서 찍은 것과 같이 바로 받는다
    LaunchedEffect(incomingCode) {
        if (incomingCode != null) {
            model.receiveCode(incomingCode)
            onIncomingCodeHandled()
        }
    }

    val foreign = stringResource(R.string.scan_foreign)
    LaunchedEffect(scan.foreign) {
        if (scan.foreign) {
            model.foreignShown()
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(foreign)
        }
    }
    // 받지 못했으면 카메라 아래 글과 함께 토스트로도 한 번 알린다
    val failure = scan.failure?.let { stringResource(it.message()) }
    LaunchedEffect(scan.failureId) {
        if (scan.failureId > 0 && failure != null) {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(failure)
        }
    }
    // 받으면 받은 명함을 연다(그 화면이 "○○님의 명함을 받았어요"를 알린다). 링크로 앱이 다시 앞에 오는 중이면 응답이 화면이
    // 다시 시작되기 전에 올 수 있어 다시 시작된 뒤에 연다(멈춘 화면에서는 이동하지 않는다)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    scan.exchanged?.let { card ->
        LaunchedEffect(card.id) {
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
            model.exchangedHandled()
            mode = CardsMode.Mine
            onOpenReceived(card.id, true)
        }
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
        if (notice != ClaimNotice.Moving) model.loadReceived()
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

    LazyColumn(
        modifier,
        contentPadding = PaddingValues(
            start = DearbySpacing.gutter,
            top = 8.dp,
            end = DearbySpacing.gutter,
            bottom = 24.dp,
        ),
    ) {
        item(key = "mode") { ModeTabs(mode) { mode = it } }
        qr.redeemed?.let { redeemed ->
            item(key = "redeemed") {
                RedeemedCard(
                    redeemed = redeemed,
                    onOpen = { onOpenReceived(it, false) },
                    onRevoke = model::revokeRedeemed,
                    onDismiss = model::dismissRedeemed,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
        when (mode) {
            CardsMode.Mine -> item(key = "qr") {
                QrPanel(
                    profile = profile,
                    state = qr,
                    onPickCard = { pickingCard = true },
                    onPickPlace = { pickingPlace = true },
                    onRefresh = model::refresh,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }

            CardsMode.Scan -> item(key = "scan") {
                ScanPanel(
                    // 받는 요청이 가는 동안은 읽지 않는다
                    scanning = showing && !scan.receiving,
                    receiving = scan.receiving,
                    failure = scan.failure,
                    onScanned = model::onScanned,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
        item(key = "received-title") {
            DearbyGroupHeader(stringResource(R.string.cards_received_title))
        }
        item(key = "received") {
            ReceivedList(
                state = received,
                now = now.value,
                onOpen = { onOpenReceived(it, false) },
                onRetry = { model.loadReceived() },
            )
        }
    }

    if (pickingCard) {
        CardPickerSheet(
            cards = qr.cards,
            selectedId = qr.card?.id,
            title = stringResource(R.string.cards_pick_title),
            description = stringResource(R.string.cards_pick_description),
            onSelect = {
                model.selectCard(it)
                pickingCard = false
            },
            onManage = {
                pickingCard = false
                onOpenMyCards()
            },
            onDismiss = { pickingCard = false },
        )
    }
    if (pickingPlace) {
        DearbyChoiceSheet(
            title = stringResource(R.string.cards_place_title),
            choices = listOf(
                DearbyChoice<String?>(
                    null,
                    stringResource(R.string.cards_place_without),
                    stringResource(R.string.cards_place_without_detail),
                ),
            ) + qr.places.map { DearbyChoice<String?>(it.activityId, it.title) },
            selected = qr.place?.activityId,
            onSelect = { id ->
                model.selectPlace(qr.places.find { it.activityId == id })
                pickingPlace = false
            },
            onDismiss = { pickingPlace = false },
            description = stringResource(R.string.cards_place_description),
        )
    }
}

// 분할 전환(내 프로필 탭과 같은 부품): 내 QR | 찍기
@Composable
private fun ModeTabs(selected: CardsMode, onSelect: (CardsMode) -> Unit) {
    DearbySegmented(
        options = CardsMode.entries,
        selected = selected,
        onSelect = onSelect,
        label = { stringResource(it.label) },
    )
}
