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
import io.wid.dearby.entities.profile.ui.HandleField
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.takeCodePoints
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.dearbyTextFieldColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val NAME_MAX_LENGTH = 30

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
    ModalBottomSheet(onDismissRequest = onboarding::close, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.create_profile),
                style = MaterialTheme.typography.headlineMedium,
            )
            HandleField(
                handle = handle,
                onHandleChange = { handle = it },
                check = check,
                onCheckChange = { check = it },
                profiles = profiles,
                modifier = Modifier.fillMaxWidth(),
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
                colors = dearbyTextFieldColors(),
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
