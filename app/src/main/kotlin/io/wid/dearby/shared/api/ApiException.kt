package io.wid.dearby.shared.api

import kotlinx.serialization.Serializable

/**
 * 서버의 오류 본문(RFC 9457 ProblemDetail). 서버는 사용자에게 보여도 되는 문장 [detail]과
 * 클라이언트가 구분할 [code](HANDLE_INVALID, LAST_SIGN_IN_METHOD, PROVIDER_DISABLED 등)만 싣는다.
 * code는 구분이 필요한 오류에만 있다. 모르는 칸은 무시한다
 */
@Serializable
data class ProblemDetail(
    val type: String? = null,
    val title: String? = null,
    val status: Int? = null,
    val detail: String? = null,
    val instance: String? = null,
    val code: String? = null,
    /** 409 `TRACK_FULL`의 그 트랙(activity.md "트랙 설정", team.md) */
    val trackId: String? = null,
    val trackName: String? = null,
)

/**
 * 서버가 2xx가 아닌 응답을 돌려줬다. [status]는 HTTP 상태, [code]와 [detail]은 본문(ProblemDetail)이 있을 때만 채워진다.
 * 본문이 JSON이 아닌 응답(프록시의 502 등)은 둘 다 null이다. 네트워크 자체의 실패는 이 예외가 아니라 IOException이다.
 */
class ApiException(
    val status: Int,
    val code: String?,
    val detail: String?,
    /** 409 `TRACK_FULL`이면 정원이 찬 트랙의 id와 이름 */
    val trackId: String? = null,
    val trackName: String? = null,
) : Exception(detail ?: "HTTP $status")
