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
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.HandleCheck
import io.wid.dearby.entities.profile.HandleProblemException
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.profile.ui.HandleField
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 핸들 바꾸기 시트(시안 ㉗-c2): 입력 + 형식 안내 한 줄 + 변경. 바꾸면 바로 저장하고 닫는다.
 * 옛 핸들은 바로 풀리고 옛 웹 주소는 이어지지 않는다(서버 profile.md "핸들 바꾸기"). 지금 핸들과 같으면 변경이 꺼져 있다.
 * 저장 때 서버가 거절한 까닭(예약어 · 사용 중)은 입력 칸 아래에 같은 방식으로 보인다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeHandleSheet(
    current: String,
    profiles: ProfileApi,
    onChanged: (MyProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    var saving by remember { mutableStateOf(false) }
    val savingNow by rememberUpdatedState(saving)
    // 저장하는 동안은 내려가지 않는다(내려가면 서버에는 반영되고 화면은 옛 핸들로 남을 수 있다)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !(it == SheetValue.Hidden && savingNow) },
    )
    val scope = rememberCoroutineScope()
    var handle by rememberSaveable { mutableStateOf(current) }
    var check by remember { mutableStateOf(HandleCheck.Empty) }
    var failure by remember { mutableStateOf<String?>(null) }

    fun save() {
        saving = true
        failure = null
        scope.launch {
            try {
                val changed = profiles.changeHandle(handle)
                onChanged(changed)
                sheetState.hide()
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: HandleProblemException) {
                check = e.check
            } catch (e: ApiException) {
                failure = e.detail ?: ""
            } catch (_: Exception) {
                failure = ""
            } finally {
                saving = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.change_handle_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            HandleField(
                handle = handle,
                onHandleChange = {
                    handle = it
                    failure = null
                },
                check = check,
                onCheckChange = { check = it },
                profiles = profiles,
                modifier = Modifier.fillMaxWidth(),
                current = current,
                imeAction = ImeAction.Done,
            )
            failure?.let {
                Text(
                    it.ifEmpty { stringResource(R.string.change_handle_failed) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(
                    onClick = ::save,
                    enabled = handle != current && check == HandleCheck.Available && !saving,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealFill,
                        contentColor = OnTealFill,
                    ),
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
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}
