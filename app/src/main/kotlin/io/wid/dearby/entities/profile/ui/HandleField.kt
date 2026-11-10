package io.wid.dearby.entities.profile.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.HANDLE_MAX_LENGTH
import io.wid.dearby.entities.profile.HandleCheck
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.profile.isHandleFormat
import io.wid.dearby.shared.ui.dearbyTextFieldColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

// 입력이 이만큼 멈추면 핸들을 쓸 수 있는지 묻는다
private const val HANDLE_CHECK_DELAY_MILLIS = 300L

/**
 * 핸들 입력 칸(프로필 만들기 · 핸들 바꾸기가 함께 쓴다): `@` 접두, 소문자로 받기, 형식이 맞을 때만 서버에 묻기,
 * 쓸 수 있으면 체크 · 아니면 칸 아래 빨강 안내. 결과는 [onCheckChange]로 올린다(저장 때 서버가 거절한 까닭도
 * 부모가 같은 자리에 올려 보인다). [current]는 이미 내 핸들인 값이라 묻지 않고 비운다(서버는 내 핸들에 사용 가능이라 답한다)
 */
@Composable
fun HandleField(
    handle: String,
    onHandleChange: (String) -> Unit,
    check: HandleCheck,
    onCheckChange: (HandleCheck) -> Unit,
    profiles: ProfileApi,
    modifier: Modifier = Modifier,
    current: String? = null,
    imeAction: ImeAction = ImeAction.Next,
) {
    LaunchedEffect(handle) {
        onCheckChange(
            when {
                handle.isEmpty() || handle == current -> HandleCheck.Empty

                !isHandleFormat(handle) -> HandleCheck.Invalid

                else -> {
                    onCheckChange(HandleCheck.Checking)
                    delay(HANDLE_CHECK_DELAY_MILLIS)
                    try {
                        profiles.checkHandle(handle)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        HandleCheck.Failed
                    }
                }
            },
        )
    }
    val problem = check.problemText()
    TextField(
        value = handle,
        onValueChange = { onHandleChange(it.lowercase().take(HANDLE_MAX_LENGTH)) },
        modifier = modifier,
        label = { Text(stringResource(R.string.create_profile_handle)) },
        prefix = { Text("@") },
        trailingIcon = {
            when (check) {
                HandleCheck.Available -> Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = stringResource(R.string.handle_available),
                    tint = MaterialTheme.colorScheme.primary,
                )

                HandleCheck.Checking -> CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                )

                else -> Unit
            }
        },
        supportingText = { Text(problem ?: stringResource(R.string.handle_hint)) },
        isError = problem != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = imeAction,
        ),
        colors = dearbyTextFieldColors(),
    )
}

// 칸 아래를 빨강으로 바꿀 까닭. 형식이 틀리면 형식 안내를 빨강으로 보인다
@Composable
private fun HandleCheck.problemText(): String? = when (this) {
    HandleCheck.Invalid -> stringResource(R.string.handle_hint)
    HandleCheck.Reserved -> stringResource(R.string.handle_reserved)
    HandleCheck.Taken -> stringResource(R.string.handle_taken)
    HandleCheck.Failed -> stringResource(R.string.handle_check_failed)
    else -> null
}
