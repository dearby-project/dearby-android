package io.wid.dearby.features.editprofile

import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.wid.dearby.R
import io.wid.dearby.shared.ui.dearbySwitchColors

/**
 * 공개 여부 한 줄(스위치). 줄 전체가 하나의 스위치로 읽힌다. [enabled]가 false이면 켜고 끌 수 없다(다른 저장이 가는 중).
 * [note]는 이 시트에만 있는 안내 한 줄이다.
 * 새로 넣는 항목은 꺼진 채 시작한다(서버도 빠진 공개 여부를 비공개로 읽는다)
 */
@Composable
internal fun PublicSwitchRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    note: String? = null,
) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.entry_sheet_public)) },
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
        supportingContent = note?.let {
            { Text(it, style = MaterialTheme.typography.bodySmall) }
        },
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
