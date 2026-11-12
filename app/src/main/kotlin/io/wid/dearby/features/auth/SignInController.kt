package io.wid.dearby.features.auth

import android.app.Activity
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import io.wid.dearby.BuildConfig
import io.wid.dearby.entities.session.Session
import io.wid.dearby.entities.session.SessionState
import io.wid.dearby.entities.session.TokenPair
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.constantTimeEquals
import io.wid.dearby.shared.lib.randomToken
import io.wid.dearby.shared.lib.sha256Base64Url
import io.wid.dearby.shared.storage.SecureStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 로그인 제공자. 시트의 버튼 순서이기도 하다(Android 관례로 Google 먼저) */
enum class SignInProvider { Google, Apple, Discord }

/** 로그인 시트에 보일 실패. 취소는 실패가 아니라 조용히 돌아온다 */
sealed interface SignInError {
    /** 서버가 준 사용자에게 보여도 되는 문장 */
    data class Server(val detail: String) : SignInError

    data object Generic : SignInError

    data object NoBrowser : SignInError
}

/** 연결(설정 › 계정)에 보일 실패. 취소는 실패가 아니라 조용히 돌아온다 */
sealed interface LinkError {
    /** 서버가 준 사용자에게 보여도 되는 문장 */
    data class Server(val detail: String) : LinkError

    /** 서버가 이 제공자를 꺼 뒀다(503 PROVIDER_DISABLED) */
    data object Unavailable : LinkError

    data object Generic : LinkError

    data object NoBrowser : LinkError
}

/** 연결 흐름의 상태. 로그인 시트의 [SignInUiState]와 따로 둬서 연결이 로그인 시트를 열지 않는다 */
data class LinkUiState(
    /** 진행 중인 제공자. 그동안 설정 화면이 줄을 막는다 */
    val busy: SignInProvider? = null,
    val error: LinkError? = null,
)

data class SignInUiState(
    val open: Boolean = false,
    /** 진행 중인 제공자. 그동안 버튼을 막는다 */
    val busy: SignInProvider? = null,
    val error: SignInError? = null,
    /** 설정 값이 없거나 서버가 꺼 둔(503 PROVIDER_DISABLED) 제공자 */
    val hidden: Set<SignInProvider> = emptySet(),
    /** 로그인했다. 시트는 이것을 보고 닫힌다 */
    val signedIn: Boolean = false,
) {
    val providers: List<SignInProvider> get() = SignInProvider.entries.filter { it !in hidden }
}

/**
 * 로그인 시트의 상태와 제공자별 흐름(서버 auth.md, README "로그인"). 앱 범위 객체라 화면 회전 · 브라우저를 다녀오는 동안에도 남는다.
 *
 * - Google: 서버 nonce → Credential Manager(Sign in with Google) → ID 토큰과 nonce를 서버로
 * - Apple: verifier를 만들어 해시를 서버에 맡기고 받은 애플 인가 주소를 Custom Tab으로 연다. 서버 콜백이 `dearby://auth/apple?code=`로
 *   돌려보내면 [completeApple]이 code와 verifier로 로그인한다
 * - 디스코드: PKCE(verifier · S256 challenge)와 state로 디스코드 인가 주소를 Custom Tab으로 연다. 돌아오면 [completeDiscord]가
 *   state를 확인한 뒤 code와 verifier로 로그인한다
 *
 * 설정 › 계정의 연결([link])은 같은 증표 받기를 쓰고 교환만 다르다: 로그인 상태에서 `POST /v1/identities/{google|apple-web|discord}`(204)로
 * 보내고 세션은 건드리지 않는다. 연결 상태는 [link] 흐름으로 따로 내보내고 로그인 시트는 열지 않는다. 한 번에 한 흐름만 돈다.
 *
 * 브라우저 흐름의 verifier · state는 [PendingSignIn]으로 암호화 저장소에 둔다(브라우저에 있는 동안 앱 프로세스가 끝나도 이어지게).
 * 콜백 하나에 한 번 꺼내 지우고, 다음 로그인 시작이 덮어쓴다. 만료는 서버가 판단한다(결과 code가 만료됐으면 401). 대기 중인 로그인이 없거나 맞지 않는 콜백은 무시한다(다른 앱이 보낸 위조일 수 있다).
 * 로그인 요청에는 Bearer를 붙이지 않는다(authenticated = false). code · 토큰은 로그에 남기지 않는다
 */
