package io.wid.dearby.views.activity

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
 * 머리 아래 행동 줄(시안 ③ ④ `acts3`): "내 활동에 추가" 한 칸을 가로로 꽉 채운다(캘린더 연동 칸은 캘린더 차례에 붙인다, 조율 세션 결정).
 * 누르면 그 아래로 메뉴(지원함 · 신청했어요, 찜 · 나중에 볼게요)가 열린다. 담았으면 타일이 그 방식(지원했어요 · 찜했어요)으로 바뀌고 민트 면이 되며,
 * 메뉴에 지금 방식의 체크와 맨 아래 빨간 "내 활동에서 빼기"가 붙는다. 지원함에 남긴 선발 결과가 있으면([confirmRemove]) 빼기 전에 묻는다.
 * 앱 참여 활동은 지원함이 신청으로만 되므로([canApply]가 false) 메뉴에 찜만 두고, 신청해서 담긴 기록([locked])은 누를 수 없다
 * (방식을 바꾸면 서버가 409 `APPLICATION_EXISTS`, 신청 취소는 참여 막대가 맡는다)
 */
@Composable
fun SaveActions(
    saved: SaveType?,
    enabled: Boolean,
    canApply: Boolean,
    locked: Boolean,
    confirmRemove: Boolean,
    onSave: (SaveType) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        val (icon, label) = when (saved) {
            SaveType.Applied -> Icons.AutoMirrored.Outlined.Send to R.string.activity_save_applied
            SaveType.Bookmarked -> Icons.Filled.Favorite to R.string.activity_save_bookmarked
            else -> Icons.Outlined.AddCircle to R.string.activity_save_add
        }
        Tile(
            icon,
            label,
            on = saved != null,
            enabled,
            onClick = if (locked) {
                null
            } else {
                (
                    {
                        open =
                            true
                    }
                    )
            },
        )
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
                        if (confirmRemove) confirming = true else onRemove()
                    },
                    colors = MenuDefaults.itemColors(
                        textColor = MaterialTheme.colorScheme.error,
                        leadingIconColor = MaterialTheme.colorScheme.error,
                    ),
                )
            }
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.activity_remove_title)) },
            text = { Text(stringResource(R.string.activity_remove_records)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        onRemove()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) { Text(stringResource(R.string.activity_remove_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirming = false
                }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

// 타일: 아이콘 위 · 글 아래(시안 `ab`, 66 높이 · 모서리 16 · 그림자). 담은 상태([on])는 민트 면에 청록 글.
// [onClick]이 없으면 누를 수 없는 상태 표시이고, [enabled]가 false면(받거나 저장하는 중) 흐리게 막는다
@Composable
private fun Tile(
    icon: ImageVector,
    label: Int,
    on: Boolean,
    enabled: Boolean,
    onClick: (() -> Unit)?,
) {
    val dark = isDearbyDark()
    val shape = MaterialTheme.shapes.medium
    val colors = MaterialTheme.colorScheme
    val container = if (on) colors.primaryContainer else colors.surfaceContainerHigh
    val content = if (on) colors.primary else colors.onSurface
    val alpha = if (enabled || onClick == null) 1f else 0.38f
    val modifier = Modifier.fillMaxWidth().height(66.dp)
        .then(if (dark) Modifier.border(0.5.dp, DarkTileBorder, shape) else Modifier)
    val cardColors = CardDefaults.elevatedCardColors(
        containerColor = container,
        contentColor = content,
        disabledContainerColor = container,
        disabledContentColor = content.copy(alpha = 0.38f),
    )
    val elevation = CardDefaults.elevatedCardElevation(
        defaultElevation = if (dark) 0.dp else 1.dp,
        disabledElevation = if (dark) 0.dp else 1.dp,
    )
    val body: @Composable ColumnScope.() -> Unit = {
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
                tint = colors.primary.copy(alpha = alpha),
            )
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
        }
    }
    if (onClick == null) {
        ElevatedCard(modifier, shape, cardColors, elevation, body)
    } else {
        ElevatedCard(onClick, modifier, enabled, shape, cardColors, elevation, content = body)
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
