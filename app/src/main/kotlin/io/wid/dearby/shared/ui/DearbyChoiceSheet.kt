package io.wid.dearby.shared.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** 고르기 시트의 한 줄. [key]가 null인 줄도 고를 수 있다("활동 없이" 등) */
data class DearbyChoice<K>(val key: K, val label: String, val detail: String? = null)

/**
 * 여럿 가운데 하나를 고르는 바텀 시트(Material 3 ModalBottomSheet): 제목 아래 줄 목록, 고른 줄에는 청록 체크.
 * 줄을 누르면 [onSelect]를 부른다(닫는 것은 부른 쪽이 한다). [footer]는 목록 아래 덧붙는 줄(관리 화면으로 가기 등)이다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <K> DearbyChoiceSheet(
    title: String,
    choices: List<DearbyChoice<K>>,
    selected: K?,
    onSelect: (K) -> Unit,
    onDismiss: () -> Unit,
    description: String? = null,
    footer: @Composable ColumnScope.() -> Unit = {},
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = dearbySheetOutline(),
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = DearbySpacing.gutter)
                    .semantics { heading() },
            )
            if (description != null) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        start = DearbySpacing.gutter,
                        top = 8.dp,
                        end = DearbySpacing.gutter,
                    ),
                )
            }
            Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                choices.forEach { choice ->
                    val isSelected = choice.key == selected
                    ListItem(
                        headlineContent = {
                            Text(choice.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        },
                        modifier = Modifier.selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onSelect(choice.key) },
                        ),
                        supportingContent = choice.detail?.let { { Text(it) } },
                        trailingContent = if (isSelected) {
                            {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else {
                            null
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
                footer()
            }
        }
    }
}
