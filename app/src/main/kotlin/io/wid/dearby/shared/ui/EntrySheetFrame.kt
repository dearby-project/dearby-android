package io.wid.dearby.shared.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyButtonSize
import io.wid.dearby.shared.ui.dearbyDialogOutline
import kotlinx.coroutines.launch

/**
 * 프로필 항목 시트의 틀(연락처 · SNS · 링크 · 연결 항목이 함께 쓴다): 제목, 본문, 저장 오류, 청록 주 버튼, 지우기(휴지통 단추)와 취소.
 * 입력이 바뀌었으면([hasChanges]) 스와이프 · 바깥 · 뒤로 가기 · 취소가 닫지 않고 한 번 묻는다(설정의 문의 시트와 같다).
 * 저장 중에는 내려가지 않는다. 지우기는 한 번 더 묻는다([deleteLabel]이 있을 때만 단추가 있다).
 * [onSave] · [onDelete]는 끝났으면 true를 돌려주고(그러면 시트가 내려간다) 실패의 문장은 부르는 쪽이 [errorMessage]로 올린다.
 * [busy]는 다른 곳에서 이 프로필을 저장하는 중이라는 뜻이다.
 * [scrollContent]가 true면 본문만 세로로 스크롤하고(남는 높이까지만 차지) 제목 · 오류 · 단추는 고정이다.
 * 본문 자체가 LazyColumn이면 false로 두고 본문이 `Modifier.weight(1f, fill = false)`를 준다.
 * [deleteMessage]는 지우기 확인 문구이고 없으면 프로필 항목의 문구다.

 * [cancel]이 false이면 취소 단추만 뺀다(닫을 때 바뀐 것을 묻는 것은 그대로다). [title]이 null이면 제목을 그리지 않는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntrySheetFrame(
    title: String?,
    saveLabel: String,
    hasChanges: Boolean,
    canSave: Boolean,
    busy: Boolean,
    errorMessage: String?,
    onSave: suspend () -> Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    deleteLabel: String? = null,
    deleteMessage: String? = null,
    scrollContent: Boolean = false,
    cancel: Boolean = true,
    onDelete: suspend () -> Boolean = { true },
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var confirmingClose by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    // 저장했거나 버리기로 했으면 더는 막지 않는다
    var leaving by remember { mutableStateOf(false) }
    val blocked = busy || working
    // 저장 단추는 늘 켜 둔다(꺼 두면 왜 못 누르는지 알 수 없다): 못 저장할 때 누르면 이유를 알리고 첫 입력 칸으로 초점을 보낸다
    var missing by remember { mutableStateOf(false) }
    val contentFocus = remember { FocusRequester() }
    LaunchedEffect(canSave) { if (canSave) missing = false }
    val guarded by rememberUpdatedState(hasChanges && !leaving)
    val blockedNow by rememberUpdatedState(blocked)

    // 람다는 상태 객체만 잡아야 한다(M3가 이 람다를 시트 상태의 저장 키로 쓴다. InquirySheet와 같다)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden && (guarded || blockedNow)) {
                // 저장 중에는 조용히 거절하고, 바뀐 것이 있으면 묻는다
                if (!blockedNow) confirmingClose = true
                false
            } else {
                true
            }
        },
    )

    fun run(block: suspend () -> Boolean) {
        if (blocked) return
        working = true
        scope.launch {
            try {
                if (block()) {
                    leaving = true
                    sheetState.hide()
                    onDismiss()
                }
            } finally {
                working = false
            }
        }
    }

    // 취소 단추: 바뀐 것이 있으면 묻고, 없으면 바로 내린다(프로그램이 부르는 hide()는 confirmValueChange를 거치지 않는다)
    fun cancel() {
        if (guarded) {
            confirmingClose = true
        } else {
            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier.then(dearbySheetOutline()),
    ) {
        Column(
            // 초점 묶음: 못 저장할 때 첫 입력 칸으로 초점을 보낸다(제목 다음 본문이 단추보다 앞이라 첫 칸이 먼저 걸린다)
            Modifier.focusRequester(contentFocus).focusGroup().fillMaxWidth().padding(
                start = DearbySpacing.gutter,
                end = DearbySpacing.gutter,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (title != null) Text(title, style = MaterialTheme.typography.headlineMedium)
            if (scrollContent) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    content = content,
                )
            } else {
                content()
            }
            val shown = errorMessage ?: if (missing) {
                stringResource(R.string.entry_sheet_fill_required)
            } else {
                null
            }
            if (shown != null) {
                Text(
                    shown,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (deleteLabel != null) {
                        val error = MaterialTheme.colorScheme.error
                        OutlinedIconButton(
                            onClick = { confirmingDelete = true },
                            enabled = !blocked,
                            modifier = Modifier.size(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant
                                    .copy(alpha = if (blocked) 0.38f else 1f),
                            ),
                            colors = IconButtonDefaults.outlinedIconButtonColors(
                                contentColor = error,
                            ),
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = deleteLabel)
                        }
                    }
                    DearbyButton(
                        onClick = {
                            if (canSave) {
                                run(onSave)
                            } else if (!blocked) {
                                missing = true
                                runCatching { contentFocus.requestFocus() }
                            }
                        },
                        size = DearbyButtonSize.Large,
                        enabled = !blocked,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (working) {
                            val saving = stringResource(R.string.profile_edit_busy)
                            CircularProgressIndicator(
                                Modifier.size(20.dp).semantics { contentDescription = saving },
                                color = OnTealFill,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(saveLabel)
                        }
                    }
                }
                if (cancel) {
                    TextButton(
                        onClick = ::cancel,
                        enabled = !blocked,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        }
    }

    if (confirmingClose) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { confirmingClose = false },
            title = { Text(stringResource(R.string.entry_sheet_discard_title)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingClose = false
                    leaving = true
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                }) { Text(stringResource(R.string.profile_edit_discard)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClose = false }) {
                    Text(stringResource(R.string.profile_edit_keep_editing))
                }
            },
        )
    }

    if (confirmingDelete && deleteLabel != null) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { confirmingDelete = false },
            title = { Text(deleteLabel) },
            text = { Text(deleteMessage ?: stringResource(R.string.entry_sheet_delete_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDelete = false
                    run(onDelete)
                }) {
                    Text(
                        stringResource(R.string.entry_sheet_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
