package io.wid.dearby.features.editprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileEntryItem
import io.wid.dearby.shared.ui.EntrySheetFrame

/**
 * 연결해서 들어오는 GitHub · 디스코드 항목: 이름은 보여 주기만 하고 공개 여부만 바꾼다
 * (`PATCH /v1/social-links/github`, `PATCH /v1/contacts/discord`). 연결하기 · 끊기는 이 화면에서 하지 않는다.
 * [item]은 연 때의 항목이다
 */
@Composable
fun ConnectedEntrySheet(item: ProfileEntryItem, store: MyProfileStore, onDismiss: () -> Unit) {
    val kind = item.kind
    val savedPublic = rememberSaveable { item.isPublic }
    var isPublic by rememberSaveable { mutableStateOf(savedPublic) }
    var error by remember { mutableStateOf<String?>(null) }
    val updating by store.updating.collectAsState()
    val describe = rememberSaveFailureText()
    val changed = isPublic != savedPublic

    EntrySheetFrame(
        title = stringResource(R.string.entry_sheet_edit_title, kind.label),
        saveLabel = stringResource(R.string.entry_sheet_save),
        hasChanges = changed,
        canSave = changed,
        busy = updating,
        errorMessage = error,
        onSave = {
            store.runSave(describe, { error = it }) {
                error = null
                setPublic(kind, isPublic)
            }
        },
        onDismiss = onDismiss,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .clearAndSetSemantics { contentDescription = "${kind.label} ${item.value}" },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EntryIcon(kind, description = null)
            Text(item.value, style = MaterialTheme.typography.bodyLarge)
        }
        PublicSwitchRow(
            checked = isPublic,
            onCheckedChange = {
                isPublic = it
                error = null
            },
        )
    }
}
