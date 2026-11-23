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
        /** 받을 형식. 캘린더 파일(`text/calendar`)처럼 JSON이 아닌 본문을 받을 때 바꾼다 */
        accept: String = "application/json",
    ): String {
        val url = "$origin$path".toHttpUrl().newBuilder().apply {
            query.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
        val request =
            Request.Builder()
                .url(url)
                .header("Accept", accept)
                // 서버는 분류 이름을 이 헤더로 고르고 없으면 영어를 먼저 준다. 앱 문구가 한국어뿐인 동안은 ko로 고정한다
                // (번역을 넣을 때 기기 언어로 바꾼다)
                .header("Accept-Language", "ko")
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

    /** 요청 본문이 없는 PUT(서버가 값을 고르는 경우) */
    suspend inline fun <reified T> put(path: String, authenticated: Boolean = true): T =
        decode(send("PUT", path, authenticated = authenticated))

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

    suspend fun delete(
        path: String,
        query: Map<String, String> = emptyMap(),
        authenticated: Boolean = true,
    ) {
        send("DELETE", path, query = query, authenticated = authenticated)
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
        return ApiException(
            status,
            problem?.code,
            problem?.detail,
            problem?.trackId,
            problem?.trackName,
        )
    }

    private fun String.requiresBody() = this == "POST" || this == "PUT" || this == "PATCH"
}

private val JsonMediaType = "application/json; charset=utf-8".toMediaType()
private val EmptyBody = "".toRequestBody(JsonMediaType)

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
