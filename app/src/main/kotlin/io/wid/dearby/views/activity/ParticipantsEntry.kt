package io.wid.dearby.views.activity

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.wid.dearby.R
import io.wid.dearby.entities.contactshare.MyContactShare
import io.wid.dearby.shared.ui.DearbyGroup

/**
 * 활동 상세의 `참가자` 줄(계약 02 "참가자 목록에서 공유"): 호스트가 연락처 공유를 켠 활동이고 내가 확정된 참가자이며 목록이 닫히지 않았을 때만.
 * 보조 글은 내가 목록에 보이는지. 누르면 참가자 목록
 */
@Composable
internal fun ParticipantsEntry(share: MyContactShare?, onOpen: () -> Unit) {
    if (share == null || !share.enabled || !share.participant || share.closed) return
    DearbyGroup {
        ListItem(
            headlineContent = {
                Text(
                    stringResource(R.string.participants_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            supportingContent = {
                Text(
                    stringResource(
                        entryText(share.shown),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            leadingContent = {
                Icon(
                    Icons.Outlined.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            trailingContent = {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            modifier = Modifier.clickable(role = Role.Button, onClick = onOpen),
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

private fun entryText(shown: Boolean): Int =
    if (shown) R.string.participants_entry_shown else R.string.participants_entry_hidden
