package io.wid.dearby.features.changehandle

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.profile.HANDLE_MAX_LENGTH
import io.wid.dearby.entities.profile.HandleCheck
import io.wid.dearby.entities.profile.HandleChecker
import io.wid.dearby.entities.profile.HandleProblemException
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.shared.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val HANDLE = "handle"

data class ChangeHandleUiState(
    val check: HandleCheck = HandleCheck.Empty,
    val saving: Boolean = false,
    /** 저장이 실패한 까닭(서버가 준 문장). 빈 문자열이면 문장 없이 실패했다 */
    val failure: String? = null,
    /** 바꾼 결과. 시트를 내린 뒤 알리고 [ChangeHandleViewModel.changedHandled]로 비운다 */
    val changed: MyProfile? = null,
)

/**
 * 핸들 바꾸기 시트의 입력과 저장. 입력은 [SavedStateHandle]에 두어 프로세스가 다시 만들어져도 남기고, 쓸 수 있는지 묻는 일은
 * [HandleChecker]가 맡는다. 시트를 열 때마다 새 키로 만들어진다
 */
class ChangeHandleViewModel(
    private val saved: SavedStateHandle,
    current: String,
    private val profiles: ProfileApi,
) : ViewModel() {
    private val rest = MutableStateFlow(ChangeHandleUiState())
    private val checker = HandleChecker(viewModelScope, profiles, current)

    // 입력 칸 값은 연산자를 거치지 않고 StateFlow 그대로 내보낸다
    val handle: StateFlow<String> = saved.getStateFlow(HANDLE, current)
    val uiState: StateFlow<ChangeHandleUiState> = combine(rest, checker.check) { rest, check ->
        rest.copy(check = check)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, rest.value)

    init {
        // 처음 값(프로세스가 다시 만들어졌을 때 남은 값 포함)을 한 번 확인한다
        checker.onHandleChange(handle.value)
    }

    fun onHandleChange(text: String) {
        val next = text.lowercase().take(HANDLE_MAX_LENGTH)
        saved[HANDLE] = next
        checker.onHandleChange(next)
        rest.update { it.copy(failure = null) }
    }

    fun save() {
        rest.update { it.copy(saving = true, failure = null) }
        viewModelScope.launch {
            try {
                val changed = profiles.changeHandle(saved.get<String>(HANDLE).orEmpty())
                rest.update { it.copy(changed = changed) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HandleProblemException) {
                checker.report(e.check)
            } catch (e: ApiException) {
                rest.update { it.copy(failure = e.detail ?: "") }
            } catch (_: Exception) {
                rest.update { it.copy(failure = "") }
            } finally {
                rest.update { it.copy(saving = false) }
            }
        }
    }

    fun changedHandled() = rest.update { it.copy(changed = null) }
}
