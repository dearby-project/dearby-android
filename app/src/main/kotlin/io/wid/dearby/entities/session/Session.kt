package io.wid.dearby.entities.session

import io.wid.dearby.shared.api.Authenticated
import io.wid.dearby.shared.storage.SecureStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.Route
import okio.BufferedSink
import java.io.IOException

/** 로그인 · refresh 성공 응답(서버 auth.md "토큰"). 쓰는 칸만 */
@Serializable
data class TokenPair(val accessToken: String, val refreshToken: String, val user: SessionUser)

@Serializable
data class SessionUser(val id: String)

sealed interface SessionState {
    data object SignedOut : SessionState

    data class SignedIn(val userId: String) : SessionState
}

@Serializable
private data class StoredTokens(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
)

@Serializable
private data class RefreshBody(val refreshToken: String)

/**
 * 로그인 상태와 토큰(서버 auth.md "토큰", README "로그인"). android.*를 쓰지 않는다.
 *
 * - 토큰은 [storage](Keystore로 암호화한 저장소)에 한 덩어리로 둔다. 시작할 때 읽어 상태를 정한다(서버에 묻지 않음).
 * - [http]는 로그인한 사용자용 경로에 Bearer를 붙이고, 401이면 refresh를 한 번 한 뒤 같은 요청을 한 번만 다시 보낸다.
 *   [Authenticated] 태그가 false인 요청(로그인 · nonce · refresh · 로그아웃)에는 붙이지도, refresh하지도 않는다.
 * - refresh는 [lock]을 쥔 채 돈다. 동시에 401을 받은 요청은 기다렸다가, 보낸 토큰이 이 로그인에서 refresh로 바뀐 옛 토큰이면
 *   새 토큰으로 다시 보낸다. 서버가 refresh token을 회전시키므로 같은 토큰으로 두 번 refresh하면 두 번째는 401이라 한 번만 해야 한다.
 *   그 사이 로그아웃하거나 다른 계정으로 로그인했으면 다시 보내지 않는다(앞 계정의 요청이 뒤 계정으로 가지 않게).
 * - refresh가 401이면 토큰을 지우고 로그아웃 상태가 된다. 그 밖의 실패(네트워크 오류 · 5xx · 400)면 토큰을 남긴다.
 *   refresh 본문은 한 번만 보낸다(oneShot): 연결이 끊긴 뒤 OkHttp가 같은 refresh token을 다시 보내 스스로 401을 맞지 않게.
 * - 로그인 · 로그아웃도 같은 잠금 안에서 바꿔, 진행 중이던 refresh가 끝난 뒤의 최신 토큰을 다룬다.
 * - 토큰과 Authorization 헤더는 로그에 남기지 않는다(이 클라이언트에는 로깅 인터셉터가 없다).
 */
