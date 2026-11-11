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
import androidx.compose.runtime.saveable.rememberSaveable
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
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileLink
import io.wid.dearby.shared.ui.EntrySheetFrame
import io.wid.dearby.shared.ui.dearbyTextFieldColors

/**
 * 직접 넣는 링크(개인 사이트 · 블로그) 한 개를 더하거나 고치는 시트: 주소 · 이름(선택) · 공개.
 * [original]이 null이면 추가다(연 때의 링크). 입력과 저장은 [ProfileLinkViewModel]이 맡고 이 진입 Composable만 닿는다.
 * 주소에 스킴이 없으면 `https://`를 붙여 보낸다. 같은 주소가 이미 있거나 5개를 넘으면 서버가 400의 `detail`로 알린다
 */
@Composable
fun ProfileLinkSheet(original: ProfileLink?, store: MyProfileStore, onDismiss: () -> Unit) {
    val model = viewModel { ProfileLinkViewModel(createSavedStateHandle(), store) }
    // 시트를 열 때 연 때의 링크로 채운다(회전 · 프로세스 재생성에서는 그대로 둔다)
    remember(model) { model.open(original) }
    val url by model.url.collectAsState()
    val title by model.title.collectAsState()
    val isPublic by model.isPublic.collectAsState()
    val state by model.uiState.collectAsState()
    val updating by store.updating.collectAsState()
    ProfileLinkContent(
        url = url,
        title = title,
        isPublic = isPublic,
        state = state,
        busy = updating,
        onUrlChange = model::onUrlChange,
        onTitleChange = model::onTitleChange,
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
private fun ProfileLinkContent(
    url: String,
    title: String,
    isPublic: Boolean,
    state: ProfileLinkUiState,
    busy: Boolean,
    onUrlChange: (String) -> Unit,
    onTitleChange: (String) -> Unit,
    onPublicChange: (Boolean) -> Unit,
    onSave: suspend () -> Boolean,
    onDelete: suspend () -> Boolean,
    onDismiss: () -> Unit,
) {
    val editing = state.editing
    val describe = rememberSaveFailureText()
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (!editing) runCatching { focus.requestFocus() }
    }

    EntrySheetFrame(
        title = stringResource(
            if (editing) R.string.link_sheet_edit_title else R.string.link_sheet_add_title,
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
        deleteLabel = if (editing) stringResource(R.string.link_sheet_delete_of) else null,
        onDelete = onDelete,
    ) {
        TextField(
            value = url,
            onValueChange = onUrlChange,
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            label = { Text(stringResource(R.string.link_sheet_url)) },
            placeholder = { Text("example.com") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Next,
            ),
            colors = dearbyTextFieldColors(),
        )
        TextField(
            value = title,
            onValueChange = onTitleChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.link_sheet_title)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            colors = dearbyTextFieldColors(),
        )
        PublicSwitchRow(
            checked = isPublic,
            onCheckedChange = onPublicChange,
        )
    }
}
