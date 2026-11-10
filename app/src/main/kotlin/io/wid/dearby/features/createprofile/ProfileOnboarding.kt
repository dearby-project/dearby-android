package io.wid.dearby.features.createprofile

import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.session.Session
import io.wid.dearby.entities.session.SessionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 내 프로필이 있는지. Unknown은 아직 묻지 않았거나 묻지 못한 것 */
enum class ProfileStatus { Unknown, Exists, Missing }

/**
 * 처음 프로필 만들기(서버 profile.md "아직 없을 때"): 로그인 응답은 새 계정이어도 200이라, `GET /v1/profiles/me`가
 * 404 PROFILE_NOT_FOUND인지로 처음 가입인지 안다. 로그인 직후([checkAfterSignIn]) 프로필이 없으면 만들기 시트를 연다.
 * 새로 시작해 로그인 상태를 되찾은 것은 로그인 직후가 아니라 열지 않고, 내 프로필 탭이 [refresh]로 묻고 만들기 버튼을 보인다.
 * 로그아웃하면 잊고 시트를 닫는다
 */
class ProfileOnboarding(private val profiles: ProfileApi, session: Session) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loading: Job? = null

    // 진행 중인 확인이 끝나면 프로필이 없을 때 시트를 열지. 로그인 직후 확인과 탭의 확인이 겹쳐도 열기를 잃지 않게 합친다
    private var openWhenMissing = false

    private val _status = MutableStateFlow(ProfileStatus.Unknown)
    val status: StateFlow<ProfileStatus> = _status.asStateFlow()

    private val _sheetOpen = MutableStateFlow(false)
    val sheetOpen: StateFlow<Boolean> = _sheetOpen.asStateFlow()

    init {
        scope.launch {
            session.state.collect {
                if (it is SessionState.SignedOut) {
                    loading?.cancel()
                    openWhenMissing = false
                    _status.value = ProfileStatus.Unknown
                    _sheetOpen.value = false
                }
            }
        }
    }

    fun checkAfterSignIn() = load(openIfMissing = true)

    fun refresh() = load(openIfMissing = false)

    fun open() {
        _sheetOpen.value = true
    }

    fun close() {
        _sheetOpen.value = false
    }

    fun created() {
        _status.value = ProfileStatus.Exists
        _sheetOpen.value = false
    }

    private fun load(openIfMissing: Boolean) {
        openWhenMissing = openWhenMissing || openIfMissing
        if (loading?.isActive == true) return
        loading = scope.launch {
            val status = try {
                if (profiles.myProfile() == null) ProfileStatus.Missing else ProfileStatus.Exists
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 네트워크 오류 등. 모른 채로 두고 다음에 다시 묻는다
                ProfileStatus.Unknown
            }
            _status.value = status
            if (openWhenMissing && status == ProfileStatus.Missing) _sheetOpen.value = true
            openWhenMissing = false
        }
    }
}
