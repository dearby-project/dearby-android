package io.wid.dearby.features.createprofile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.profile.HandleCheck
import io.wid.dearby.entities.profile.HandleProblemException
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.takeCodePoints
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val NAME_MAX_LENGTH = 30
private const val HANDLE = "handle"
private const val NAME = "name"
private const val NAME_TOUCHED = "nameTouched"

/** 만들기가 끝났다는 신호. 시트를 내린 뒤 [ProfileOnboarding.created]로 넘기고 [CreateProfileViewModel.createdHandled]로 비운다 */
class ProfileCreated(val profile: MyProfile?)

data class CreateProfileUiState(
    val handle: String = "",
    val name: String = "",
    val check: HandleCheck = HandleCheck.Empty,
    val submitting: Boolean = false,
    val failure: String? = null,
    val failed: Boolean = false,
    val created: ProfileCreated? = null,
) {
    val ready get() = check == HandleCheck.Available && name.isNotBlank() && !submitting
}

/**
 * 프로필 만들기 시트의 상태와 일. 핸들 · 이름은 [SavedStateHandle]에 두어 프로세스가 다시 만들어져도 남긴다.
 * 시트는 NavHost 밖에서 조건부로 그려져 이 모델이 Activity보다 짧게 살지 못하므로, 시트가 닫히면([ProfileOnboarding.sheetOpen]이
 * false) 입력과 진행 중인 요청을 비우고 열릴 때마다 이름을 다시 미리 채운다
 */
class CreateProfileViewModel(
    private val saved: SavedStateHandle,
    private val profiles: ProfileApi,
    onboarding: ProfileOnboarding,
) : ViewModel() {
    private val rest = MutableStateFlow(CreateProfileUiState())
    private val nameTouched get() = saved.get<Boolean>(NAME_TOUCHED) == true
    private var work: Job? = null
    private var prefill: Job? = null

    val uiState: StateFlow<CreateProfileUiState> = combine(
        saved.getStateFlow(HANDLE, ""),
        saved.getStateFlow(NAME, ""),
        rest,
    ) { handle, name, rest -> rest.copy(handle = handle, name = name) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, CreateProfileUiState())

    init {
        viewModelScope.launch {
            onboarding.sheetOpen.collect { if (it) prefillName() else reset() }
        }
    }

    fun onHandleChange(handle: String) {
        saved[HANDLE] = handle
    }

    fun onNameChange(name: String) {
        saved[NAME_TOUCHED] = true
        saved[NAME] = name.filterNot(Char::isISOControl).takeCodePoints(NAME_MAX_LENGTH)
    }

    fun onCheckChange(check: HandleCheck) = rest.update { it.copy(check = check) }

    fun submit() {
        val state = uiState.value
        rest.update { it.copy(submitting = true, failure = null, failed = false) }
        work = viewModelScope.launch {
            try {
                val created = profiles.create(state.handle, state.name.trim())
                rest.update { it.copy(created = ProfileCreated(created)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HandleProblemException) {
                rest.update { it.copy(check = e.check) }
            } catch (e: ApiException) {
                rest.update { it.copy(failure = e.detail, failed = true) }
            } catch (_: Exception) {
                rest.update { it.copy(failed = true) }
            } finally {
                rest.update { it.copy(submitting = false) }
            }
        }
    }

    fun createdHandled() = rest.update { it.copy(created = null) }

    // 이름 칸 미리 채우기. 사용자가 먼저 고치기 시작했으면 덮지 않는다
    private fun prefillName() {
        prefill?.cancel()
        prefill = viewModelScope.launch {
            val suggested = runCatching { profiles.suggestedName() }.getOrNull() ?: return@launch
            if (!nameTouched && saved.get<String>(NAME).isNullOrEmpty()) {
                saved[NAME] = suggested.takeCodePoints(NAME_MAX_LENGTH)
            }
        }
    }

    private fun reset() {
        work?.cancel()
        prefill?.cancel()
        saved[HANDLE] = ""
        saved[NAME] = ""
        saved[NAME_TOUCHED] = false
        rest.value = CreateProfileUiState()
    }
}
