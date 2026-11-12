package io.wid.dearby.views.activity

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.myactivity.SaveType
import io.wid.dearby.shared.ui.isDearbyDark

/**
 * 머리 아래 행동 줄(시안 ③ ④ `acts3`): 두 칸 가운데 왼쪽 "내 활동에 추가". 오른쪽 캘린더 연동은 뒤 이슈라 자리만 비워 둔다.
 * 누르면 그 아래로 메뉴(지원함 · 신청했어요, 찜 · 나중에 볼게요)가 열린다. 담았으면 타일이 그 방식(지원했어요 · 찜했어요)으로 바뀌고
 * 민트 면이 되며, 메뉴에 지금 방식의 체크와 맨 아래 "내 활동에서 빼기"가 붙는다(시안에 없는 빼기는 추천안).
 * 앱 참여 활동은 지원함이 신청으로만 되므로([canApply]가 false) 메뉴에 찜만 둔다
 */
@Composable
fun SaveActions(
    saved: SaveType?,
    enabled: Boolean,
    canApply: Boolean,
    onSave: (SaveType) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f)) {
            when (saved) {
                SaveType.Applied -> Triple(
                    Icons.AutoMirrored.Outlined.Send,
                    R.string.activity_save_applied,
                    true,
                )

                SaveType.Bookmarked -> Triple(
                    Icons.Outlined.FavoriteBorder,
                    R.string.activity_save_bookmarked,
                    true,
                )

                else -> Triple(Icons.Outlined.AddCircle, R.string.activity_save_add, false)
            }.let { (icon, label, on) -> Tile(icon, label, on, enabled) { open = true } }
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                shape = MaterialTheme.shapes.small,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                val pick: (SaveType) -> Unit = { type ->
                    open = false
                    if (type != saved) onSave(type)
                }
                if (canApply) {
                    Choice(
                        Icons.AutoMirrored.Outlined.Send,
                        R.string.activity_save_apply,
                        R.string.activity_save_apply_hint,
                        saved == SaveType.Applied,
                    ) { pick(SaveType.Applied) }
                }
                Choice(
                    Icons.Outlined.FavoriteBorder,
                    R.string.activity_save_bookmark,
                    R.string.activity_save_bookmark_hint,
                    saved == SaveType.Bookmarked,
                ) { pick(SaveType.Bookmarked) }
                if (saved != null) {
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.activity_save_remove)) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                        onClick = {
                            open = false
                            onRemove()
                        },
                    )
                }
            }
        }
        // 캘린더 연동 자리(뒤 이슈)
        Spacer(Modifier.weight(1f))
    }
}

// 타일: 아이콘 위 · 글 아래(시안 `ab`, 66 높이 · 모서리 16 · 그림자). 담은 상태([on])는 민트 면에 청록 글
@Composable
private fun Tile(
    icon: ImageVector,
    label: Int,
    on: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val dark = isDearbyDark()
    val shape = MaterialTheme.shapes.medium
    val colors = MaterialTheme.colorScheme
    val container = if (on) colors.primaryContainer else colors.surfaceContainerHigh
    val content = if (on) colors.primary else colors.onSurface
    ElevatedCard(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(66.dp)
            .then(if (dark) Modifier.border(0.5.dp, DarkTileBorder, shape) else Modifier),
        shape = shape,
        colors = CardDefaults.elevatedCardColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = container,
            disabledContentColor = content.copy(alpha = 0.38f),
        ),
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = if (dark) 0.dp else 1.dp,
            disabledElevation = if (dark) 0.dp else 1.dp,
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().height(66.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 아이콘은 늘 청록(시안 `ab svg`), 막혔으면 글과 함께 흐리게
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = colors.primary.copy(alpha = if (enabled) 1f else 0.38f),
            )
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
        }
    }
}

private val DarkTileBorder = Color.White.copy(alpha = 0.06f)

// 메뉴 한 줄: 아이콘 · 이름 · 오른쪽 보조 글(시안 `menu a small`), 지금 방식이면 체크
@Composable
private fun Choice(
    icon: ImageVector,
    label: Int,
    hint: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        onClick = onClick,
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        trailingIcon = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    stringResource(hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (selected) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        modifier = Modifier.semantics { this.selected = selected },
    )
}
