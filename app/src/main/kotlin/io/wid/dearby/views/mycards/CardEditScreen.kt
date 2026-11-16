package io.wid.dearby.views.mycards

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.entities.card.CardItemOption
import io.wid.dearby.entities.card.cardItemOptions
import io.wid.dearby.entities.card.sameAs
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.project.Project
import io.wid.dearby.shared.ui.DearbyChoice
import io.wid.dearby.shared.ui.DearbyChoiceSheet
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.dearbyCheckboxColors
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.dearbyInlineTextFieldColors
import io.wid.dearby.shared.ui.dearbySwitchColors
import io.wid.dearby.widgets.loadstate.DetailStatus

private const val REVOKE = "revoke"

/**
 * 명함 하나 만들기 · 고치기(계약 "명함"): 이름(본인만 본다), 기본 명함 여부, 담을 프로필 항목 고르기, 지우기.
 * 항목은 지금 프로필에 값이 있는 것만 나온다(서버가 값이 없는 항목을 받지 않는다). 모양은 프로필 수정 화면과 같다:
 * 닫기 · 제목 · "완료"의 앱 막대, 묶음 머리글과 줄 묶음. 항목을 빼거나 명함을 지우면 받은 사람의 화면에서 사라지므로 먼저 알린다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardEditScreen(
    cardId: String?,
    cards: CardApi,
    profile: MyProfile?,
    projects: List<Project>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = viewModel(key = cardId ?: "new") { CardEditViewModel(cardId, cards) }
    val loaded by model.loaded.collectAsState()
    val ui by model.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var confirmingItems by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    val original = model.original

    val failure = ui.failure?.let {
        stringResource(
            when (it) {
                CardSaveFailure.Limit -> R.string.my_cards_limit
                CardSaveFailure.ItemGone -> R.string.card_edit_item_gone
                CardSaveFailure.Network -> R.string.failure_network
                CardSaveFailure.Generic -> R.string.card_edit_failed
            },
        )
    }
    LaunchedEffect(failure) {
        if (failure != null) {
            model.failureShown()
            snackbar.showSnackbar(failure)
        }
    }
    LaunchedEffect(ui.closed) { if (ui.closed) onBack() }

    Scaffold(
        modifier = modifier,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        DearbyScreenTitle(
                            stringResource(
                                if (cardId == null) {
                                    R.string.card_edit_new_title
                                } else {
                                    R.string.card_edit_title
                                },
                            ),
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, enabled = !ui.busy) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.profile_edit_close),
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                if (model.removesItems(ui)) confirmingItems = true else model.save()
                            },
                            enabled = !ui.busy && ui.name.isNotBlank() && model.changed(ui),
                        ) {
                            Text(stringResource(R.string.profile_edit_done))
                        }
                    },
                )
                if (ui.busy) {
                    val label = stringResource(R.string.profile_edit_busy)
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
            state = loaded,
            notFound = R.string.card_edit_not_found,
            failed = R.string.my_cards_load_failed,
            onRetry = model::load,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()
                    .padding(horizontal = DearbySpacing.gutter).padding(top = 8.dp, bottom = 24.dp),
            ) {
                DearbyGroup {
                    TextField(
                        value = ui.name,
                        onValueChange = model::onNameChange,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !ui.busy,
                        label = { Text(stringResource(R.string.card_edit_name)) },
                        supportingText = {
                            Text(
                                stringResource(R.string.card_edit_name_hint),
                                Modifier.padding(bottom = 8.dp),
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        colors = dearbyInlineTextFieldColors(),
                    )
                    DearbyGroupDivider()
                    // 기본 명함은 여기서 끌 수 없다: 다른 명함을 기본으로 정하면 바뀐다
                    val locked = original?.isDefault == true
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.card_edit_default)) },
                        modifier = Modifier.toggleable(
                            value = ui.isDefault,
                            enabled = !ui.busy && !locked,
                            role = Role.Switch,
                            onValueChange = model::onDefaultChange,
                        ),
                        supportingContent = {
                            Text(
                                stringResource(
                                    if (locked) {
                                        R.string.card_edit_default_locked
                                    } else {
                                        R.string.card_edit_default_hint
                                    },
                                ),
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = ui.isDefault,
                                onCheckedChange = null,
                                enabled = !ui.busy && !locked,
                                colors = dearbySwitchColors(),
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }

                val groups = remember(profile, projects) {
                    profile?.let { cardItemOptions(it, projects) }.orEmpty()
                }
                groups.forEach { (group, options) ->
                    DearbyGroupHeader(group.title)
                    DearbyGroup {
                        options.forEachIndexed { index, option ->
                            if (index > 0) DearbyGroupDivider()
                            ItemRow(
                                option = option,
                                checked = ui.items.any { it.sameAs(option.item) },
                                enabled = !ui.busy,
                                onToggle = { model.toggle(option.item) },
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.card_edit_items_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        horizontal = DearbySpacing.rowInset,
                    ).padding(top = 8.dp),
                )

                if (original != null && !original.isDefault) {
                    TextButton(
                        onClick = { confirmingDelete = true },
                        enabled = !ui.busy,
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                    ) {
                        Text(
                            stringResource(R.string.card_edit_delete),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }

    if (confirmingItems) {
        ConfirmDialog(
            title = stringResource(R.string.card_edit_remove_items_title),
            message = stringResource(R.string.card_edit_remove_items_message),
            confirm = stringResource(R.string.entry_sheet_save),
            onConfirm = {
                confirmingItems = false
                model.save()
            },
            onDismiss = { confirmingItems = false },
        )
    }
    if (confirmingDelete) {
        ConfirmDialog(
            title = stringResource(R.string.card_edit_delete_title),
            message = stringResource(R.string.card_edit_delete_message),
            confirm = stringResource(R.string.entry_sheet_delete),
            destructive = true,
            onConfirm = {
                confirmingDelete = false
                model.delete()
            },
            onDismiss = { confirmingDelete = false },
        )
    }
    if (ui.inUse) {
        // 이 명함을 받은 사람들에게 무엇을 보일지 고른다(계약 "명함을 지울 때는 … 다른 명함으로 바꾸거나 거둡니다")
        DearbyChoiceSheet(
            title = stringResource(R.string.card_edit_in_use_title),
            choices = model.others.map {
                DearbyChoice(it.id, stringResource(R.string.card_edit_in_use_move, it.name))
            } + DearbyChoice(
                REVOKE,
                stringResource(R.string.card_edit_in_use_revoke),
                stringResource(R.string.card_edit_in_use_revoke_detail),
            ),
            selected = null,
            onSelect = { key ->
                model.inUseDismissed()
                if (key == REVOKE) model.delete(revoke = true) else model.delete(moveTo = key)
            },
            onDismiss = model::inUseDismissed,
            description = stringResource(R.string.card_edit_in_use_message),
        )
    }
}

// 담을 항목 한 줄: 줄 전체가 하나의 체크 칸이다
@Composable
private fun ItemRow(
    option: CardItemOption,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Checkbox,
            onValueChange = { onToggle() },
        ),
        supportingContent = option.detail?.let {
            { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        trailingContent = {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = dearbyCheckboxColors(),
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        modifier = dearbyDialogOutline(),
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirm,
                    color = if (destructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
