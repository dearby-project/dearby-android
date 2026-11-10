package io.wid.dearby.features.editproject

import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import io.wid.dearby.BuildConfig
import io.wid.dearby.entities.project.GitHubAuthorizationBody
import io.wid.dearby.entities.project.GitHubFailure
import io.wid.dearby.entities.project.GitHubRepositorySummary
import io.wid.dearby.entities.project.GitHubStep
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.entities.project.toGitHubFailure
import io.wid.dearby.entities.session.Session
import io.wid.dearby.entities.session.SessionState
import io.wid.dearby.shared.lib.constantTimeEquals
import io.wid.dearby.shared.lib.randomToken
import io.wid.dearby.shared.storage.SecureStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** 비공개 · 조직 저장소 가져오기 결과(`truncated`면 일부만 읽었다) */
data class GrantedRepositories(val items: List<GitHubRepositorySummary>, val truncated: Boolean)

data class GitHubUiState(
    /** 브라우저에 나가 있거나 콜백을 처리하는 중인 흐름. 그동안 해당 버튼을 막는다 */
    val busy: GitHubFlow? = null,
    /** 마지막 실패와 그 단계. 화면이 보였으면 [GitHubController.failureShown]으로 비운다 */
    val failure: GitHubFailure? = null,
    val failureStep: GitHubStep? = null,
    /** 가져온 비공개 · 조직 저장소. 프로젝트 시트가 닫히면 비운다 */
    val granted: GrantedRepositories? = null,
    /** 서버가 꺼 둔(503 `PROVIDER_DISABLED`) 흐름: 이 앱이 떠 있는 동안 버튼을 숨긴다 */
    val disabled: Set<GitHubFlow> = emptySet(),
) {
    /** 설정 값이 있고 서버가 꺼 두지 않았다 */
    fun available(flow: GitHubFlow): Boolean = flow !in disabled && when (flow) {
        GitHubFlow.Connect -> BuildConfig.GITHUB_CLIENT_ID.isNotEmpty()
        GitHubFlow.Grant -> BuildConfig.GITHUB_APP_CLIENT_ID.isNotEmpty()
    }
}

/**
 * 프로젝트의 GitHub 연결 · 비공개 · 조직 저장소 가져오기(서버 profile.md "GitHub 연결" · "GitHub 저장소 목록·가져오기"). 앱 범위 객체라
 * 브라우저를 다녀오는 동안 화면이 다시 만들어져도 남는다. [SignInController]의 브라우저 흐름과 같은 모양이다:
 *
 * - [start]가 verifier · state를 만들어 userId와 함께 암호화 저장소에 두고 인가 주소를 Custom Tab으로 연다.
 * - 돌아오면 MainActivity가 [complete]로 넘긴다. 대기 중인 인가가 있고 state가 같고(상수 시간 비교) 나간 때와 같은 계정일 때만 받는다.
 *   콜백 하나에 한 번 꺼내 지우므로 같은 콜백이 다시 와도 한 번만 처리하고, 앱이 시작하지 않은 콜백은 무시한다.
 * - 연결은 `POST /v1/social-links/github`(성공하면 [onConnected]: 프로필을 다시 받는다), 가져오기는 `POST …/repositories`다.
 *   가져오기 쪽은 GitHub App 설치 화면에서 PKCE 없이 바로 돌아온 code를 보내는 서버 경로를 쓰지 않는다
 *   (설치 주소에 실은 state가 설치 뒤 콜백에 그대로 오는지 서버 문서도 확인하지 못했다).
 * code · verifier는 로그에 남기지 않는다
 */
