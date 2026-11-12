package io.wid.dearby.shared.api

import android.os.LocaleList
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
 * 로그인 토큰 붙이기와 401의 refresh는 이 클라이언트가 모른다. 앱은 entities/session의 Session.http(토큰 붙이기와
 * 401 → refresh를 단 [OkHttpClient])를 넘겨 만든다. [Authenticated] 태그가 false인 요청에는 Bearer를 붙이지 않는다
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
                .header("Accept-Language", acceptLanguage())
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
    ): T = decode(send("GET", path, query, authenticated = authenticated))

    suspend inline fun <reified B, reified T> post(
        path: String,
        body: B,
        authenticated: Boolean = true,
    ): T = decode(
        send("POST", path, body = json.encodeToString(body), authenticated = authenticated),
    )

    suspend inline fun <reified B, reified T> patch(
        path: String,
        body: B,
        authenticated: Boolean = true,
    ): T = decode(
        send("PATCH", path, body = json.encodeToString(body), authenticated = authenticated),
    )

    suspend inline fun <reified B, reified T> put(
        path: String,
        body: B,
        authenticated: Boolean = true,
    ): T = decode(
        send("PUT", path, body = json.encodeToString(body), authenticated = authenticated),
    )

    /** 요청 본문이 없는 POST(로그인 nonce 등) */
    suspend inline fun <reified T> post(path: String, authenticated: Boolean = true): T =
        decode(send("POST", path, authenticated = authenticated))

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

    /**
     * 성공 본문을 읽는다. 모양이 틀리면 kotlinx.serialization 예외의 메시지에 본문 일부(토큰일 수 있다)가 실리므로
     * 메시지 없는 예외로 바꿔 던진다
     */
    @PublishedApi
    internal inline fun <reified T> decode(text: String): T = try {
        json.decodeFromString(text)
    } catch (_: IllegalArgumentException) {
        // SerializationException도 여기에 든다
        throw UnexpectedBodyException()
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

/**
 * 기기 언어 목록을 `Accept-Language` 값으로 만든다. 서버는 분류 이름을 ko · en 가운데 q값이 큰 쪽 글로 고르고
 * 헤더가 없으면 영어를 고르므로, 앞의 언어가 서버가 모르는 언어여도 뒤의 언어가 닿게 목록 전체를 q값을 줄여 보낸다
 * (예: `ja-JP,ko-KR;q=0.9`). 확장(`-u-nu-…`)은 서버가 쓰지 않아 뺀다
 */
private fun acceptLanguage(): String {
    val locales = LocaleList.getDefault()
    return (0 until locales.size()).joinToString(",") { i ->
        val tag = locales[i].stripExtensions().toLanguageTag()
        if (i == 0) tag else "$tag;q=0.${(10 - i).coerceAtLeast(1)}"
    }
}

// 코루틴이 취소되면 진행 중인 호출도 취소한다. UploadApi의 저장소 PUT도 쓴다
internal suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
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

/** 서버의 성공 본문이 기대한 모양이 아니다. 본문을 담지 않는다(토큰이 로그로 새지 않게) */
class UnexpectedBodyException : Exception("unexpected response body")
