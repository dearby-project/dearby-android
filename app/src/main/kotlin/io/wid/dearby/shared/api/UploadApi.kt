package io.wid.dearby.shared.api

import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** 올리는 파일의 용도(서버 uploads.md "용도"). 이름이 그대로 `purpose`로 간다. 쓰는 곳이 생길 때 더한다 */
enum class UploadPurpose { PROFILE_IMAGE, }

@Serializable
private data class UploadRequest(val purpose: String, val contentType: String, val size: Int)

// 응답의 method(늘 PUT)와 expiresAt은 읽지 않는다
@Serializable
private data class UploadTicket(
    val id: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
)

/** 저장소(S3)가 올리기를 거절했다: 주소가 끝났거나, 신청과 다른 종류 · 크기를 보냈다(403 등). 처음부터 다시 해야 한다 */
class UploadRejectedException(val status: Int) :
    Exception("storage rejected the upload: HTTP $status")

/**
 * 파일 올리기(서버 uploads.md "흐름"): `POST /v1/uploads`로 업로드 id와 올릴 주소를 받고, 그 주소로 파일 바이트를 그대로 PUT한 뒤
 * 업로드 id를 돌려준다. 호출한 쪽이 이 id를 파일을 받는 API(예: 프로필의 `imageUploadId`)에 보낸다. 한 id는 한 번만 붙는다.
 *
 * 저장소 PUT에는 Bearer도 쿠키도 서버가 준 헤더 밖의 헤더도 붙이지 않는다. 그래서 세션의 클라이언트가 아니라
 * 인터셉터가 없는 [storage]로 보낸다(서명이 맞지 않으면 저장소가 거절하고, 토큰이 저장소로 새면 안 된다).
 * 본문은 길이를 아는 바이트 배열이어야 한다(`Content-Length`가 서명에 들어 있어 chunked는 거절된다).
 * 서버가 저장소 설정이 없으면 503 `STORAGE_DISABLED`([ApiException])이다
 */
class UploadApi(private val api: ApiClient, private val storage: OkHttpClient = OkHttpClient()) {
    suspend fun upload(purpose: UploadPurpose, contentType: String, bytes: ByteArray): String {
        val ticket = api.post<UploadRequest, UploadTicket>(
            "/v1/uploads",
            UploadRequest(purpose.name, contentType, bytes.size),
        )
        // 본문 종류는 서명에 든 헤더 값 그대로 보낸다
        val type = ticket.headers.entries
            .firstOrNull { it.key.equals("content-type", ignoreCase = true) }?.value ?: contentType
        val request = Request.Builder()
            .url(ticket.url)
            .apply { ticket.headers.forEach { (name, value) -> header(name, value) } }
            .put(bytes.toRequestBody(type.toMediaType()))
            .build()
        storage.newCall(request).await().use { response ->
            if (!response.isSuccessful) throw UploadRejectedException(response.code)
        }
        return ticket.id
    }
}
