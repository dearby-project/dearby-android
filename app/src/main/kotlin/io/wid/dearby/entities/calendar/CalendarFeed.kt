package io.wid.dearby.entities.calendar

import io.wid.dearby.shared.api.ApiClient
import kotlinx.serialization.Serializable

/**
 * 캘린더 구독 주소(서버 calendar-feed.md). [url]은 캘린더 앱의 "URL로 구독"에 넣는 https 주소, [webcalUrl]은 같은 주소의 `webcal://`.
 * 주소를 아는 사람은 내 일정을 볼 수 있으니 로그에 남기지 않는다
 */
@Serializable
data class CalendarFeed(val url: String, val webcalUrl: String, val createdAt: String? = null)

class CalendarFeedApi(private val api: ApiClient) {
    /** 내 구독 주소. 처음 부르면 서버가 만든다 */
    suspend fun mine(): CalendarFeed = api.get("/v1/calendar-feeds/me")

    /** 새 주소를 만든다. 이전 주소는 그 순간부터 못 쓴다(404) */
    suspend fun renew(): CalendarFeed = api.post("/v1/calendar-feeds/me")
}