class Session(
    apiOrigin: String,
    private val storage: SecureStorage,
    private val base: OkHttpClient = OkHttpClient(),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val apiUrl = apiOrigin.trimEnd('/').toHttpUrl()
    private val lock = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var tokens: StoredTokens? = load()

    // 이 로그인에서 refresh로 바뀐 최근 옛 access token들(lock 안에서만 쓴다). 로그인 · 로그아웃하면 비운다.
    // access token이 1분이라 오래된 것은 기다리는 요청이 없으므로 최근 몇 개만 둔다
    private val rotatedAccessTokens = LinkedHashSet<String>()

    private val _state = MutableStateFlow(tokens.toState())
    val state: StateFlow<SessionState> = _state.asStateFlow()

    /** 서버 API를 부를 클라이언트. ApiClient에 넘긴다 */
    val http: OkHttpClient =
        base.newBuilder()
            .addInterceptor(BearerInterceptor())
            .authenticator(RefreshAuthenticator())
            .build()

    /**
     * 로그인 응답을 저장하고 로그인 상태가 된다. 진행 중인 refresh가 잠금을 쥐고 있으면 기다리므로 메인 스레드에서 부르지 않는다
     */
    fun signIn(pair: TokenPair) {
        synchronized(lock) {
            rotatedAccessTokens.clear()
            replace(StoredTokens(pair.accessToken, pair.refreshToken, pair.user.id))
        }
    }

    /**
     * 이 기기의 토큰을 먼저 지우고(그래서 실패해도 로그아웃은 된다) 서버의 refresh token을 무효로 하라고 보낸다.
     * 잠금(진행 중인 refresh)을 기다려야 해서 백그라운드에서 하고 바로 돌아온다. 응답은 기다리지 않는다
     */
    fun signOut() {
        scope.launch {
            val old = synchronized(lock) {
                rotatedAccessTokens.clear()
                tokens.also { replace(null) }
            } ?: return@launch
            runCatching {
                post("/v1/auth/logout", json.encodeToString(RefreshBody(old.refreshToken))).close()
            }
        }
    }

    /** 서버에 알리지 않고 이 기기의 토큰만 지운다(탈퇴한 뒤 등). signIn처럼 잠금을 기다리므로 메인 스레드에서 부르지 않는다 */
    fun clear() {
        synchronized(lock) {
            rotatedAccessTokens.clear()
            replace(null)
        }
    }

    // lock 안에서만 부른다
    private fun replace(next: StoredTokens?) {
        tokens = next
        // 저장에 실패해도 이 실행 동안은 메모리의 값으로 이어 간다(다음 실행에서 다시 로그인하게 될 수 있다)
        runCatching { storage.write(KEY, next?.let { json.encodeToString(it) }) }
        _state.value = next.toState()
    }

    private fun load(): StoredTokens? = storage.read(KEY)?.let {
        runCatching { json.decodeFromString<StoredTokens>(it) }.getOrNull()
    }

    private fun StoredTokens?.toState(): SessionState =
        if (this == null) SessionState.SignedOut else SessionState.SignedIn(userId)

    private fun post(path: String, body: String): Response = base.newCall(
        Request.Builder()
            .url(apiUrl.resolve(path)!!)
            .header("Accept", "application/json")
            .post(OneShotBody(body))
            .build(),
    ).execute()

    /**
     * 401을 받은 요청이 보낸 access token이 [sent]일 때 다시 보낼 access token. 없으면 null(그 401을 그대로 돌려준다).
     * 잠금을 쥔 채 refresh하므로 동시에 들어온 요청은 여기서 기다린다
     */
    private fun accessTokenAfter401(sent: String?): String? = synchronized(lock) {
        val current = tokens ?: return null
        // Bearer 없이 나간 요청(그때 로그아웃 상태였다)은 다시 보내지 않는다
        if (sent == null) return null
        // 다른 요청이 이미 refresh했다. 로그아웃 · 다른 계정 로그인 뒤라면 sent는 이 집합에 없다
        if (sent in rotatedAccessTokens) return current.accessToken
        if (sent != current.accessToken) return null
        val response = try {
            post("/v1/auth/refresh", json.encodeToString(RefreshBody(current.refreshToken)))
        } catch (_: IOException) {
            return null
        }
        response.use {
            when {
                it.isSuccessful -> {
                    val pair = runCatching { json.decodeFromString<TokenPair>(it.body.string()) }
                        .getOrNull() ?: return null
                    rotatedAccessTokens += current.accessToken
                    if (rotatedAccessTokens.size >
                        MAX_ROTATED
                    ) {
                        rotatedAccessTokens.remove(rotatedAccessTokens.first())
                    }
                    replace(StoredTokens(pair.accessToken, pair.refreshToken, pair.user.id))
                    pair.accessToken
                }

                // refresh token이 무효(만료 · 이미 씀 · 탈퇴): 다시 로그인해야 한다
                it.code == 401 -> {
                    rotatedAccessTokens.clear()
                    replace(null)
                    null
                }

                else -> null
            }
        }
    }

    private inner class BearerInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val access = tokens?.accessToken
            if (access == null || !request.wantsBearer() || request.header(AUTHORIZATION) != null) {
                return chain.proceed(request)
            }
            return chain.proceed(
                request.newBuilder().header(AUTHORIZATION, "Bearer $access").build(),
            )
        }
    }

    private inner class RefreshAuthenticator : Authenticator {
        override fun authenticate(route: Route?, response: Response): Request? {
            val request = response.request
            if (!request.wantsBearer()) return null
            // 다시 보낸 요청이 또 401이면 그만둔다(한 번만)
            if (generateSequence(response.priorResponse) {
                    it.priorResponse
                }.any { it.code == 401 }
            ) {
                return null
            }
            val sent = request.header(AUTHORIZATION)?.removePrefix("Bearer ")
            val access = accessTokenAfter401(sent) ?: return null
            return request.newBuilder().header(AUTHORIZATION, "Bearer $access").build()
        }
    }

    // 우리 API로 가는, 로그인이 필요한 요청인가(태그가 없으면 필요하다고 본다)
    private fun Request.wantsBearer(): Boolean = tag(Authenticated::class.java)?.value != false &&
        url.scheme == apiUrl.scheme && url.host == apiUrl.host && url.port == apiUrl.port

    // 한 번만 쓸 수 있는 본문: OkHttp가 연결 실패 뒤 같은 요청을 저절로 다시 보내지 않는다
    private class OneShotBody(text: String) : RequestBody() {
        private val bytes = text.toByteArray()

        override fun contentType() = JsonMediaType

        override fun contentLength() = bytes.size.toLong()

        override fun isOneShot() = true

        override fun writeTo(sink: BufferedSink) {
            sink.write(bytes)
        }
    }

    private companion object {
        const val KEY = "session"
        const val MAX_ROTATED = 8
        const val AUTHORIZATION = "Authorization"
        val JsonMediaType = "application/json; charset=utf-8".toMediaType()
    }
}
