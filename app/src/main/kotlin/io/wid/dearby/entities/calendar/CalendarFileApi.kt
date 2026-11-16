package io.wid.dearby.entities.calendar

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid

/**
 * 캘린더 파일로 받기(서버 calendar-feed.md "파일로 받기", 계약 02 "캘린더로 내보내기"): 활동 하나(이벤트, 프로그램의 일정 전체)를
 * ics 파일 하나로 받는다. 받은 시점의 내용이라 바뀌어도 반영되지 않는다(반영은 구독 주소).
 * 토큰이 있고 확정된 참가자면 내 구분의 일정이 "바쁨"으로, 그 밖은 [trackIds](고른 구분, 빼면 공통 일정만)의 일정이 "한가함"으로 온다.
 * 승인이 필요한 활동은 확정되기 전에 409 `NOT_CONFIRMED`다
 */
class CalendarFileApi(private val api: ApiClient) {
    suspend fun activity(activityId: String, trackIds: List<String> = emptyList()): String {
        require(isUuid(activityId))
        val ids = trackIds.filter(::isUuid).take(MAX_TRACKS)
        return api.send(
            "GET",
            "/v1/activities/$activityId/calendar.ics",
            query = if (ids.isEmpty()) emptyMap() else mapOf("trackIds" to ids.joinToString(",")),
            accept = "text/calendar",
        )
    }

    companion object {
        const val NOT_CONFIRMED = "NOT_CONFIRMED"
        private const val MAX_TRACKS = 15
    }
}
