package io.wid.dearby.views.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.shared.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 알림창으로 알릴 실패. 문장은 화면이 만든다([detail]이 null이면 "잠시 뒤 다시 시도") */
sealed interface AccountNotice {
    /** 마지막 로그인 수단이라 끊을 수 없다(409 LAST_SIGN_IN_METHOD) */
    data object UnlinkLast : AccountNotice

    data class UnlinkFailed(val detail: String?) : AccountNotice

    data class DeleteFailed(val detail: String?) : AccountNotice
}

data class AccountSettingsUiState(
    /** 로그인 해제 · 탈퇴 요청이 가는 중(입력을 막는다) */
    val working: Boolean = false,
    val notice: AccountNotice? = null,
)

/**
 * 계정 화면의 로그인 해제와 탈퇴. 요청은 앱 그래프가 가진 함수를 받으며, 모델이 화면보다 오래 살 수 있으므로
 * 그 함수들은 화면(컴포지션)의 값을 잡지 않아야 한다
 */
class AccountSettingsViewModel(
    private val unlink: suspend (provider: String) -> Unit,
    private val refreshIdentities: suspend () -> Unit,
    private val delete: suspend () -> Unit,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AccountSettingsUiState())
    val uiState: StateFlow<AccountSettingsUiState> = _uiState.asStateFlow()

    fun onUnlink(provider: String) = launchRequest(
        onApiError = { e ->
            // 낡은 목록이 원인일 수 있다(마지막 수단 409 · 이미 끊김 404). 다시 받아 맞춘다
            refreshIdentities()
            when {
                e.status == 409 && e.code == "LAST_SIGN_IN_METHOD" -> AccountNotice.UnlinkLast
                e.status == 404 -> null
                else -> AccountNotice.UnlinkFailed(e.detail)
            }
        },
        onOtherError = AccountNotice.UnlinkFailed(null),
    ) { unlink(provider) }

    // 성공하면 로그아웃되어 화면이 닫힌다
    fun onDelete() = launchRequest(
        onApiError = { e -> AccountNotice.DeleteFailed(e.detail) },
        onOtherError = AccountNotice.DeleteFailed(null),
    ) { delete() }

    fun noticeShown() = _uiState.update { it.copy(notice = null) }

    private fun launchRequest(
        onApiError: suspend (ApiException) -> AccountNotice?,
        onOtherError: AccountNotice,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(working = true) }
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                onApiError(e)?.let { notice -> _uiState.update { it.copy(notice = notice) } }
            } catch (_: Exception) {
                _uiState.update { it.copy(notice = onOtherError) }
            } finally {
                _uiState.update { it.copy(working = false) }
            }
        }
    }
}
