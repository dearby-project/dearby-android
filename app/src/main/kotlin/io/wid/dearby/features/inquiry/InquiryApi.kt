package io.wid.dearby.features.inquiry

import io.wid.dearby.shared.api.ApiClient
import kotlinx.serialization.Serializable

@Serializable
private data class InquiryBody(val email: String, val content: String)

@Serializable
private data class InquiryReceipt(val id: String)

/**
 * 지원팀 문의 보내기(서버 inquiry.md `POST /v1/inquiries`, 201). 로그인한 사용자의 요청이면 Bearer가 붙어 보낸 사용자가 함께 저장된다.
 * 한 시간 한도를 넘으면 429 `INQUIRY_RATE_LIMITED`인 ApiException이다
 */
class InquiryApi(private val api: ApiClient) {
    suspend fun send(email: String, content: String) {
        api.post<InquiryBody, InquiryReceipt>("/v1/inquiries", InquiryBody(email, content))
    }
}
