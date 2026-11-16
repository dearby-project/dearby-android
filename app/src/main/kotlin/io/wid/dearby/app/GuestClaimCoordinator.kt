package io.wid.dearby.app

import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.entities.card.ClaimNotice
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.session.Session
import io.wid.dearby.entities.session.SessionState
import io.wid.dearby.features.auth.SignInController
import io.wid.dearby.features.createprofile.ProfileOnboarding
import io.wid.dearby.shared.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 링크로 받은 게스트 이관 코드(`https://<웹>/claim#<코드>`, Android 웹의 `intent://claim…`이 여는 `dearby://claim` +
 * extra `claim_code`)를 로그인 → (프로필이 없으면) 프로필 만들기 → `POST /v1/guest/claims` `{code}` 순으로 처리한다.
 * 로그인과 프로필 만들기라는 두 기능을 잇는 일이라 app 계층에 둔다(iOS의 GuestClaimCoordinator와 같은 흐름).
 * - 코드는 이 객체의 메모리에만 있다(로그 · 저장소 · intent에 남기지 않는다). 앱 프로세스가 끝나면 함께 사라진다
 * - 로그인 시트를 로그인하지 않고 닫으면 코드를 버린다. 프로필 만들기를 만들지 않고 닫으면 실패로 알리고 버린다(웹에서 다시 누른다)
 * - 404 `PROFILE_NOT_FOUND`면 코드는 서버에 남으므로 프로필을 만든 뒤 한 번 더 보낸다
 * - 로그아웃하면 진행을 멈추고 코드를 버린다
 */
class GuestClaimCoordinator(
    private val cards: CardApi,
    private val session: Session,
    private val signIn: SignInController,
    private val onboarding: ProfileOnboarding,
    private val myProfile: MyProfileStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    // 로그인 시트를 기다리는 동안의 "로그아웃 상태"는 멈출 까닭이 아니다(처음부터 로그아웃이었다)
    private var signInSettled = false

    // 이번 코드로 프로필 만들기를 이미 열었다(다시 열지 않는다)
    private var profileAsked = false

    private val _notice = MutableStateFlow<ClaimNotice?>(null)

    /** 명함 탭이 읽어 알리고 [noticeShown]으로 비운다. [ClaimNotice.Moving]이 오면 앱이 명함 탭으로 간다 */
    val notice: StateFlow<ClaimNotice?> = _notice.asStateFlow()

    init {
        scope.launch {
            session.state.collect {
                if (it is SessionState.SignedOut && signInSettled) {
                    job?.cancel()
                    _notice.value = null
                }
            }
        }
    }

    /** 새 코드를 받았다(모양은 부른 쪽이 확인했다). 앞서 받은 코드가 있으면 새 것으로 바꾼다 */
    fun start(code: String) {
        job?.cancel()
        job = scope.launch { run(code) }
    }

    fun noticeShown() {
        _notice.value = null
    }

    private suspend fun run(code: String) {
        signInSettled = false
        if (!signIn.requireSignIn()) return
        signInSettled = true
        profileAsked = false
        // 두 번째는 404 PROFILE_NOT_FOUND(그 사이 프로필이 없어졌다) 뒤에 프로필을 다시 물어 한 번만 더 보낸다
        repeat(2) { attempt ->
            if (!ensureProfile(fresh = attempt > 0)) {
                _notice.value = ClaimNotice.Failed
                return
            }
            _notice.value = ClaimNotice.Moving
            try {
                _notice.value = ClaimNotice.Moved(cards.claimGuest(code).size)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is ApiException && e.code == "PROFILE_NOT_FOUND") return@repeat
                // 그 사이 로그아웃됐으면 알리지 않고 버린다
                _notice.value =
                    if (session.state.value is SessionState.SignedOut) null else ClaimNotice.Failed
                return
            }
        }
        _notice.value = ClaimNotice.Failed
    }

    /**
     * 프로필이 있는지 보고([fresh]면 서버에 다시 묻는다), 없으면 프로필 만들기 시트를 한 번 열어 닫힐 때까지 기다린다.
     * 프로필이 있으면 true
     */
    private suspend fun ensureProfile(fresh: Boolean): Boolean {
        val current = myProfile.state.value
        val state = if (!fresh && current is MyProfileState.Loaded) current else myProfile.load()
        if (state is MyProfileState.Loaded) return true
        if (state != MyProfileState.Missing || profileAsked) return false
        profileAsked = true
        onboarding.open()
        onboarding.sheetOpen.first { !it }
        return myProfile.state.value is MyProfileState.Loaded
    }
}
