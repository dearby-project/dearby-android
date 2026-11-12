package io.wid.dearby.views.userprofile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.profile.PublicProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UserProfileUiState {
    data object Loading : UserProfileUiState

    data class Found(val profile: PublicProfile) : UserProfileUiState

    data object NotFound : UserProfileUiState

    data object Failed : UserProfileUiState
}

/**
 * 다른 사람의 공개 프로필 하나를 불러온다(로그인 없이도 열 수 있는 경로라 Bearer를 붙이지 않는다). 화면이 처음 열릴 때 한 번
 * 묻고, 실패하면 [retry]로 다시 묻는다. 회전해도 받은 프로필은 남는다
 */
class UserProfileViewModel(private val handle: String, private val profiles: ProfileApi) :
    ViewModel() {
    private val _uiState = MutableStateFlow<UserProfileUiState>(UserProfileUiState.Loading)
    val uiState: StateFlow<UserProfileUiState> = _uiState.asStateFlow()
    private var load: Job? = null

    init {
        load()
    }

    fun retry() = load()

    private fun load() {
        load?.cancel()
        load = viewModelScope.launch {
            _uiState.value = UserProfileUiState.Loading
            _uiState.value = try {
                profiles.publicProfile(handle)?.let(UserProfileUiState::Found)
                    ?: UserProfileUiState.NotFound
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                UserProfileUiState.Failed
            }
        }
    }
}
