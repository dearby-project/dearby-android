package io.wid.dearby.views.jobedit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.profile.EmploymentStatus
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileEditing
import io.wid.dearby.entities.profile.ProfilePatch
import io.wid.dearby.entities.profile.ProfileSaveFailure
import io.wid.dearby.features.editprofile.runSave
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 직업 화면의 상태: 지금 상태 · 공개 바꾸기가 실패한 까닭(화면이 대화상자로 알리고 [JobViewModel.failureShown]으로 비운다) */
data class JobUiState(val failure: ProfileSaveFailure? = null)

/**
 * 직업 화면의 바로 저장하는 것들: 지금 상태와 직업 공개. 현직업 · 희망 직무는 줄을 누르면 열리는 시트가 저장한다.
 * 다른 저장이 가는 중이면 무시한다(화면도 [MyProfileStore.updating] 동안 입력을 막는다)
 */
class JobViewModel(private val store: MyProfileStore) : ViewModel() {
    private val state = MutableStateFlow(JobUiState())
    val uiState: StateFlow<JobUiState> = state.asStateFlow()

    /** 지금 상태를 바로 바꾼다(null이면 비운다). 무직으로 바꾸면 현직업도 함께 지운다 */
    fun changeEmployment(status: EmploymentStatus?) =
        save { update { ProfileEditing.settingEmployment(status, it) } }

    /** 구직 중을 바로 켜고 끈다(지금 상태가 무엇이든 된다) */
    fun changeSeeking(seeking: Boolean) = save { update { ProfilePatch(jobSeeking = seeking) } }

    /** 직업(지금 상태 · 현직업 · 희망 직무 · 구직 중)의 공개를 바로 바꾼다 */
    fun changePublic(isPublic: Boolean) = save { update { ProfilePatch(jobPublic = isPublic) } }

    fun failureShown() = state.update { it.copy(failure = null) }

    private fun save(block: suspend MyProfileStore.() -> Unit) {
        if (store.updating.value) return
        state.update { it.copy(failure = null) }
        viewModelScope.launch {
            store.runSave(onFailure = { failure ->
                state.update { it.copy(failure = failure) }
            }, block)
        }
    }
}
