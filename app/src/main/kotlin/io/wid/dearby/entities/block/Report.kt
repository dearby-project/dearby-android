package io.wid.dearby.entities.block

import io.wid.dearby.shared.api.ApiClient
import kotlinx.serialization.Serializable

// 프로필 신고(서버 report.md `POST /v1/reports/profiles`). 차단과는 따로다(신고해도 차단되지 않는다)

/** 신고 사유. 서버 값은 대문자 이름 그대로다 */
enum class ReportReason { IMPERSONATION, SPAM, INAPPROPRIATE, OTHER }

/** 자세한 내용의 최대 글자 수(유니코드 문자) */
const val REPORT_DETAIL_LIMIT = 500

@Serializable
private data class ReportBody(val handle: String, val reason: String, val detail: String? = null)

@Serializable
private data class ReportCreated(val id: String)

class ReportApi(private val api: ApiClient) {
    /**
     * [handle]의 프로필을 신고한다. [detail]은 비면 보내지 않는다(기타는 꼭 있어야 한다, 400).
     * 이미 처리 전인 신고가 있으면 409 `REPORT_ALREADY_PENDING`, 없는 핸들은 404 `PROFILE_NOT_FOUND`
     */
    suspend fun reportProfile(handle: String, reason: ReportReason, detail: String?) {
        api.post<ReportBody, ReportCreated>(
            "/v1/reports/profiles",
            ReportBody(handle, reason.name, detail?.trim()?.takeIf(String::isNotEmpty)),
        )
    }
}
