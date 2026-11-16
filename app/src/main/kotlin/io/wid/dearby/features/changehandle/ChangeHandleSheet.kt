package io.wid.dearby.features.changehandle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.profile.HandleCheck
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.profile.ui.HandleField
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.dearbySheetOutline
import kotlinx.coroutines.launch

/**
 * 핸들 바꾸기 시트(시안 ㉗-c2): 입력 + 형식 안내 한 줄 + 변경. 바꾸면 바로 저장하고 닫는다.
 * 옛 핸들은 바로 풀리고 옛 웹 주소는 이어지지 않는다(서버 profile.md "핸들 바꾸기"). 지금 핸들과 같으면 변경이 꺼져 있다.
 * 저장 때 서버가 거절한 까닭(예약어 · 사용 중)은 입력 칸 아래에 같은 방식으로 보인다. 입력과 저장은 [ChangeHandleViewModel]이 맡고
 * 이 진입 Composable만 닿는다
 */
@Composable
fun ChangeHandleSheet(
    current: String,
    profiles: ProfileApi,
    onChanged: (MyProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    val model = viewModel { ChangeHandleViewModel(createSavedStateHandle(), profiles) }
    // 시트를 열 때 연 때의 핸들로 채운다(회전 · 프로세스 재생성에서는 그대로 둔다)
    remember(model) { model.open(current) }
    val handle by model.handle.collectAsState()
    val state by model.uiState.collectAsState()
    ChangeHandleContent(
        handle = handle,
        state = state,
        onHandleChange = model::onHandleChange,
        onSave = model::save,
        onChanged = onChanged,
        onChangedHandled = model::changedHandled,
        // 시트가 닫히면 이 모델이 쥔 입력을 비운다
        onDismiss = {
            model.reset()
            onDismiss()
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangeHandleContent(
    handle: String,
    state: ChangeHandleUiState,
    onHandleChange: (String) -> Unit,
    onSave: () -> Unit,
    onChanged: (MyProfile) -> Unit,
    onChangedHandled: () -> Unit,
    onDismiss: () -> Unit,
) {
    val savingNow by rememberUpdatedState(state.busy)
    // 저장하는 동안은 내려가지 않는다(내려가면 서버에는 반영되고 화면은 옛 핸들로 남을 수 있다)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !(it == SheetValue.Hidden && savingNow) },
    )
    val scope = rememberCoroutineScope()

    // 바뀌었으면 알리고 시트를 내린다
    state.changed?.let { changed ->
        LaunchedEffect(changed) {
            onChanged(changed)
            sheetState.hide()
            onChangedHandled()
            onDismiss()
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
                stringResource(R.string.change_handle_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            HandleField(
                handle = handle,
                onHandleChange = onHandleChange,
                check = state.check,
                modifier = Modifier.fillMaxWidth(),
                imeAction = ImeAction.Done,
            )
            state.failure?.let {
                Text(
                    it.ifEmpty { stringResource(R.string.change_handle_failed) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DearbyButton(
                    onClick = onSave,
                    enabled = handle != state.current && state.check == HandleCheck.Available &&
                        !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.change_handle_submit),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                TextButton(
                    onClick = {
                        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                    },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}
