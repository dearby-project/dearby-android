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
import io.wid.dearby.entities.profile.LinkEntry
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileEditing
import io.wid.dearby.entities.profile.ProfileInput
import io.wid.dearby.entities.profile.ProfileLimits
import io.wid.dearby.entities.profile.ProfileLink
import io.wid.dearby.shared.ui.EntrySheetFrame
import io.wid.dearby.shared.ui.dearbyTextFieldColors

/**
 * 직접 넣는 링크(개인 사이트 · 블로그) 한 개를 더하거나 고치는 시트: 주소 · 이름(선택) · 공개.
 * [original]이 null이면 추가다(연 때의 링크). 고치기 · 지우기는 보내는 순간 연 때의 주소로 다시 찾는다.
 * 주소에 스킴이 없으면 `https://`를 붙여 보낸다. 같은 주소가 이미 있거나 5개를 넘으면 서버가 400의 `detail`로 알린다
 */
@Composable
fun ProfileLinkSheet(original: ProfileLink?, store: MyProfileStore, onDismiss: () -> Unit) {
    // 연 때의 주소(비었으면 추가). 고치기 · 지우기는 보내는 순간 이 주소로 링크를 다시 찾는다
    val savedUrl = rememberSaveable { original?.url.orEmpty() }
    val editing = savedUrl.isNotEmpty()
    val savedTitle = rememberSaveable { original?.title.orEmpty() }
    val savedPublic = rememberSaveable { original?.isPublic ?: false }
    var url by rememberSaveable { mutableStateOf(savedUrl) }
    var title by rememberSaveable { mutableStateOf(savedTitle) }
    var isPublic by rememberSaveable { mutableStateOf(savedPublic) }
    var error by remember { mutableStateOf<String?>(null) }
    val updating by store.updating.collectAsState()
    val describe = rememberSaveFailureText()
    val focus = remember { FocusRequester() }

    val trimmedUrl = url.trim()
    val trimmedTitle = title.trim()
    val hasChanges = trimmedUrl != savedUrl || trimmedTitle != savedTitle || isPublic != savedPublic

    LaunchedEffect(Unit) {
        if (!editing) runCatching { focus.requestFocus() }
    }

    suspend fun save(link: LinkEntry?): Boolean = store.runSave(describe, { error = it }) {
        error = null
        update { ProfileEditing.settingLink(link, savedUrl.takeIf { editing }, it) }
    }

    EntrySheetFrame(
        title = stringResource(
            if (editing) R.string.link_sheet_edit_title else R.string.link_sheet_add_title,
        ),
        saveLabel = stringResource(
            if (editing) R.string.entry_sheet_save else R.string.entry_sheet_add,
        ),
        hasChanges = hasChanges,
        canSave = trimmedUrl.isNotEmpty() && (hasChanges || !editing),
        busy = updating,
        errorMessage = error,
        onSave = { save(LinkEntry(trimmedUrl, trimmedTitle.ifEmpty { null }, isPublic)) },
        onDismiss = onDismiss,
        deleteLabel = if (editing) stringResource(R.string.link_sheet_delete_of) else null,
        onDelete = { save(null) },
    ) {
        TextField(
            value = url,
            onValueChange = {
                url = ProfileInput.line(it, ProfileLimits.LINK_URL)
                error = null
            },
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
            onValueChange = {
                title = ProfileInput.line(it, ProfileLimits.LINK_TITLE)
                error = null
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.link_sheet_title)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            colors = dearbyTextFieldColors(),
        )
        PublicSwitchRow(
            checked = isPublic,
            onCheckedChange = {
                isPublic = it
                error = null
            },
        )
    }
}
