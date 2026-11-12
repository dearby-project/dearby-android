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

private const val OPENED = "opened"
private const val CURRENT = "current"
private const val HANDLE = "handle"

data class ChangeHandleUiState(
    /** 연 때의 핸들(내 핸들이라 확인하지 않고 바꾸기도 꺼 둔다) */
    val current: String = "",
    val check: HandleCheck = HandleCheck.Empty,
    val saving: Boolean = false,
    /** 저장이 실패한 까닭(서버가 준 문장). 빈 문자열이면 문장 없이 실패했다 */
    val failure: String? = null,
    /** 바꾼 결과. 시트를 내린 뒤 알리고 [ChangeHandleViewModel.changedHandled]로 비운다 */
    val changed: MyProfile? = null,
) {
    /** 저장 중이거나 저장이 끝나 시트가 내려가는 동안(닫기 · 다시 저장을 막는다) */
    val busy: Boolean get() = saving || changed != null
}

/**
 * 핸들 바꾸기 시트의 입력과 저장. 시트는 설정 화면 안에서 조건부로 그려져 이 모델이 시트보다 오래 사므로, 시트를 열 때 [open]이
 * 연 때의 핸들로 채우고(이미 열려 있으면 그대로) 닫힐 때 [reset]이 비운다. 입력은 [SavedStateHandle]에 두어 프로세스가 다시 만들어져도
 * 남기고, 쓸 수 있는지 묻는 일은 [HandleChecker]가 맡는다
 */
class ChangeHandleViewModel(
    private val saved: SavedStateHandle,
    private val profiles: ProfileApi,
) : ViewModel() {
    private val rest =
        MutableStateFlow(ChangeHandleUiState(current = saved.get<String>(CURRENT).orEmpty()))
    private val checker = HandleChecker(viewModelScope, profiles)

    // 입력 칸 값은 연산자를 거치지 않고 StateFlow 그대로 내보낸다
    val handle: StateFlow<String> = saved.getStateFlow(HANDLE, "")
    val uiState: StateFlow<ChangeHandleUiState> = combine(rest, checker.check) { rest, check ->
        rest.copy(check = check)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, rest.value)

    init {
        // 프로세스가 다시 만들어졌을 때 남은 입력도 한 번 확인한다
        if (saved.get<Boolean>(OPENED) == true) {
            checker.onHandleChange(handle.value, rest.value.current)
        }
    }

    /** 시트를 열 때 연 때의 핸들로 채운다. 이미 열려 있으면(회전 · 프로세스 재생성) 그대로 둔다 */
    fun open(current: String) {
        // 시트가 닫기를 거치지 않고 빠졌으면 OPENED가 남는다: 다른 핸들로 열 때는 새로 채운다
        if (saved.get<Boolean>(OPENED) == true && saved.get<String>(CURRENT) == current) return
        saved[OPENED] = true
        saved[CURRENT] = current
        saved[HANDLE] = current
        rest.value = ChangeHandleUiState(current = current)
        checker.reset()
    }

    /** 시트가 닫힌다: 입력과 상태를 비운다 */
    fun reset() {
        saved[OPENED] = false
        saved[HANDLE] = ""
        rest.value = ChangeHandleUiState()
        checker.reset()
    }

    fun onHandleChange(text: String) {
        val next = text.lowercase().take(HANDLE_MAX_LENGTH)
        saved[HANDLE] = next
        checker.onHandleChange(next, rest.value.current)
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
