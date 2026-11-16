package io.wid.dearby.views.participants

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.block.BlockStore
import io.wid.dearby.entities.card.ui.CardPickerSheet
import io.wid.dearby.entities.contactshare.Participant
import io.wid.dearby.entities.profile.jobHeadline
import io.wid.dearby.entities.profile.ui.Avatar
import io.wid.dearby.features.block.BlockMenuItems
import io.wid.dearby.features.block.BlockPrompt
import io.wid.dearby.features.block.Person
import io.wid.dearby.features.block.rememberBlockPrompt
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyDropdownMenu
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.dearbySwitchColors
import kotlinx.coroutines.launch

/**
 * 참가자 목록(계약 02 "참가자 목록에서 공유", 서버 contact-share.md): 맨 위 `목록에 나 보이기` 스위치(켜기 전에 "이미 받아 간 명함은
 * 거둘 수 있지만 사본이 남을 수 있어요"를 묻는다, 처음 들어와 꺼져 있으면 켤지 먼저 묻는다). 나도 켜야 목록이 보인다(서로 켠 사람끼리만).
 * 줄은 사진 · 닉네임 · @핸들(본인 기록이면 `본인이 기록함`). 이미 받은 사람은 줄을 누르면 받은 명함, 아니면 프로필.
 * 줄 오른쪽 `명함 주기`(명함 고르기 시트, 먼저 골라 둘 명함이 골라져 있다), 건넸으면 `명함 줌`. 줄마다 메뉴(건넸으면 바꾸기 · 거두기, 그리고
 * 차단하기: 차단하면 그 줄이 빠진다)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParticipantsScreen(
    model: ParticipantsViewModel,
    blocks: BlockStore,
    onBack: () -> Unit,
    onOpenReceived: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenMyCards: () -> Unit,
    onCreateCard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by model.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var confirmShow by rememberSaveable { mutableStateOf(false) }
    var giving by remember { mutableStateOf<Participant?>(null) }
    var revoking by remember { mutableStateOf<Participant?>(null) }

    LaunchedEffect(state.message) {
        val res = state.message ?: return@LaunchedEffect
        val text = state.messageArg?.let { context.getString(res, it) } ?: context.getString(res)
        model.messageShown()
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }
    // 차단하면 그 줄을 뺀다(서버도 차단한 사이는 서로의 목록에서 뺀다)
    val blockPrompt = rememberBlockPrompt(
        blocks,
        showMessage = { text ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(text)
            }
        },
        onBlocked = model::removeBlocked,
    )
    LaunchedEffect(state.askShow) {
        if (state.askShow) {
            model.askShown()
            confirmShow = true
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.participants_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
        snackbarHost = { DearbySnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        val me = state.me
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> {
                    val label = stringResource(R.string.loading)
                    Box(
                        Modifier.fillMaxSize().semantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                }

                me == null -> DearbyEmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = stringResource(R.string.participants_load_failed),
                    modifier = Modifier.fillMaxSize(),
                    actionLabel = stringResource(R.string.retry),
                    onAction = model::refresh,
                )

                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    item(key = "me") {
                        Column(
                            Modifier.padding(horizontal = DearbySpacing.gutter, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DearbyGroup {
                                ShowSwitch(
                                    checked = me.shown,
                                    enabled = "@me" !in state.busy && me.participant && !me.closed,
                                    onChange = { on ->
                                        if (on) confirmShow = true else model.setShown(false)
                                    },
                                )
                            }
                            Text(
                                stringResource(
                                    noteText(me.closed),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    when {
                        !me.shown -> item(key = "off") {
                            DearbyEmptyState(
                                icon = Icons.Outlined.Groups,
                                title = stringResource(R.string.participants_off),
                                modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                            )
                        }

                        state.items.isEmpty() -> item(key = "empty") {
                            DearbyEmptyState(
                                icon = Icons.Outlined.Groups,
                                title = stringResource(R.string.participants_empty),
                                modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                            )
                        }

                        else -> items(state.items, key = { it.handle }) { participant ->
                            ParticipantRow(
                                participant = participant,
                                busy = participant.handle in state.busy,
                                onOpen = {
                                    val received = participant.receivedCardId
                                    if (received !=
                                        null
                                    ) {
                                        onOpenReceived(received)
                                    } else {
                                        onOpenProfile(participant.handle)
                                    }
                                },
                                onGive = {
                                    if (state.cards.isEmpty()) {
                                        onCreateCard()
                                    } else {
                                        giving =
                                            participant
                                    }
                                },
                                onRevoke = { revoking = participant },
                                blockPrompt = blockPrompt,
                            )
                            HorizontalDivider(
                                Modifier.padding(start = DearbySpacing.gutter + 56.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmShow) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = {
                confirmShow = false
                model.markAsked()
            },
            title = { Text(stringResource(R.string.participants_show_title)) },
            text = { Text(stringResource(R.string.participants_show_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmShow = false
                    model.setShown(true)
                }) { Text(stringResource(R.string.participants_show_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmShow = false
                    model.markAsked()
                }) { Text(stringResource(R.string.participants_later)) }
            },
        )
    }

    giving?.let { participant ->
        CardPickerSheet(
            cards = state.cards,
            selectedId = participant.givenCardId?.let { null } ?: state.suggested?.id,
            title = stringResource(R.string.participants_pick_title, participant.name),
            description = stringResource(R.string.participants_pick_description),
            onSelect = { card ->
                giving = null
                model.give(participant, card)
            },
            onManage = {
                giving = null
                onOpenMyCards()
            },
            onDismiss = { giving = null },
        )
    }

    revoking?.let { participant ->
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { revoking = null },
            title = { Text(stringResource(R.string.participants_revoke_title)) },
            text = { Text(stringResource(R.string.participants_revoke_message, participant.name)) },
            confirmButton = {
                TextButton(onClick = {
                    revoking = null
                    model.revoke(participant)
                }) {
                    Text(
                        stringResource(R.string.participants_revoke),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { revoking = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun ShowSwitch(checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = {
            Text(
                stringResource(R.string.participants_show),
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        supportingContent = {
            Text(
                stringResource(R.string.participants_show_note),
                style = MaterialTheme.typography.bodySmall,
            )
        },
        modifier = Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onChange,
        ),
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = dearbySwitchColors(),
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
private fun ParticipantRow(
    participant: Participant,
    busy: Boolean,
    onOpen: () -> Unit,
    onGive: () -> Unit,
    onRevoke: () -> Unit,
    blockPrompt: BlockPrompt,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen)
            .padding(start = DearbySpacing.gutter, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(
            participant.name,
            size = 44.dp,
            textStyle = MaterialTheme.typography.titleMedium,
            imageUrl = participant.imageUrl,
        )
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(participant.name, style = MaterialTheme.typography.titleMedium)
            // 공개 프로필 요약(직업, 없으면 소개 첫 줄)과 건넨 명함의 이름
            (participant.jobHeadline() ?: participant.bio?.lineSequence()?.firstOrNull()?.trim())
                ?.takeIf { it.isNotEmpty() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            participant.givenCardName?.takeIf { participant.givenCardId != null }?.let {
                Text(
                    stringResource(R.string.participants_gave_named, it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                listOfNotNull(
                    "@${participant.handle}",
                    if (participant.selfRecorded) stringResource(R.string.self_recorded) else null,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (participant.givenCardId == null) {
            DearbyMintButton(onClick = onGive, enabled = !busy) {
                Text(stringResource(R.string.participants_give))
            }
        } else {
            DearbyBadge(stringResource(R.string.participants_gave), kind = DearbyBadgeKind.Mint)
        }
        Box {
            IconButton(onClick = { menu = true }, enabled = !busy) {
                Icon(
                    Icons.Outlined.MoreVert,
                    contentDescription = stringResource(
                        R.string.participants_more,
                        participant.name,
                    ),
                )
            }
            DearbyDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (participant.givenCardId != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.participants_change)) },
                        onClick = {
                            menu = false
                            onGive()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(R.string.participants_revoke),
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menu = false
                            onRevoke()
                        },
                    )
                }
                BlockMenuItems(
                    blockPrompt,
                    Person(participant.handle, participant.name),
                    onDismissMenu = { menu = false },
                )
            }
        }
    }
}

private fun noteText(closed: Boolean): Int =
    if (closed) R.string.participants_closed else R.string.participants_note