class SignInController(
    private val api: ApiClient,
    private val session: Session,
    private val storage: SecureStorage,
    private val onSignedIn: () -> Unit,
    private val onLinked: () -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(SignInUiState(hidden = unconfigured()))
    val state: StateFlow<SignInUiState> = _state.asStateFlow()

    private val _link = MutableStateFlow(LinkUiState())
    val link: StateFlow<LinkUiState> = _link.asStateFlow()

    // 브라우저(Custom Tab)를 열고 콜백을 기다리는 중인지, 받은 콜백으로 로그인하는 중인지
    private var awaitingBrowser = false
    private var completing = false

    fun open() = _state.update { it.copy(open = true, error = null, signedIn = false) }

    /**
     * 로그인이 필요한 동작(담기 · 참여하기 · 팔로우 · 교환) 앞에서 부른다. 로그인했으면 바로 true, 아니면 시트를 열고
     * 로그인하면 true, 로그인 없이 시트가 닫히면 false를 돌려준다. 쓸 수 있는 제공자가 없으면 시트를 열지 않고 false다.
     * 부른 쪽(화면의 ViewModel)이 자기 범위에서 기다렸다가 true면 원래 동작을 이어 간다. 이 객체는 그 동작을 쥐지 않는다
     * (화면이 사라지면 기다림도 함께 취소되고, 앱 프로세스가 끝나면 이어 가지 않는다)
     */
    suspend fun requireSignIn(): Boolean {
        if (session.state.value is SessionState.SignedIn) return true
        if (_state.value.providers.isEmpty()) return false
        open()
        return combine(session.state, _state) { signedIn, sheet ->
            when {
                signedIn is SessionState.SignedIn -> true
                !sheet.open -> false
                else -> null
            }
        }.filterNotNull().first()
    }

    /** 시트가 닫힌 뒤(닫힘 애니메이션까지 끝난 뒤) 부른다. 진행 중인 로그인은 그대로 이어진다 */
    fun dismissed() = _state.update { it.copy(open = false, error = null, signedIn = false) }

    fun signIn(provider: SignInProvider, activity: Activity) =
        start(provider, activity, link = false)

    /** 설정 › 계정에서 다른 로그인 수단을 연결한다. 결과는 [link]로 나오고 성공하면 [onLinked]를 부른다 */
    fun link(provider: SignInProvider, activity: Activity) = start(provider, activity, link = true)

    /** 화면이 연결 실패를 보였으면 비운다 */
    fun linkErrorShown() = _link.update { it.copy(error = null) }

    private fun start(provider: SignInProvider, activity: Activity, link: Boolean) {
        if (_state.value.busy != null || _link.value.busy != null) return
        if (link) {
            _link.update { LinkUiState(busy = provider) }
        } else {
            _state.update { it.copy(busy = provider, error = null) }
        }
        scope.launch {
            try {
                // 전에 버려진 브라우저 로그인이 남아 있으면 지운다(늦게 온 그 콜백이 이번 로그인에 끼어들지 않게)
                withContext(Dispatchers.IO) { storage.write(PENDING_KEY, null) }
                when (provider) {
                    SignInProvider.Google -> google(activity, link)
                    SignInProvider.Apple -> openBrowser(activity, appleAuthorizeUrl(link))
                    SignInProvider.Discord -> openBrowser(activity, discordAuthorizeUrl(link))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(provider, e, link)
            }
        }
    }

    /** MainActivity가 받은 `dearby://auth/apple` 콜백. 모양은 DeepLink가 이미 확인했다 */
    fun completeApple(code: String?, error: String?) {
        // 애플 콜백에는 앱 state가 없어 아무 앱이나 error를 보낼 수 있다. error로는 대기 로그인을 지우지 않아
        // 위조된 error가 뒤에 올 진짜 code를 막지 못하게 한다
        val pending = takePending(SignInProvider.Apple, consume = code != null) { true } ?: return
        if (pending.link && session.state.value !is SessionState.SignedIn) return
        when {
            code != null && pending.link -> complete(SignInProvider.Apple, link = true) {
                api.postNoContent("/v1/identities/apple-web", AppleWebBody(code, pending.verifier))
                linked()
            }

            code != null -> complete(SignInProvider.Apple, link = false) {
                finish(
                    api.post<AppleWebBody, TokenPair>(
                        "/v1/auth/apple-web",
                        AppleWebBody(code, pending.verifier),
                        authenticated = false,
                    ),
                )
            }

            error == "cancelled" -> cancelled()

            else -> if (pending.link) {
                failedLink(LinkError.Generic)
            } else {
                failed(SignInError.Generic)
            }
        }
    }

    /** MainActivity가 받은 디스코드 콜백. state가 대기 중인 로그인의 것과 같을 때만 받는다 */
    fun completeDiscord(code: String?, state: String, error: String?) {
        val pending = takePending(SignInProvider.Discord, consume = true) {
            it.state != null && constantTimeEquals(it.state, state)
        } ?: return
        // 연결하러 나간 사이 로그아웃했으면 늦게 온 콜백은 버린다(Bearer 없이 나가 다음 사용자에게 오류가 남지 않게)
        if (pending.link && session.state.value !is SessionState.SignedIn) return
        when {
            code != null && pending.link -> complete(SignInProvider.Discord, link = true) {
                api.postNoContent(
                    "/v1/identities/discord",
                    DiscordBody(code, pending.verifier, discordRedirectUri()),
                )
                linked()
            }

            code != null -> complete(SignInProvider.Discord, link = false) {
                finish(
                    api.post<DiscordBody, TokenPair>(
                        "/v1/auth/discord",
                        DiscordBody(code, pending.verifier, discordRedirectUri()),
                        authenticated = false,
                    ),
                )
            }

            error == "access_denied" -> cancelled()

            else -> if (pending.link) {
                failedLink(LinkError.Generic)
            } else {
                failed(SignInError.Generic)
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
            _link.update { it.copy(busy = null) }
        }
    }

    private suspend fun google(activity: Activity, link: Boolean) {
        val nonce = api.post<NonceResponse>("/v1/auth/google/nonce", authenticated = false).nonce
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_SERVER_CLIENT_ID)
            .setNonce(nonce)
            .build()
        val response = CredentialManager.create(activity)
            .getCredential(activity, GetCredentialRequest(listOf(option)))
        val credential = response.credential
        check(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
        ) { "unexpected credential type" }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        if (link) {
            api.postNoContent("/v1/identities/google", GoogleBody(idToken, nonce))
            linked()
        } else {
            finish(
                api.post<GoogleBody, TokenPair>(
                    "/v1/auth/google",
                    GoogleBody(idToken, nonce),
                    authenticated = false,
                ),
            )
        }
    }

    private suspend fun appleAuthorizeUrl(link: Boolean): Uri {
        val verifier = randomToken()
        val start = api.post<AppleWebStartBody, AuthorizeUrlResponse>(
            "/v1/auth/apple-web/start",
            AppleWebStartBody(sha256Base64Url(verifier)),
            authenticated = false,
        )
        val url = start.authorizeUrl.toUri()
        // 서버가 준 주소라도 애플 인가 화면이 아니면 열지 않는다
        check(url.scheme == "https" && url.host == APPLE_AUTHORIZE_HOST) {
            "unexpected authorize url"
        }
        savePending(PendingSignIn(SignInProvider.Apple, verifier, state = null, link = link))
        return url
    }

    private suspend fun discordAuthorizeUrl(link: Boolean): Uri {
        val verifier = randomToken()
        val state = randomToken()
        savePending(PendingSignIn(SignInProvider.Discord, verifier, state, link))
        return Uri.Builder()
            .scheme("https")
            .authority("discord.com")
            .path("/oauth2/authorize")
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", BuildConfig.DISCORD_CLIENT_ID)
            .appendQueryParameter("scope", "openid identify email")
            .appendQueryParameter("redirect_uri", discordRedirectUri())
            .appendQueryParameter("state", state)
            .appendQueryParameter("code_challenge", sha256Base64Url(verifier))
            .appendQueryParameter("code_challenge_method", "S256")
            .build()
    }

    private fun openBrowser(activity: Activity, url: Uri) {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(activity, url)
        awaitingBrowser = true
    }

    private fun complete(provider: SignInProvider, link: Boolean, exchange: suspend () -> Unit) {
        // 다른 제공자로 진행하는 중이면 끼어들지 않는다
        val busy = _state.value.busy ?: _link.value.busy
        if (busy != null && busy != provider) return
        completing = true
        if (link) {
            _link.update { LinkUiState(busy = provider) }
        } else {
            _state.update { it.copy(busy = provider, error = null) }
        }
        scope.launch {
            try {
                exchange()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 시트가 닫힌 채 돌아왔어도 failed가 시트를 열어 알린다
                fail(provider, e, link)
            } finally {
                completing = false
                awaitingBrowser = false
            }
        }
    }

    private suspend fun finish(pair: TokenPair) {
        withContext(Dispatchers.IO) { session.signIn(pair) }
        _state.update { it.copy(busy = null, error = null, signedIn = true) }
        onSignedIn()
    }

    private fun linked() {
        _link.value = LinkUiState()
        onLinked()
    }

    private fun fail(provider: SignInProvider, e: Exception, link: Boolean) {
        if (link) return failLink(provider, e)
        when {
            e is GetCredentialCancellationException -> cancelled()

            // 이 기기에서 고를 수 있는 Google 계정이 없다(Sign in with Google은 보통 계정 추가로 이어 주므로 드물다)
            e is NoCredentialException -> failed(SignInError.Generic)

            e is ApiException && e.code == "PROVIDER_DISABLED" -> _state.update {
                // 남은 제공자가 없으면 빈 시트를 남기지 않고 닫는다
                val hidden = it.hidden + provider
                it.copy(
                    busy = null,
                    hidden = hidden,
                    open =
                    it.open && hidden.size < SignInProvider.entries.size,
                )
            }

            e is ApiException && e.detail != null -> failed(SignInError.Server(e.detail))

            e is ActivityNotFoundException -> failed(SignInError.NoBrowser)

            else -> failed(SignInError.Generic)
        }
    }

    // 연결 실패: 로그인 시트는 건드리지 않는다. 꺼진 제공자는 로그인 시트와 같은 hidden에 더한다
    private fun failLink(provider: SignInProvider, e: Exception) {
        when {
            e is GetCredentialCancellationException -> cancelled()

            e is ApiException && e.code == "PROVIDER_DISABLED" -> {
                _state.update { it.copy(hidden = it.hidden + provider) }
                awaitingBrowser = false
                _link.value = LinkUiState(error = LinkError.Unavailable)
            }

            e is ApiException && e.detail != null -> {
                // 이미 연결돼 있다는 409는 낡은 목록 때문일 수 있어 목록을 다시 받게 한다(onLinked가 목록 · 프로필 새로고침이다)
                if (e.status == 409) onLinked()
                failedLink(LinkError.Server(e.detail))
            }

            e is ActivityNotFoundException -> failedLink(LinkError.NoBrowser)

            else -> failedLink(LinkError.Generic)
        }
    }

    private fun cancelled() {
        awaitingBrowser = false
        _state.update { it.copy(busy = null) }
        _link.update { it.copy(busy = null) }
    }

    private fun failed(error: SignInError) {
        awaitingBrowser = false
        _state.update { it.copy(busy = null, error = error, open = true) }
    }

    private fun failedLink(error: LinkError) {
        awaitingBrowser = false
        _link.value = LinkUiState(error = error)
    }

    private suspend fun savePending(pending: PendingSignIn) = withContext(Dispatchers.IO) {
        storage.write(PENDING_KEY, json.encodeToString(pending))
    }

    // 대기 중인 로그인이 그 제공자의 것이고 [matches]이면 꺼낸다. [consume]이면 서버를 부르기 전에 지운다(같은 콜백이 다시 와도
    // 한 번만 처리). 다른 제공자이거나 맞지 않으면 그대로 두고 null
    private fun takePending(
        provider: SignInProvider,
        consume: Boolean,
        matches: (PendingSignIn) -> Boolean,
    ): PendingSignIn? {
        val pending = storage.read(PENDING_KEY)
            ?.let { runCatching { json.decodeFromString<PendingSignIn>(it) }.getOrNull() }
            ?: return null
        if (pending.provider != provider || !matches(pending)) return null
        if (consume) storage.write(PENDING_KEY, null)
        return pending
    }

    private companion object {
        const val PENDING_KEY = "pendingSignIn"

        const val APPLE_AUTHORIZE_HOST = "appleid.apple.com"

        fun discordRedirectUri() = "discord-${BuildConfig.DISCORD_CLIENT_ID}:/authorize/callback"

        fun unconfigured(): Set<SignInProvider> = buildSet {
            if (BuildConfig.GOOGLE_SERVER_CLIENT_ID.isEmpty()) add(SignInProvider.Google)
            if (BuildConfig.DISCORD_CLIENT_ID.isEmpty()) add(SignInProvider.Discord)
        }
    }
}

/** 브라우저로 나간 로그인의 verifier(와 디스코드 state). 암호화 저장소에만 둔다 */
@Serializable
internal data class PendingSignIn(
    val provider: SignInProvider,
    val verifier: String,
    val state: String?,
    /** 설정 › 계정의 연결이라 콜백이 로그인이 아니라 연결로 이어진다 */
    val link: Boolean = false,
)

@Serializable
internal data class NonceResponse(val nonce: String)

@Serializable
internal data class GoogleBody(val idToken: String, val nonce: String)

@Serializable
internal data class AppleWebStartBody(val verifierHash: String)

@Serializable
internal data class AuthorizeUrlResponse(val authorizeUrl: String)

@Serializable
internal data class AppleWebBody(val code: String, val verifier: String)

@Serializable
internal data class DiscordBody(val code: String, val codeVerifier: String, val redirectUri: String)
