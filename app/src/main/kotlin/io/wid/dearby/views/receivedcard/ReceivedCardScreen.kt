package io.wid.dearby.views.receivedcard

import android.content.ClipData
import android.os.Build
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.block.BlockStore
import io.wid.dearby.entities.card.CARD_MEMO_LIMIT
import io.wid.dearby.entities.card.CardActivityEntry
import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.entities.card.ReceivedCard
import io.wid.dearby.entities.card.ReceivedProfile
import io.wid.dearby.entities.card.metDateText
import io.wid.dearby.entities.card.title
import io.wid.dearby.entities.card.ui.CardPickerSheet
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.myactivity.MyActivityLabels
import io.wid.dearby.entities.pastrecord.PastRecordLabels
import io.wid.dearby.entities.profile.EmploymentStatus
import io.wid.dearby.entities.profile.LineKind
import io.wid.dearby.entities.profile.LinkGroup
import io.wid.dearby.entities.profile.chainPrefix
import io.wid.dearby.entities.profile.contactLines
import io.wid.dearby.entities.profile.detail
import io.wid.dearby.entities.profile.linkGroups
import io.wid.dearby.entities.profile.seekingLabel
import io.wid.dearby.entities.profile.ui.Avatar
import io.wid.dearby.entities.profile.ui.logo
import io.wid.dearby.entities.project.period
import io.wid.dearby.features.block.BlockMenuItems
import io.wid.dearby.features.block.Person
import io.wid.dearby.features.block.rememberBlockPrompt
import io.wid.dearby.shared.lib.DetailState
import io.wid.dearby.shared.lib.openExternal
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyChoice
import io.wid.dearby.shared.ui.DearbyChoiceSheet
import io.wid.dearby.shared.ui.DearbyDropdownMenu
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.isDearbyDark
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.loadstate.DetailStatus
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * 받은 명함 상세(계약 "받은 명함에 남는 것"): 머리(사진 · 닉네임 · 핸들 · 받은 실명) → 줄 명함(나도 명함 주기 · 건넨 명함 바꾸기 ·
 * 거두기) → 만난 곳(날짜 · 활동, 바꾸기) →
 * 건네받은 항목(소개 · 연락처 · SNS와 링크 · 직업 · 활동 · 프로젝트) → 본인만 보는 메모(300자).
 * 메신저 · SNS · 링크는 한 번 눌러 열고, 전화 · 이메일은 누르면 걸기 · 메일 쓰기, 길게 누르면 복사다.
 * 받지 못한 항목은 없는 것처럼 그리지 않는다(빈칸이나 "비공개" 표시를 두지 않는다). 앱 막대의 메뉴로 받은 명함에서 뺀다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivedCardScreen(
    id: String,
    cards: CardApi,
    myActivities: MyActivityApi,
    blocks: BlockStore,
    onBack: () -> Unit,
    onOpenActivity: (String) -> Unit,
    onOpenMyCards: () -> Unit,
    onCreateCard: () -> Unit,
    modifier: Modifier = Modifier,
    /** QR을 찍어 방금 받았다: "○○님의 명함을 받았어요"를 한 번 알린다 */
    justReceived: Boolean = false,
) {
    val model = viewModel(key = id) { ReceivedCardViewModel(id, cards, myActivities) }
    val card by model.card.collectAsState()
    val ui by model.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    var confirmingRemove by rememberSaveable { mutableStateOf(false) }
    var pickingPlace by rememberSaveable { mutableStateOf(false) }
    var pickingCard by rememberSaveable { mutableStateOf(false) }
    var confirmingRevoke by rememberSaveable { mutableStateOf(false) }
    var announced by rememberSaveable { mutableStateOf(false) }
    val name = (card as? DetailState.Loaded)?.value?.profile?.name.orEmpty()
    val showMessage: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    val notice = ui.notice?.let {
        when (it) {
            ReceivedNotice.MemoSaved -> stringResource(R.string.received_memo_saved)

            ReceivedNotice.MemoFailed -> stringResource(R.string.received_memo_failed)

            ReceivedNotice.PlaceFailed -> stringResource(R.string.received_place_failed)

            ReceivedNotice.PlaceNotParticipated ->
                stringResource(R.string.received_place_not_participated)

            ReceivedNotice.RemoveFailed -> stringResource(R.string.received_remove_failed)

            ReceivedNotice.Gave -> stringResource(R.string.received_gave, name)

            ReceivedNotice.GivenChanged -> stringResource(R.string.received_given_changed)

            ReceivedNotice.GivenRevoked -> stringResource(R.string.received_given_revoked)

            ReceivedNotice.GiveFailed -> stringResource(R.string.received_give_failed)

            ReceivedNotice.GiveCardMissing -> stringResource(R.string.received_give_card_missing)

            ReceivedNotice.GiveRateLimited -> stringResource(R.string.received_give_rate_limited)

            ReceivedNotice.GiveBlocked -> stringResource(R.string.give_blocked)

            ReceivedNotice.RevokeFailed -> stringResource(R.string.cards_redeemed_revoke_failed)
        }
    }
    LaunchedEffect(notice) {
        if (notice != null) {
            model.noticeShown()
            showMessage(notice)
        }
    }
    // 차단해도 받은 명함은 그대로 남는다(서버 block.md "내가 차단한 사람에게서 받은 명함은 그대로 보인다")
    val blockPrompt = rememberBlockPrompt(blocks, showMessage)
    LaunchedEffect(ui.removed) { if (ui.removed) onBack() }
    // 찍어서 방금 받았으면 한 번 알린다(돌아와서 다시 그려도 알리지 않는다)
    val justText = stringResource(R.string.received_just, name)
    LaunchedEffect(justReceived, name) {
        if (justReceived && !announced && name.isNotEmpty()) {
            announced = true
            showMessage(justText)
        }
    }
    // 명함 관리에서 돌아오면 내 명함 목록이 달라졌을 수 있다
    LifecycleResumeEffect(model) {
        model.loadMyCards()
        onPauseOrDispose {}
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            Column {
                TopAppBar(
                    title = { DearbyScreenTitle(stringResource(R.string.received_title)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    },
                    actions = {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = stringResource(R.string.received_more),
                                )
                            }
                            DearbyDropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.received_remove)) },
                                    onClick = {
                                        menuOpen = false
                                        confirmingRemove = true
                                    },
                                )
                                (card as? DetailState.Loaded)?.value?.profile?.let { person ->
                                    BlockMenuItems(
                                        blockPrompt,
                                        Person(person.handle, person.name),
                                        onDismissMenu = { menuOpen = false },
                                    )
                                }
                            }
                        }
                    },
                )
                if (ui.busy) {
                    val label = stringResource(R.string.account_busy)
                    LinearProgressIndicator(
                        Modifier.fillMaxWidth().semantics { contentDescription = label },
                    )
                }
            }
        },
        snackbarHost = { DearbySnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        DetailStatus(
            state = card,
            notFound = R.string.received_not_found,
            failed = R.string.received_load_failed,
            onRetry = model::load,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) { loaded ->
            ReceivedCardContent(
                card = loaded,
                memo = ui.memo,
                busy = ui.busy,
                give = GiveState(
                    cardToGive = ui.cardToGive?.name,
                    noCards = ui.myCards?.isEmpty() == true,
                    canChange = (ui.myCards?.size ?: 0) > 1,
                ),
                onGive = model::give,
                onPickCard = { pickingCard = true },
                onRevoke = { confirmingRevoke = true },
                onCreateCard = onCreateCard,
                showMessage = showMessage,
                onMemoChange = model::onMemoChange,
                onSaveMemo = model::saveMemo,
                onChangePlace = {
                    model.loadPlaces()
                    pickingPlace = true
                },
                onOpenActivity = onOpenActivity,
            )
        }
    }

    val loaded = (card as? DetailState.Loaded)?.value
    val places = ui.places
    if (pickingPlace && loaded != null && places != null) {
        // 지금 붙어 있는 활동이 내 목록에 없어도(QR이 남긴 활동) 고른 것으로 보이게 맨 앞에 둔다
        val current = loaded.activity
        val extra = current?.takeIf { met -> places.none { it.activityId == met.id } }
        DearbyChoiceSheet(
            title = stringResource(R.string.cards_place_title),
            choices = listOf(
                DearbyChoice<String?>(null, stringResource(R.string.received_place_none)),
            ) + listOfNotNull(extra?.let { DearbyChoice<String?>(it.id, it.title()) }) +
                places.map { DearbyChoice<String?>(it.activityId, it.title) },
            selected = current?.id,
            onSelect = { activityId ->
                pickingPlace = false
                if (activityId != current?.id) model.setPlace(activityId)
            },
            onDismiss = { pickingPlace = false },
            description = stringResource(R.string.received_place_description),
        )
    }
    val myCards = ui.myCards
    if (pickingCard && loaded != null && myCards != null) {
        CardPickerSheet(
            cards = myCards,
            selectedId = loaded.givenCard?.cardId ?: ui.cardToGive?.id,
            title = stringResource(R.string.received_give_title),
            description = stringResource(R.string.received_give_pick_description),
            onSelect = {
                pickingCard = false
                model.choose(it)
            },
            onManage = {
                pickingCard = false
                onOpenMyCards()
            },
            onDismiss = { pickingCard = false },
        )
    }
    if (confirmingRevoke) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { confirmingRevoke = false },
            title = { Text(stringResource(R.string.cards_revoke_title)) },
            text = { Text(stringResource(R.string.cards_revoke_message, name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingRevoke = false
                    model.revokeGiven()
                }) {
                    Text(
                        stringResource(R.string.cards_redeemed_revoke),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingRevoke = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
    if (confirmingRemove) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { confirmingRemove = false },
            title = { Text(stringResource(R.string.received_remove_title)) },
            text = { Text(stringResource(R.string.received_remove_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingRemove = false
                    model.remove()
                }) {
                    Text(
                        stringResource(R.string.received_remove_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingRemove = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun ReceivedCardContent(
    card: ReceivedCard,
    memo: String,
    busy: Boolean,
    give: GiveState,
    onGive: () -> Unit,
    onPickCard: () -> Unit,
    onRevoke: () -> Unit,
    onCreateCard: () -> Unit,
    showMessage: (String) -> Unit,
    onMemoChange: (String) -> Unit,
    onSaveMemo: () -> Unit,
    onChangePlace: () -> Unit,
    onOpenActivity: (String) -> Unit,
) {
    val profile = card.profile
    val now = rememberNow()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()
            .padding(horizontal = DearbySpacing.gutter).padding(top = 8.dp, bottom = 24.dp),
    ) {
        Head(profile)
        profile.bio?.takeIf(String::isNotBlank)?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 14.dp),
            )
        }

        GiveSection(card, give, busy, onGive, onPickCard, onRevoke, onCreateCard)

        DearbyGroupHeader(stringResource(R.string.cards_place_title))
        DearbyGroup { MetRow(card, now.value, enabled = !busy, onChange = onChangePlace) }

        ContactGroups(profile, showMessage)
        JobGroup(profile)
        ActivityGroup(
            R.string.received_participating,
            profile.participatingActivities,
            onOpenActivity,
        )
        ActivityGroup(R.string.profile_section_past, profile.pastActivities, onOpenActivity)
        if (profile.projects.isNotEmpty()) {
            DearbyGroupHeader(stringResource(R.string.projects_title))
            DearbyGroup {
                profile.projects.forEachIndexed { index, project ->
                    if (index > 0) DearbyGroupDivider()
                    InfoRow(project.name, period(project.from, project.to))
                }
            }
        }

        DearbyGroupHeader(stringResource(R.string.received_memo))
        DearbyTextField(
            value = memo,
            onValueChange = onMemoChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
            // 이름표는 짧게 둔다(큰 글자에서 두 줄이 되면 위 머리글과 겹친다). 안내는 빈 칸일 때만 보인다
            label = { Text(stringResource(R.string.received_memo_private)) },
            placeholder = { Text(stringResource(R.string.received_memo_label)) },
            supportingText = {
                Text(
                    stringResource(
                        R.string.received_memo_count,
                        memo.codePointCount(0, memo.length),
                        CARD_MEMO_LIMIT,
                    ),
                )
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        DearbyOutlineButton(
            onClick = onSaveMemo,
            enabled = !busy && memo.trim() != card.memo.orEmpty(),
            modifier = Modifier.align(Alignment.End).padding(top = 8.dp),
        ) {
            Text(stringResource(R.string.received_memo_save))
        }
    }
}

/** 줄 명함 묶음에 필요한 내 쪽 값. [cardToGive]는 나갈 명함의 이름(모르면 null) */
private data class GiveState(val cardToGive: String?, val noCards: Boolean, val canChange: Boolean)

/**
 * 나도 명함 주기(계약 "QR 교환"): QR을 찍어 받기만 한 상대에게 내 명함을 건넨다. 받은 직후가 아니어도 늘 있다.
 * 건네기 전에는 나갈 명함의 이름 · `바꾸기`와 채움 버튼, 건넨 뒤에는 `○○ 명함을 줬어요`와 `바꾸기` · `거두기`다.
 * `바꾸기`는 명함이 여러 장일 때만, 명함이 한 장도 없으면 만들기로 안내한다
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GiveSection(
    card: ReceivedCard,
    give: GiveState,
    busy: Boolean,
    onGive: () -> Unit,
    onPickCard: () -> Unit,
    onRevoke: () -> Unit,
    onCreateCard: () -> Unit,
) {
    val given = card.givenCard
    if (given == null) {
        DearbyGroupHeader(stringResource(R.string.received_give_title))
    }
    DearbyCard(Modifier.fillMaxWidth().padding(top = if (given == null) 0.dp else 20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(
                start = DearbySpacing.cardInset,
                end = DearbySpacing.cardInset - 8.dp,
                top = 10.dp,
                bottom = 14.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when {
                given != null -> {
                    Row(
                        Modifier.heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = TealFill,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            given.cardName?.let { stringResource(R.string.received_given, it) }
                                ?: stringResource(R.string.received_given_unknown),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    // 큰 글자에서 두 단추가 한 줄에 들어가지 않으면 다음 줄로 넘긴다
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (give.canChange) {
                            val label = stringResource(R.string.received_given_change_label)
                            DearbyMintButton(
                                onClick = onPickCard,
                                enabled = !busy,
                                modifier = Modifier.semantics { contentDescription = label },
                            ) { Text(stringResource(R.string.received_give_change)) }
                        }
                        DearbyMintButton(onClick = onRevoke, enabled = !busy, mint = false) {
                            Text(stringResource(R.string.cards_redeemed_revoke))
                        }
                    }
                }

                give.noCards -> {
                    Text(
                        stringResource(R.string.received_give_none, card.profile.name),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    DearbyButton(
                        onClick = onCreateCard,
                        modifier = Modifier.fillMaxWidth().padding(end = 8.dp, top = 4.dp),
                    ) { Text(stringResource(R.string.received_give_create)) }
                }

                else -> {
                    Row(
                        Modifier.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            give.cardToGive?.let { stringResource(R.string.received_give_card, it) }
                                ?: stringResource(R.string.received_give_card_unknown),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (give.canChange) {
                            val label = stringResource(R.string.received_give_change_label)
                            DearbyMintButton(
                                onClick = onPickCard,
                                enabled = !busy,
                                modifier = Modifier.semantics { contentDescription = label },
                            ) { Text(stringResource(R.string.received_give_change)) }
                        }
                    }
                    DearbyButton(
                        onClick = onGive,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                    ) { Text(stringResource(R.string.received_give)) }
                }
            }
        }
    }
}

// 머리: 프로필 머리(ProfileSummary)와 같은 배치. 실명은 명함에 담겼을 때만 온다
@Composable
private fun Head(profile: ReceivedProfile) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Avatar(profile.name, imageUrl = profile.imageUrl)
        Column(Modifier.padding(start = 16.dp)) {
            Text(
                profile.name,
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "@${profile.handle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
            profile.realName?.takeIf(String::isNotBlank)?.let {
                Text(
                    stringResource(R.string.received_real_name, it),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

// 만난 곳: 처음 교환한 날짜와 활동. 활동 밖에서 교환했으면 날짜만 있고 내가 참가한 활동을 붙일 수 있다
@Composable
private fun MetRow(card: ReceivedCard, now: Instant, enabled: Boolean, onChange: () -> Unit) {
    val activity = card.activity
    ListItem(
        headlineContent = {
            Text(
                activity?.title() ?: stringResource(R.string.received_place_empty),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        overlineContent = metDateText(card.metAt, now)?.let { { Text(it) } },
        trailingContent = {
            TextButton(onClick = onChange, enabled = enabled) {
                Text(
                    stringResource(
                        if (activity == null) {
                            R.string.received_place_attach
                        } else {
                            R.string.cards_place_change
                        },
                    ),
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

// 연락처(전화 · 이메일 · 메신저)와 SNS · 링크. 묶음과 순서는 프로필 머리와 같다(ProfileLinks)
@Composable
private fun ContactGroups(profile: ReceivedProfile, showMessage: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copied = stringResource(R.string.copied)
    val openFailed = stringResource(R.string.link_open_failed)
    val dark = isDearbyDark()
    val open: (
        String,
    ) -> Unit = { href -> if (!context.openExternal(href)) showMessage(openFailed) }
    val lines = profile.contactLines()
    val groups = profile.linkGroups()
    val messengers = groups.firstOrNull { it.first == LinkGroup.Contact }?.second.orEmpty()
    val sns = groups.firstOrNull { it.first == LinkGroup.Sns }?.second.orEmpty()

    if (lines.isNotEmpty() || messengers.isNotEmpty()) {
        DearbyGroupHeader(stringResource(R.string.profile_group_contact))
        DearbyGroup {
            var first = true
            lines.forEach { line ->
                if (!first) DearbyGroupDivider()
                first = false
                val email = line.kind == LineKind.Email
                InfoRow(
                    headline = line.value,
                    supporting = stringResource(
                        if (email) R.string.received_email else R.string.received_phone,
                    ),
                    leading = rememberVectorPainter(
                        if (email) Icons.Outlined.Email else Icons.Outlined.Call,
                    ),
                    external = true,
                    clickLabel = stringResource(
                        if (email) R.string.received_email_open else R.string.received_phone_open,
                    ),
                    onClick = { open(line.href) },
                    longClickLabel = stringResource(R.string.contact_copy),
                    onLongClick = {
                        scope.launch {
                            clipboard.setClipEntry(
                                ClipEntry(ClipData.newPlainText(null, line.value)),
                            )
                            // Android 13 이상은 시스템이 복사 확인을 띄운다
                            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
                                showMessage(copied)
                            }
                        }
                    },
                )
            }
            messengers.forEach { item ->
                if (!first) DearbyGroupDivider()
                first = false
                InfoRow(
                    headline = item.label,
                    leading = painterResource(item.kind?.logo() ?: R.drawable.ic_arrow_outward),
                    leadingTint = if (dark) Color.White else Color.Black,
                    external = true,
                    onClick = { open(item.href) },
                )
            }
        }
    }
    if (sns.isNotEmpty()) {
        DearbyGroupHeader(stringResource(R.string.received_sns_links))
        DearbyGroup {
            sns.forEachIndexed { index, item ->
                if (index > 0) DearbyGroupDivider()
                InfoRow(
                    headline = item.label,
                    // 사용자가 넣은 링크는 링크 아이콘(오른쪽의 ↗와 겹치지 않게)
                    leading = item.kind?.let { painterResource(it.logo()) }
                        ?: rememberVectorPainter(Icons.Outlined.Link),
                    // 서비스 로고는 회사 지침대로 검정(라이트) · 흰색(다크)만 쓴다
                    leadingTint = when {
                        item.kind == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        dark -> Color.White
                        else -> Color.Black
                    },
                    external = true,
                    onClick = { open(item.href) },
                )
            }
        }
    }
}

// 직업: 지금 상태, 현직업마다 한 줄(조직 · 직무 · 직급), 희망 직무, 구직 중. 받은 것만 그린다
@Composable
private fun JobGroup(profile: ReceivedProfile) {
    val status = EmploymentStatus.of(profile.employmentStatus)
    val seeking = profile.seekingLabel()
    val rows = buildList<Pair<String, String?>> {
        if (status != null) add(status.label to stringResource(R.string.job_status))
        profile.currentJobs.forEach { job ->
            add(job.organization.chainPrefix() + job.organization.name to job.detail())
        }
        if (profile.desiredJobs.isNotEmpty()) {
            add(
                profile.desiredJobs.joinToString(", ") { it.name } to
                    stringResource(R.string.job_desired),
            )
        }
        if (seeking != null) add(seeking to null)
    }
    if (rows.isEmpty()) return
    DearbyGroupHeader(stringResource(R.string.job_group))
    DearbyGroup {
        rows.forEachIndexed { index, (headline, supporting) ->
            if (index > 0) DearbyGroupDivider()
            InfoRow(headline, supporting)
        }
    }
}

@Composable
private fun ActivityGroup(
    title: Int,
    entries: List<CardActivityEntry>,
    onOpenActivity: (String) -> Unit,
) {
    if (entries.isEmpty()) return
    val now by rememberNow()
    val today = seoulToday(now)
    val selfRecorded = stringResource(R.string.received_self_recorded)
    DearbyGroupHeader(stringResource(title))
    DearbyGroup {
        entries.forEachIndexed { index, entry ->
            if (index > 0) DearbyGroupDivider()
            // 수료(`수료 11월 16일 (월)`, 본인이 남긴 수료면 ` · 본인이 기록함`)와 본인 기록
            val completion = entry.completion?.let { done ->
                listOfNotNull(
                    MyActivityLabels.COMPLETION,
                    done.date?.parenthesizedText(today),
                ).joinToString(" ")
            }
            val own = selfRecorded.takeIf {
                entry.selfRecorded || entry.completion?.selfRecorded == true
            }
            val personal = entry.personal
            val activity = entry.activity
            if (personal != null) {
                // 목록에 없는 지난 활동의 개인 기록: 조직 · 종류 · 기간과 수료, 본인이 적은 것이라 열 곳이 없다
                InfoRow(
                    headline = personal.name,
                    supporting = listOfNotNull(
                        PastRecordLabels.summary(
                            personal.organizationLabel,
                            personal.kind,
                            personal.from,
                            personal.to,
                        ),
                        MyActivityLabels.COMPLETION.takeIf { personal.completed },
                        selfRecorded,
                    ).joinToString(" · "),
                )
            } else if (activity != null) {
                InfoRow(
                    headline = activity.title(),
                    supporting = listOfNotNull(completion, own).joinToString(" · ").ifEmpty {
                        null
                    },
                    onClick = { onOpenActivity(activity.id) },
                )
            }
        }
    }
}

// 묶음 안의 한 줄(M3 ListItem). 누를 수 있으면 줄 전체가 하나의 버튼이고, 바깥으로 나가는 줄은 오른쪽에 ↗를 둔다
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InfoRow(
    headline: String,
    supporting: String? = null,
    leading: Painter? = null,
    leadingTint: Color = MaterialTheme.colorScheme.primary,
    external: Boolean = false,
    clickLabel: String? = null,
    onClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(headline, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        modifier = if (onClick != null) {
            Modifier.combinedClickable(
                role = Role.Button,
                onClickLabel = clickLabel,
                onLongClickLabel = longClickLabel,
                onLongClick = onLongClick,
                onClick = onClick,
            )
        } else {
            Modifier
        },
        supportingContent = supporting?.let {
            { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        },
        leadingContent = leading?.let {
            { Icon(it, contentDescription = null, tint = leadingTint) }
        },
        trailingContent = if (external) {
            {
                Icon(
                    painterResource(R.drawable.ic_arrow_outward),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            null
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
