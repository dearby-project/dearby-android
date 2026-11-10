package io.wid.dearby.features.createprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.HANDLE_MAX_LENGTH
import io.wid.dearby.entities.profile.HandleCheck
import io.wid.dearby.entities.profile.HandleProblemException
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.profile.isHandleFormat
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val NAME_MAX_LENGTH = 30

// 입력이 이만큼 멈추면 핸들을 쓸 수 있는지 묻는다
private const val HANDLE_CHECK_DELAY_MILLIS = 300L

/**
 * 처음 프로필 만들기 바텀 시트: 핸들과 이름만 받는다(나머지는 프로필 수정에서). 핸들은 소문자로 바꿔 받고 형식이 맞을 때만 서버에 묻는다.
 * 이름은 연결된 로그인의 이름으로 미리 채운다(30자까지). 만들면 [ProfileOnboarding.created], 나중에나 바깥 누르기로 닫는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateProfileSheet(onboarding: ProfileOnboarding, profiles: ProfileApi) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var handle by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var nameTouched by rememberSaveable { mutableStateOf(false) }
    var check by remember { mutableStateOf(HandleCheck.Empty) }
    var submitting by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }

    // 이름 칸 미리 채우기. 사용자가 먼저 고치기 시작했으면 덮지 않는다
    LaunchedEffect(Unit) {
        val suggested =
            runCatching { profiles.suggestedName() }.getOrNull() ?: return@LaunchedEffect
        if (!nameTouched && name.isEmpty()) name = suggested.takeCodePoints(NAME_MAX_LENGTH)
    }

    LaunchedEffect(handle) {
        check = when {
            handle.isEmpty() -> HandleCheck.Empty

            !isHandleFormat(handle) -> HandleCheck.Invalid

            else -> {
                check = HandleCheck.Checking
                delay(HANDLE_CHECK_DELAY_MILLIS)
                try {
                    profiles.checkHandle(handle)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    HandleCheck.Failed
                }
            }
        }
    }

    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onboarding.close() }
    }

    fun submit() {
        submitting = true
        failure = null
        failed = false
        scope.launch {
            try {
                val created = profiles.create(handle, name.trim())
                sheetState.hide()
                onboarding.created(created)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HandleProblemException) {
                check = e.check
            } catch (e: ApiException) {
                failure = e.detail
                failed = true
            } catch (_: Exception) {
                failed = true
            } finally {
                submitting = false
            }
        }
    }

    val ready = check == HandleCheck.Available && name.isNotBlank() && !submitting
    val fieldColors = TextFieldDefaults.colors(
        // 입력창 면은 surfaceContainer(README "테마": 기본 칸 surfaceContainerHighest는 로고 상자 색)
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        errorContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    )

    ModalBottomSheet(onDismissRequest = onboarding::close, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.create_profile),
                style = MaterialTheme.typography.headlineMedium,
            )
            val problem = check.problemText()
            TextField(
                value = handle,
                onValueChange = { handle = it.lowercase().take(HANDLE_MAX_LENGTH) },
                modifier = Modifier.fillMaxWidth(),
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
                    imeAction = ImeAction.Next,
                ),
                colors = fieldColors,
            )
            TextField(
                value = name,
                onValueChange = {
                    nameTouched = true
                    name = it.filterNot(Char::isISOControl).takeCodePoints(NAME_MAX_LENGTH)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.create_profile_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                colors = fieldColors,
            )
            if (failed) {
                Text(
                    failure ?: stringResource(R.string.create_profile_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(
                    onClick = ::submit,
                    enabled = ready,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealFill,
                        contentColor = OnTealFill,
                    ),
                ) {
                    Text(
                        stringResource(R.string.create_profile_submit),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                TextButton(onClick = ::close, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.create_profile_later))
                }
            }
        }
    }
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

// 서버는 글자 수를 유니코드 문자(code point)로 센다(profile.md "항목")
private fun String.takeCodePoints(max: Int): String =
    if (codePointCount(0, length) <= max) this else substring(0, offsetByCodePoints(0, max))