class GitHubController(
    private val projects: ProjectApi,
    private val session: Session,
    private val storage: SecureStorage,
    /** 연결에 성공했다: 프로필(소셜 링크)을 다시 받는다 */
    private val onConnected: () -> Unit,
    /** 서버가 GitHub가 연결돼 있지 않다고 답했다(다른 곳에서 끊음): 프로필을 다시 받아 줄을 맞춘다 */
    private val onDisconnected: () -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(GitHubUiState())
    val state: StateFlow<GitHubUiState> = _state.asStateFlow()

    private var awaitingBrowser = false
    private var completing = false

    /** 브라우저를 열어 인가를 시작한다. 한 번에 한 흐름만 돈다. 로그인하지 않았으면 하지 않는다 */
    fun start(flow: GitHubFlow, activity: Activity) {
        val userId = (session.state.value as? SessionState.SignedIn)?.userId ?: return
        val clientId = when (flow) {
            GitHubFlow.Connect -> BuildConfig.GITHUB_CLIENT_ID
            GitHubFlow.Grant -> BuildConfig.GITHUB_APP_CLIENT_ID
        }
        if (clientId.isEmpty() || _state.value.busy != null) return
        _state.update { it.copy(busy = flow, failure = null, failureStep = null) }
        scope.launch {
            try {
                val pending = PendingGitHub(userId, flow, randomToken(), randomToken())
                withContext(Dispatchers.IO) {
                    storage.write(PENDING_KEY, json.encodeToString(pending))
                }
                val url = GitHubAuthorization.authorizeUrl(
                    flow,
                    clientId,
                    pending.state,
                    pending.verifier,
                )
                CustomTabsIntent.Builder().setShowTitle(true).build()
                    .launchUrl(activity, url.toString().toUri())
                awaitingBrowser = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: ActivityNotFoundException) {
                withContext(Dispatchers.IO) { storage.write(PENDING_KEY, null) }
                fail(GitHubFailure.NoBrowser, flow.step())
            } catch (e: Exception) {
                withContext(Dispatchers.IO) { storage.write(PENDING_KEY, null) }
                fail(GitHubFailure.Generic, flow.step())
            }
        }
    }

    /**
     * MainActivity가 받은 `dearby://social-links/github` 콜백. 모양은 DeepLink가 이미 확인했다([code]와 [error] 중 하나만 있다).
     * 1회용 code가 든 값이라 객체로 들고 다니지 않고 로그에 남기지 않는다
     */
    fun complete(code: String?, state: String, error: String?) {
        val pending = takePending(state) ?: return
        // 나간 사이 로그아웃했거나 다른 계정이 되었으면 버린다(앞 계정의 인가가 뒤 계정에 붙지 않게)
        val now = (session.state.value as? SessionState.SignedIn)?.userId
        if (now != pending.userId) {
            _state.update { it.copy(busy = null) }
            awaitingBrowser = false
            return
        }
        when {
            code != null -> exchange(pending, code)
            error == "access_denied" -> cancelled()
            else -> fail(GitHubFailure.NotCompleted, pending.flow.step())
        }
    }

    private fun exchange(pending: PendingGitHub, code: String) {
        completing = true
        _state.update { it.copy(busy = pending.flow, failure = null, failureStep = null) }
        scope.launch {
            val body =
                GitHubAuthorizationBody(code, pending.verifier, GitHubAuthorization.REDIRECT_URI)
            try {
                when (pending.flow) {
                    GitHubFlow.Connect -> {
                        projects.connectGitHub(body)
                        _state.update { it.copy(busy = null) }
                        onConnected()
                    }

                    GitHubFlow.Grant -> {
                        val page = projects.grantedRepositories(body)
                        _state.update {
                            it.copy(
                                busy = null,
                                granted = GrantedRepositories(page.items, page.truncated),
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val step = if (pending.flow ==
                    GitHubFlow.Connect
                ) {
                    GitHubStep.Connect
                } else {
                    GitHubStep.Grant
                }
                val failure = e.toGitHubFailure(step)
                _state.update {
                    it.copy(
                        busy = null,
                        failure = failure,
                        disabled = if (failure ==
                            GitHubFailure.ProviderDisabled
                        ) {
                            it.disabled + pending.flow
                        } else {
                            it.disabled
                        },
                        granted = if (failure == GitHubFailure.NotConnected) null else it.granted,
                    )
                }
                if (failure == GitHubFailure.NotConnected) onDisconnected()
            } finally {
                completing = false
                awaitingBrowser = false
            }
        }
    }

    /**
     * 앱 화면이 다시 보일 때(MainActivity.onResume). 브라우저를 닫고 콜백 없이 돌아왔으면 버튼을 다시 쓸 수 있게 한다.
     * 콜백은 onNewIntent에서 onResume보다 먼저 들어오므로 그때는 [completing]이 이미 켜져 있다
     */
    fun onResume() {
        if (awaitingBrowser && !completing) {
            awaitingBrowser = false
            _state.update { it.copy(busy = null) }
        }
    }

    fun failureShown() = _state.update { it.copy(failure = null, failureStep = null) }

    /** 프로젝트 시트가 닫혔다: 가져온 저장소 목록을 비운다 */
    fun resetGrant() = _state.update { it.copy(granted = null) }

    /** 서버가 GitHub가 연결돼 있지 않다고 답했다는 것을 화면이 알았다: 목록은 낡았다 */
    fun noteDisconnected() {
        resetGrant()
        onDisconnected()
    }

    /** 로그아웃: 앞 계정의 가져온 목록과 대기 중인 인가를 비운다 */
    fun clear() {
        awaitingBrowser = false
        completing = false
        _state.value = GitHubUiState(disabled = _state.value.disabled)
        scope.launch(Dispatchers.IO) { storage.write(PENDING_KEY, null) }
    }

    private fun cancelled() {
        awaitingBrowser = false
        _state.update { it.copy(busy = null) }
    }

    private fun fail(failure: GitHubFailure, step: GitHubStep) {
        awaitingBrowser = false
        _state.update { it.copy(busy = null, failure = failure, failureStep = step) }
    }

    private fun GitHubFlow.step() = if (this ==
        GitHubFlow.Connect
    ) {
        GitHubStep.Connect
    } else {
        GitHubStep.Grant
    }

    // 대기 중인 인가가 있고 state가 같으면 꺼내면서 지운다(같은 콜백이 다시 와도 한 번만 처리). 아니면 건드리지 않고 null
    private fun takePending(state: String): PendingGitHub? {
        val pending = storage.read(PENDING_KEY)
            ?.let { runCatching { json.decodeFromString<PendingGitHub>(it) }.getOrNull() }
            ?: return null
        if (!constantTimeEquals(pending.state, state)) return null
        storage.write(PENDING_KEY, null)
        return pending
    }

    private companion object {
        const val PENDING_KEY = "pendingGitHub"
    }
}
