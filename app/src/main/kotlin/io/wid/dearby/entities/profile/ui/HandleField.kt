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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.HANDLE_MAX_LENGTH
import io.wid.dearby.entities.profile.HandleCheck
import io.wid.dearby.shared.ui.dearbyTextFieldColors

/**
 * 핸들 입력 칸(프로필 만들기 · 핸들 바꾸기가 함께 쓴다): `@` 접두, 소문자로 받기, 쓸 수 있으면 체크 · 아니면 칸 아래 빨강 안내.
 * 값과 확인 결과([check])만 받아 그린다. 서버에 묻는 일은 [io.wid.dearby.entities.profile.HandleChecker]가 한다
 */
@Composable
fun HandleField(
    handle: String,
    onHandleChange: (String) -> Unit,
    check: HandleCheck,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Next,
) {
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
