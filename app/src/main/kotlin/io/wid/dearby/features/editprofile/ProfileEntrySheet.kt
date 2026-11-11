package io.wid.dearby.features.editprofile

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import io.wid.dearby.R
import io.wid.dearby.entities.profile.EntryKind
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileEditing
import io.wid.dearby.entities.profile.ProfileEntry
import io.wid.dearby.entities.profile.ProfileEntryItem
import io.wid.dearby.entities.profile.ProfileInput
import io.wid.dearby.shared.ui.EntrySheetFrame
import io.wid.dearby.shared.ui.dearbyTextFieldColors

/**
 * 연락처 · SNS 한 종류를 더하거나 고치는 시트(서버 profile.md "고치기"): 값 + 공개 → 추가 · 저장, 고치기는 지우기 단추가 더 있다.
 * [existing]이 null이면 추가다(연 때의 값이고 이후의 프로필 변화는 따르지 않는다). 저장은 그 배열만 바로 보내고
 * (화면의 완료와 따로) 성공하면 닫는다. 새 항목은 비공개로 시작한다. 주소 앞부분이 있는 종류(`linkedin.com/in/` 등)는
 * 프로필 주소를 통째로 붙여 넣으면 사용자 이름만 남긴다. 사용자 이름 규칙은 서버가 보고 거절하면 그 문장을 보인다
 */
@Composable
fun ProfileEntrySheet(
    kind: EntryKind,
    existing: ProfileEntryItem?,
    store: MyProfileStore,
    onDismiss: () -> Unit,
) {
    val editing = rememberSaveable { existing != null }
    val savedValue = rememberSaveable { existing?.value.orEmpty() }
    val savedPublic = rememberSaveable { existing?.isPublic ?: false }
    var value by rememberSaveable { mutableStateOf(savedValue) }
    var isPublic by rememberSaveable { mutableStateOf(savedPublic) }
    var error by remember { mutableStateOf<String?>(null) }
    val updating by store.updating.collectAsState()
    val describe = rememberSaveFailureText()
    val focus = remember { FocusRequester() }

    val trimmed = value.trim()
    val hasChanges = trimmed != savedValue || isPublic != savedPublic

    // 처음 넣는 칸이면 바로 입력할 수 있게 한다(아직 붙지 않았으면 건너뛴다)
    LaunchedEffect(Unit) {
        if (!editing) runCatching { focus.requestFocus() }
    }

    suspend fun save(entry: ProfileEntry?): Boolean = store.runSave(describe, { error = it }) {
        error = null
        update { ProfileEditing.setting(entry, kind, it) }
    }

    EntrySheetFrame(
        title = stringResource(
            if (editing) R.string.entry_sheet_edit_title else R.string.entry_sheet_add_title,
            kind.label,
        ),
        saveLabel = stringResource(
            if (editing) R.string.entry_sheet_save else R.string.entry_sheet_add,
        ),
        hasChanges = hasChanges,
        canSave = trimmed.isNotEmpty() && (hasChanges || !editing),
        busy = updating,
        errorMessage = error,
        onSave = { save(ProfileEntry(trimmed, isPublic)) },
        onDismiss = onDismiss,
        deleteLabel = if (editing) {
            stringResource(R.string.entry_sheet_delete_of, kind.label)
        } else {
            null
        },
        onDelete = { save(null) },
    ) {
        // LINE은 앞부분을 보이지 않는다(붙여 넣기 정리 기준으로만 쓴다)
        val shownPrefix = kind.urlPrefix.takeIf { kind != EntryKind.Line }
        TextField(
            value = value,
            onValueChange = {
                value = ProfileInput.entry(it, kind)
                error = null
            },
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
        PublicSwitchRow(
            checked = isPublic,
            onCheckedChange = {
                isPublic = it
                error = null
            },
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
