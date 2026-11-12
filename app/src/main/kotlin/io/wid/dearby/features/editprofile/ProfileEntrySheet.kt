package io.wid.dearby.features.editprofile

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.profile.EntryKind
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileEntryItem
import io.wid.dearby.entities.profile.domesticPhone
import io.wid.dearby.shared.ui.EntrySheetFrame
import io.wid.dearby.shared.ui.dearbyTextFieldColors

/**
 * 연락처 · SNS 한 종류를 더하거나 고치는 시트(서버 profile.md "고치기"): 값 + 공개 → 추가 · 저장, 고치기는 지우기 단추가 더 있다.
 * 인증을 거쳐야 바뀌는 이메일 · 전화는 값을 읽기만 하고(인증 여부 글자와 함께) 공개 여부 바꾸기와 지우기만 한다.
 * [existing]이 null이면 추가다(연 때의 값이고 이후의 프로필 변화는 따르지 않는다). 저장은 그 배열만 바로 보내고
 * (화면의 완료와 따로) 성공하면 닫는다. 새 항목은 비공개로 시작한다. 주소 앞부분이 있는 종류(`linkedin.com/in/` 등)는
 * 프로필 주소를 통째로 붙여 넣으면 사용자 이름만 남긴다. 사용자 이름 규칙은 서버가 보고 거절하면 그 문장을 보인다.
 * 입력과 저장은 [ProfileEntryViewModel]이 맡고 이 진입 Composable만 닿는다
 */
@Composable
fun ProfileEntrySheet(
    kind: EntryKind,
    existing: ProfileEntryItem?,
    store: MyProfileStore,
    onDismiss: () -> Unit,
) {
    val model = viewModel { ProfileEntryViewModel(createSavedStateHandle(), store) }
    // 시트를 열 때 연 때의 항목으로 채운다(회전 · 프로세스 재생성에서는 그대로 둔다)
    remember(model) { model.open(kind, existing) }
    val value by model.value.collectAsState()
    val isPublic by model.isPublic.collectAsState()
    val state by model.uiState.collectAsState()
    val updating by store.updating.collectAsState()
    ProfileEntryContent(
        kind = kind,
        value = value,
        verified = existing?.verified,
        isPublic = isPublic,
        state = state,
        busy = updating,
        onValueChange = model::onValueChange,
        onPublicChange = model::onPublicChange,
        onSave = model::submit,
        onDelete = model::remove,
        // 시트가 닫히면 이 모델이 쥔 입력을 비운다
        onDismiss = {
            model.reset()
            onDismiss()
        },
    )
}

@Composable
private fun ProfileEntryContent(
    kind: EntryKind,
    value: String,
    verified: Boolean?,
    isPublic: Boolean,
    state: ProfileEntryUiState,
    busy: Boolean,
    onValueChange: (String) -> Unit,
    onPublicChange: (Boolean) -> Unit,
    onSave: suspend () -> Boolean,
    onDelete: suspend () -> Boolean,
    onDismiss: () -> Unit,
) {
    val editing = state.editing
    val describe = rememberSaveFailureText()
    val focus = remember { FocusRequester() }

    // 처음 넣는 칸이면 바로 입력할 수 있게 한다(아직 붙지 않았으면 건너뛴다)
    LaunchedEffect(Unit) {
        if (!editing) runCatching { focus.requestFocus() }
    }

    EntrySheetFrame(
        title = stringResource(
            if (editing) R.string.entry_sheet_edit_title else R.string.entry_sheet_add_title,
            kind.label,
        ),
        saveLabel = stringResource(
            if (editing) R.string.entry_sheet_save else R.string.entry_sheet_add,
        ),
        hasChanges = state.hasChanges,
        canSave = state.canSave,
        busy = busy,
        errorMessage = state.failure?.let(describe),
        onSave = onSave,
        onDismiss = onDismiss,
        deleteLabel = if (editing) {
            stringResource(R.string.entry_sheet_delete_of, kind.label)
        } else {
            null
        },
        onDelete = onDelete,
        // 이메일 · 전화는 앱에서 다시 넣을 길이 없어 기본 문구("다시 넣을 수 있어요")가 맞지 않는다
        deleteMessage = if (kind.requiresVerification) {
            stringResource(R.string.entry_sheet_delete_verified_message)
        } else {
            null
        },
    ) {
        if (kind.requiresVerification) {
            // 이메일 · 전화는 값을 고치지 않는다(인증을 거쳐서만 바뀐다). 공개 여부 바꾸기와 지우기만 한다
            val shown = if (kind == EntryKind.Phone) domesticPhone(value) else value
            EntryValueRow(kind, shown, status = verificationLabel(verified))
        } else {
            // LINE은 앞부분을 보이지 않는다(붙여 넣기 정리 기준으로만 쓴다)
            val shownPrefix = kind.urlPrefix.takeIf { kind != EntryKind.Line }
            TextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(kind.label) },
                placeholder = { Text(kind.placeholder()) },
                prefix = shownPrefix?.let { prefix -> { Text(prefix) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = kind.keyboardType(),
                    imeAction = ImeAction.Done,
                ),
                colors = dearbyTextFieldColors(),
            )
        }
        PublicSwitchRow(
            checked = isPublic,
            onCheckedChange = onPublicChange,
            // WhatsApp 값은 전화번호라 공개로 켜면 번호가 그대로 드러난다(서버 profile.md "LINE · WhatsApp 주소")
            note = if (kind == EntryKind.Whatsapp) {
                stringResource(R.string.entry_sheet_whatsapp_public_note)
            } else {
                null
            },
        )
    }
}

@Composable
private fun EntryKind.placeholder(): String = stringResource(
    when (this) {
        EntryKind.Email -> R.string.entry_placeholder_email
        EntryKind.Phone -> R.string.entry_placeholder_phone
        EntryKind.Line -> R.string.entry_placeholder_line
        EntryKind.Whatsapp -> R.string.entry_placeholder_whatsapp
        EntryKind.Notion -> R.string.entry_placeholder_notion
        else -> R.string.entry_placeholder_username
    },
)

private fun EntryKind.keyboardType(): KeyboardType = when (this) {
    EntryKind.Email -> KeyboardType.Email
    EntryKind.Phone, EntryKind.Whatsapp -> KeyboardType.Phone
    EntryKind.Notion -> KeyboardType.Uri
    else -> KeyboardType.Text
}
