package io.wid.dearby.shared.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 요청에 붙는 태그(`request.tag(Authenticated::class.java)`). false인 요청(로그인 · refresh · nonce)에는
 * 인터셉터가 Bearer를 붙이지 않아야 한다: 서버는 만료된 Bearer가 있으면 `@PermitAll` 경로도 401로 막는다
 */
class Authenticated(val value: Boolean)

/**
 * Dearby 서버(`/v1/...`)를 부르는 클라이언트. [origin]은 `http(s)://호스트[:포트]`이고 빌드 설정 DEARBY_API_ORIGIN에서 온다.
 * 성공 본문은 JSON으로 읽고(알 수 없는 칸은 무시), 2xx가 아니면 [ApiException]을 던진다. 네트워크 실패는 IOException 그대로다.
 *
 * 로그인 토큰 붙이기와 401의 refresh는 이 클라이언트가 모른다. 로그인 이슈가 Interceptor(토큰 붙이기, [Authenticated]
 * 태그가 false면 건너뜀)와 Authenticator(401 → refresh)를 단 [OkHttpClient]를 넘겨 얹는다. Authenticator는 동시 요청을
 * 하나로 묶어 주지 않으므로 refresh는 한 번만(서버가 회전시킴) 하도록 그쪽에서 잠근다(docs/api/auth.md)
 */
class ApiClient(
    origin: String,
    private val http: OkHttpClient = OkHttpClient(),
    @PublishedApi internal val json: Json = Json { ignoreUnknownKeys = true },
) {
    private val origin = origin.trimEnd('/')

    /** 요청을 보내고 성공 본문 문자열을 돌려준다(204는 빈 문자열) */
    suspend fun send(
        method: String,
        path: String,
        query: Map<String, String> = emptyMap(),
        body: String? = null,
        authenticated: Boolean = true,
    ): String {
        val url = "$origin$path".toHttpUrl().newBuilder().apply {
            query.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
        val request =
            Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .tag(Authenticated::class.java, Authenticated(authenticated))
                .method(
                    method,
                    body?.toRequestBody(JsonMediaType)
                        ?: if (method.requiresBody()) EmptyBody else null,
                )
                .build()
        return withContext(Dispatchers.IO) {
            http.newCall(request).await().use { response ->
                val text = response.body.string()
                if (!response.isSuccessful) throw problemOf(response.code, text)
                text
            }
        }
    }

    suspend inline fun <reified T> get(
        path: String,
        query: Map<String, String> = emptyMap(),
        authenticated: Boolean = true,
    ): T = json.decodeFromString(send("GET", path, query, authenticated = authenticated))

    suspend inline fun <reified B, reified T> post(
        path: String,
        body: B,
        authenticated: Boolean = true,
    ): T = json.decodeFromString(
        send("POST", path, body = json.encodeToString(body), authenticated = authenticated),
    )

    /** 응답 본문이 없는 요청(204) */
    suspend inline fun <reified B> postNoContent(
        path: String,
        body: B,
        authenticated: Boolean = true,
    ) {
        send("POST", path, body = json.encodeToString(body), authenticated = authenticated)
    }

    suspend fun delete(path: String, authenticated: Boolean = true) {
        send("DELETE", path, authenticated = authenticated)
    }

    // 본문이 JSON이 아니면(프록시 오류 페이지) 상태만 담는다
    private fun problemOf(status: Int, text: String): ApiException {
        val problem = runCatching { json.decodeFromString<ProblemDetail>(text) }.getOrNull()
        return ApiException(status, problem?.code, problem?.detail)
    }

    private fun String.requiresBody() = this == "POST" || this == "PUT" || this == "PATCH"
}

private val JsonMediaType = "application/json; charset=utf-8".toMediaType()
private val EmptyBody = "".toRequestBody(JsonMediaType)

// 코루틴이 취소되면 진행 중인 호출도 취소한다
private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(
        object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                continuation.resume(response) { _, _, _ -> response.close() }
            }
        },
    )
}
