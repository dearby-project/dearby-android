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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.takeCodePoints
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.dearbyTextFieldColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val EMAIL_MAX_LENGTH = 254
private const val CONTENT_MAX_LENGTH = 2000

// 서버는 모양만 본다: 공백과 @가 없는 앞부분, @, 점이 든 도메인(inquiry.md). 나머지 검사는 서버의 400과 detail에 맡긴다
private val EmailShape = Regex("""[^\s@]+@[^\s@]+\.[^\s@]+""")

private sealed interface Problem {
    data object EmailShape : Problem

    data object RateLimited : Problem

    data object Failed : Problem

    /** 서버가 준 사용자에게 보여도 되는 문장(400) */
    data class Server(val detail: String) : Problem
}

/**
 * 지원팀 문의 시트(서버 inquiry.md, 웹 · iOS와 같은 뜻): 답장 받을 이메일과 내용을 보낸다.
 * [prefillEmail]은 프로필의 이메일 연락처이고(서버는 채워 주지 않는다), 칸을 건드리기 전까지 보인다.
 * 쓴 것이 있으면 스와이프 · 바깥 누르기 · 뒤로 가기 · 취소가 닫지 않고 한 번 묻는다(미리 채운 이메일만 있는 것은 쓴 것으로 치지 않는다).
 * 보내면 닫히고 [onSent]로 알린다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InquirySheet(
    inquiries: InquiryApi,
    prefillEmail: String,
    onSent: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    // null이면 이메일 칸을 아직 건드리지 않아 미리 채운 값을 보인다
    var typedEmail by rememberSaveable { mutableStateOf<String?>(null) }
    var content by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<Problem?>(null) }
    var confirmingClose by remember { mutableStateOf(false) }
    // 버리기로 했거나 보냈으면 더는 막지 않는다
    var leaving by remember { mutableStateOf(false) }

    val email = (typedEmail ?: prefillEmail).trim()
    val trimmedContent = content.trim()
    val hasInput = trimmedContent.isNotEmpty() || email != prefillEmail.trim()
    val guarded by rememberUpdatedState(hasInput && !leaving)

    val sendingNow by rememberUpdatedState(sending)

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

    fun send() {
        if (!EmailShape.matches(email)) {
            problem = Problem.EmailShape
            return
        }
        sending = true
        problem = null
        scope.launch {
            try {
                inquiries.send(email, trimmedContent)
                leaving = true
                sheetState.hide()
                onSent()
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                problem = when {
                    e.status == 429 -> Problem.RateLimited
                    e.status == 400 && e.detail != null -> Problem.Server(e.detail)
                    else -> Problem.Failed
                }
            } catch (_: Exception) {
                problem = Problem.Failed
            } finally {
                sending = false
            }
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

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.settings_inquiry),
                style = MaterialTheme.typography.headlineMedium,
            )
            TextField(
                value = typedEmail ?: prefillEmail,
                onValueChange = {
                    typedEmail = it.take(EMAIL_MAX_LENGTH)
                    problem = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.inquiry_email)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next,
                ),
                colors = dearbyTextFieldColors(),
            )
            TextField(
                value = content,
                onValueChange = {
                    content = it.takeCodePoints(CONTENT_MAX_LENGTH)
                    problem = null
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                label = { Text(stringResource(R.string.inquiry_content)) },
                colors = dearbyTextFieldColors(),
            )
            val message = when (val p = problem) {
                null -> null
                Problem.EmailShape -> stringResource(R.string.inquiry_email_invalid)
                Problem.RateLimited -> stringResource(R.string.inquiry_rate_limited)
                Problem.Failed -> stringResource(R.string.inquiry_failed)
                is Problem.Server -> p.detail
            }
            if (message != null) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(
                    onClick = ::send,
                    enabled = email.isNotEmpty() && trimmedContent.isNotEmpty() && !sending,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealFill,
                        contentColor = OnTealFill,
                    ),
                ) {
                    if (sending) {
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
                    enabled = !sending,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }

    if (confirmingClose) {
        AlertDialog(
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
