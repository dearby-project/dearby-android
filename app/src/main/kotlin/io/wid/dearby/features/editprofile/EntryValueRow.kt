package io.wid.dearby.features.editprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.EntryKind

/**
 * 값을 고치지 못하는 항목의 읽기 전용 값 줄: 연결해서 들어오는 GitHub · 디스코드와 인증을 거쳐야 바뀌는 이메일 · 전화.
 * [status]가 있으면 값 아래에 보조 글자로 붙는다
 */
@Composable
internal fun EntryValueRow(kind: EntryKind, value: String, status: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clearAndSetSemantics {
            contentDescription = listOfNotNull(kind.label, value, status).joinToString(" ")
        },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EntryIcon(kind, description = null)
        Column {
            Text(value, style = MaterialTheme.typography.bodyLarge)
            if (status != null) {
                Text(
                    status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 이메일 · 전화의 인증 여부 글자(계약 문구). 인증 여부가 없는 종류(null)는 null이다 */
@Composable
fun verificationLabel(verified: Boolean?): String? = verified?.let {
    stringResource(if (it) R.string.profile_edit_verified else R.string.profile_edit_unverified)
}
