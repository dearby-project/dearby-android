package io.wid.dearby.views.activity

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.myactivity.ApprovalStatus
import io.wid.dearby.entities.myactivity.SaveType
import io.wid.dearby.shared.ui.DearbyDropdownMenu
import io.wid.dearby.shared.ui.DearbyTile
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.dearbyHairline
import io.wid.dearby.shared.ui.isDearbyDark
import io.wid.dearby.shared.ui.mintFill

/**
 * 머리 아래 행동 줄(시안 ③ ④ `acts3`): "내 활동에 추가" 타일과, 모집 예정이면 그 뒤에 같은 타일로 "열리면 알림"([trailing])을
 * 나란히 둔다. 타일이 하나면 가로를 꽉 채운다(캘린더 연동 칸은 캘린더 차례에 붙인다, 조율 세션 결정).
 * 누르면 그 아래로 메뉴(지원함 · 신청했어요, 찜 · 나중에 볼게요)가 열린다. 담았으면 타일이 그 방식(지원했어요 · 찜했어요)으로 바뀌고 민트 면이 되며,
 * 메뉴에 지금 방식의 체크와 맨 아래 빨간 "내 활동에서 빼기"가 붙는다. 지원함에 남긴 선발 결과가 있으면([confirmRemove]) 빼기 전에 묻는다.
 * 개설자가 자기 활동에 신청한 경우는 참여 막대에 신청 취소가 없어, 잠긴 타일도 눌려 신청 상태와 "신청 취소"가 열린다([onCancelApplication]).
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
    /** 신청으로 담긴 기록의 상태(승인 대기 · 참여 확정 · 참여하지 못했어요). [onCancelApplication]이 있을 때 메뉴에 적는다 */
    applicationStatus: ApprovalStatus? = null,
    /**
     * 신청을 취소하는 길이 담기 메뉴뿐일 때(개설자가 자기 활동에 신청해 참여 막대가 호스트 안내뿐인 경우) 주어진다. 있으면 잠긴 타일도 눌려
     * 신청 상태와 빨간 "신청 취소"(확인 대화상자 포함)를 연다
     */
    onCancelApplication: (() -> Unit)? = null,
    /**
     * 담기 타일 뒤에 같은 계층으로 놓는 타일들(모집 예정인 활동의 "열리면 알림", "캘린더 구독", "파일로 받기"). 두 칸씩 한 줄에 놓고
     * 남는 하나는 다음 줄을 꽉 채운다(웹 행동 타일 줄과 같다). 받은 Modifier를 타일에 그대로 준다(폭을 똑같이 나누고 높이를 맞춘다)
     */
    trailing: List<@Composable (Modifier) -> Unit> = emptyList(),
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var confirmingCancel by rememberSaveable { mutableStateOf(false) }
    val withdrawable = locked && onCancelApplication != null
    // 타일들은 폭을 똑같이 나누고, 큰 글자에서 한쪽이 두 줄이 되면 높이도 함께 맞춘다
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                val (icon, label) = when (saved) {
                    SaveType.Applied ->
                        Icons.AutoMirrored.Outlined.Send to
                            R.string.activity_save_applied

                    SaveType.Bookmarked ->
                        Icons.Filled.Bookmark to
                            R.string.activity_save_bookmarked

                    else -> Icons.Outlined.AddCircle to R.string.activity_save_add
                }
                // 신청으로 담긴 기록은 누를 수 없다(iOS와 같이 흐리게)
                DearbyTile(
                    icon = icon,
                    label = stringResource(label),
                    on = saved != null,
                    onClick = { open = true },
                    modifier = Modifier.fillMaxSize(),
                    enabled = enabled && (!locked || withdrawable),
                    clickLabel = stringResource(R.string.activity_save_choose),
                )
                DearbyDropdownMenu(
                    expanded = open,
                    onDismissRequest = { open = false },
                ) {
                    val pick: (SaveType) -> Unit = { type ->
                        open = false
                        if (type != saved) onSave(type)
                    }
                    if (withdrawable) {
                        // 신청으로 담긴 기록: 상태를 적고(거절된 신청이면 그 사실도) 신청 취소만 둔다
                        val approved = applicationStatus == ApprovalStatus.Approved
                        val cancelLabel =
                            if (approved) R.string.apply_cancel_approved else R.string.apply_cancel
                        Text(
                            stringResource(
                                when (applicationStatus) {
                                    ApprovalStatus.Pending -> R.string.apply_status_pending
                                    ApprovalStatus.Approved -> R.string.apply_status_approved
                                    else -> R.string.apply_status_rejected
                                },
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Text(stringResource(cancelLabel))
                            },
                            leadingIcon = {
                                Icon(Icons.Outlined.Delete, contentDescription = null)
                            },
                            onClick = {
                                open = false
                                confirmingCancel = true
                            },
                            colors = MenuDefaults.itemColors(
                                textColor = MaterialTheme.colorScheme.error,
                                leadingIconColor = MaterialTheme.colorScheme.error,
                            ),
                        )
                    } else if (canApply) {
                        Choice(
                            Icons.AutoMirrored.Outlined.Send,
                            R.string.activity_save_apply,
                            R.string.activity_save_apply_hint,
                            saved == SaveType.Applied,
                        ) { pick(SaveType.Applied) }
                    }
                    if (!withdrawable) {
                        Choice(
                            Icons.Outlined.BookmarkBorder,
                            R.string.activity_save_bookmark,
                            R.string.activity_save_bookmark_hint,
                            saved == SaveType.Bookmarked,
                        ) { pick(SaveType.Bookmarked) }
                    }
                    if (saved != null && !withdrawable) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.activity_save_remove)) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Delete, contentDescription = null)
                            },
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
            trailing.firstOrNull()?.invoke(Modifier.weight(1f).fillMaxHeight())
        }
        trailing.drop(1).chunked(2).forEach { pair ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { it(Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
    if (confirmingCancel && onCancelApplication != null) {
        val approved = applicationStatus == ApprovalStatus.Approved
        val cancelTitle =
            if (approved) R.string.apply_cancel_approved_title else R.string.apply_cancel_title
        val cancelLabel = if (approved) R.string.apply_cancel_approved else R.string.apply_cancel
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { confirmingCancel = false },
            title = {
                Text(stringResource(cancelTitle))
            },
            text = { Text(stringResource(R.string.apply_cancel_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingCancel = false
                        onCancelApplication()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(cancelLabel))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingCancel = false }) {
                    Text(stringResource(R.string.apply_keep))
                }
            },
        )
    }
    if (confirming) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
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
                    style = MaterialTheme.typography.bodySmall,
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
        // 담는 방식은 하나만이라 라디오처럼 읽힌다(구분 메뉴와 같다)
        modifier = Modifier.semantics {
            role = Role.RadioButton
            this.selected = selected
        },
    )
}
