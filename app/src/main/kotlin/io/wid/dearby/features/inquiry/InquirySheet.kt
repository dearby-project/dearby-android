package io.wid.dearby.features.inquiry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.dearbySheetOutline
import kotlinx.coroutines.launch

/**
 * 지원팀 문의 시트(서버 inquiry.md, 웹 · iOS와 같은 뜻): 답장 받을 이메일과 내용을 보낸다.
 * [prefillEmail]은 프로필의 이메일 연락처이고(서버는 채워 주지 않는다), 칸을 건드리기 전까지 보인다.
 * 쓴 것이 있으면 스와이프 · 바깥 누르기 · 뒤로 가기 · 취소가 닫지 않고 한 번 묻는다(미리 채운 이메일만 있는 것은 쓴 것으로 치지 않는다).
 * 보내면 닫히고 [onSent]로 알린다
 */
@Composable
fun InquirySheet(
    inquiries: InquiryApi,
    prefillEmail: String,
    onSent: () -> Unit,
    onDismiss: () -> Unit,
) {
    val model = viewModel { InquiryViewModel(createSavedStateHandle(), inquiries) }
    val typedEmail by model.typedEmail.collectAsState()
    val content by model.content.collectAsState()
    val state by model.uiState.collectAsState()
    InquiryContent(
        email = typedEmail ?: prefillEmail,
        prefillEmail = prefillEmail,
        content = content,
        state = state,
        onEmailChange = model::onEmailChange,
        onContentChange = model::onContentChange,
        onSend = { model.send(prefillEmail) },
        onSent = onSent,
        // 시트가 닫히면 이 모델이 쥔 입력을 비운다
        onDismiss = {
            model.reset()
            onDismiss()
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InquiryContent(
    email: String,
    prefillEmail: String,
    content: String,
    state: InquiryUiState,
    onEmailChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onSend: () -> Unit,
    onSent: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var confirmingClose by remember { mutableStateOf(false) }
    // 버리기로 했거나 보냈으면 더는 막지 않는다
    var leaving by remember { mutableStateOf(false) }

    val trimmedEmail = email.trim()
    val trimmedContent = content.trim()
    val hasInput = trimmedContent.isNotEmpty() || trimmedEmail != prefillEmail.trim()
    val guarded by rememberUpdatedState(hasInput && !leaving)

    val sendingNow by rememberUpdatedState(state.sending)

    // 람다는 상태 객체만 잡아야 한다(M3가 이 람다를 시트 상태의 저장 키로 쓰므로 일반 지역 변수를 잡으면 재구성마다 상태가 새로 만들어진다)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        // 쓴 것이 있으면 내려가는 것을 막고 묻는다(스와이프 · 스크림 · 뒤로 가기가 모두 여기를 거친다)
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden && (guarded || sendingNow)) {
                // 보내는 중에는 조용히 거절하고, 쓴 것이 있으면 묻는다
                if (!sendingNow) confirmingClose = true
                false
            } else {
                true
            }
        },
    )

    // 보냈으면 시트를 내린 뒤 알린다
    if (state.sent) {
        LaunchedEffect(Unit) {
            leaving = true
            sheetState.hide()
            onSent()
            onDismiss()
        }
    }

    // 취소 버튼: 쓴 것이 있으면 묻고, 없으면 바로 내린다(프로그램이 부르는 hide()는 confirmValueChange를 거치지 않는다)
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
        modifier = dearbySheetOutline(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(
                start = DearbySpacing.gutter,
                end = DearbySpacing.gutter,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.settings_inquiry),
                style = MaterialTheme.typography.headlineMedium,
            )
            DearbyTextField(
                value = email,
                onValueChange = onEmailChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.inquiry_email)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next,
                ),
            )
            DearbyTextField(
                value = content,
                onValueChange = onContentChange,
                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                label = { Text(stringResource(R.string.inquiry_content)) },
            )
            val message = when (val p = state.problem) {
                null -> null
                InquiryProblem.EmailShape -> stringResource(R.string.inquiry_email_invalid)
                InquiryProblem.RateLimited -> stringResource(R.string.inquiry_rate_limited)
                InquiryProblem.Failed -> stringResource(R.string.inquiry_failed)
                is InquiryProblem.Server -> p.detail
            }
            if (message != null) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DearbyButton(
                    onClick = onSend,
                    enabled = trimmedEmail.isNotEmpty() && trimmedContent.isNotEmpty() &&
                        !state.sending && !state.sent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.sending) {
                        CircularProgressIndicator(
                            Modifier.height(20.dp),
                            color = OnTealFill,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            stringResource(R.string.inquiry_send),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                TextButton(
                    onClick = ::cancel,
                    enabled = !state.sending,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }

    if (confirmingClose) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { confirmingClose = false },
            title = { Text(stringResource(R.string.inquiry_discard_title)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingClose = false
                    leaving = true
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                }) { Text(stringResource(R.string.inquiry_discard)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClose = false }) {
                    Text(stringResource(R.string.inquiry_keep_writing))
                }
            },
        )
    }
}
