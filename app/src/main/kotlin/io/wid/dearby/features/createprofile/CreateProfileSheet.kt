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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.profile.HandleCheck
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.profile.ui.HandleField
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.dearbyTextFieldColors
import kotlinx.coroutines.launch

/**
 * 처음 프로필 만들기 바텀 시트: 핸들과 이름만 받는다(나머지는 프로필 수정에서). 핸들은 소문자로 바꿔 받고 형식이 맞을 때만 서버에 묻는다.
 * 이름은 연결된 로그인의 이름으로 미리 채운다(30자까지). 만들면 [ProfileOnboarding.created], 나중에나 바깥 누르기로 닫는다.
 * 상태와 일은 [CreateProfileViewModel]이 맡고 이 진입 Composable만 닿는다
 */
@Composable
fun CreateProfileSheet(onboarding: ProfileOnboarding, profiles: ProfileApi) {
    val model = viewModel { CreateProfileViewModel(createSavedStateHandle(), profiles, onboarding) }
    val handle by model.handle.collectAsState()
    val name by model.name.collectAsState()
    val state by model.uiState.collectAsState()
    CreateProfileContent(
        handle = handle,
        name = name,
        state = state,
        profiles = profiles,
        onHandleChange = model::onHandleChange,
        onNameChange = model::onNameChange,
        onCheckChange = model::onCheckChange,
        onSubmit = model::submit,
        onCreated = { onboarding.created(it.profile) },
        onCreatedHandled = model::createdHandled,
        onClose = onboarding::close,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateProfileContent(
    handle: String,
    name: String,
    state: CreateProfileUiState,
    profiles: ProfileApi,
    onHandleChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onCheckChange: (HandleCheck) -> Unit,
    onSubmit: () -> Unit,
    onCreated: (ProfileCreated) -> Unit,
    onCreatedHandled: () -> Unit,
    onClose: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // 만들어진 뒤 시트가 내려가는 동안 다시 눌리지 않게 created도 본다
    val ready = state.check == HandleCheck.Available && name.isNotBlank() &&
        !state.submitting && state.created == null

    // 만들어졌으면 시트를 내린 뒤 알린다
    state.created?.let { created ->
        LaunchedEffect(created) {
            sheetState.hide()
            onCreatedHandled()
            onCreated(created)
        }
    }

    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onClose() }
    }

    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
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
                onHandleChange = onHandleChange,
                check = state.check,
                onCheckChange = onCheckChange,
                profiles = profiles,
                modifier = Modifier.fillMaxWidth(),
            )
            TextField(
                value = name,
                onValueChange = onNameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.create_profile_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                colors = dearbyTextFieldColors(),
            )
            if (state.failed) {
                Text(
                    state.failure ?: stringResource(R.string.create_profile_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(
                    onClick = onSubmit,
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
