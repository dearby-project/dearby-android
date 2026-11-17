package io.wid.dearby.entities.activity

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid

/**
 * 서버 activity.md의 공개 조회. 로그인 없이 부른다: 잘못됐거나 만료된 Bearer를 붙이면 조회도 401이라 붙이지 않는다
 */
class ActivityApi(private val api: ApiClient) {
    /**
     * 공개 목록의 한 쪽([page]는 0부터). [status]를 빼면 모집 중 → 모집 예정 → 지난 활동을 한 목록에 잇고,
     * [programId]가 있으면 그 프로그램의 활동만 준다. 순서는 서버가 정한다(activity.md "GET /v1/activities")
     */
    suspend fun page(
        status: RecruitmentStatus? = null,
        page: Int = 0,
        size: Int = PAGE_SIZE,
        programId: String? = null,
    ): ActivityPage {
        require(status != RecruitmentStatus.Unknown)
        val query = buildMap {
            status?.let { put("recruitmentStatus", it.code) }
            programId?.let {
                require(isUuid(it))
                put("programId", it)
            }
            put("page", page.toString())
            put("size", size.toString())
        }
        return api.get("/v1/activities", query = query, authenticated = false)
    }

    /**
     * 이름 검색(서버 discover.md "검색"): 공개 프로그램의 활동 가운데 이름에 그 글자가 든 것의 첫 쪽.
     * 모집 중 → 모집 예정 → 지난 활동 순이다. 100자를 넘으면 400이라 부르는 쪽이 자른다.
     * [includeEnded]는 지난 3년 한도를 풀어 오래전에 끝난 활동 · 지난 기수까지 찾고 시리즈 이름도 본다(지난 활동 추가, discover.md "검색")
     */
    suspend fun search(query: String, includeEnded: Boolean = false): ActivityPage = api.get(
        "/v1/activities",
        query = buildMap {
            put("q", query)
            put("size", PAGE_SIZE.toString())
            if (includeEnded) put("includeEnded", "true")
        },
        authenticated = false,
    )

    /** 활동 한 건. 없으면 404, id가 UUID 모양이 아니면 400이다. 여기서는 모양이 틀리면 보내지 않는다 */
    suspend fun get(id: String): Activity {
        require(isUuid(id))
        return api.get("/v1/activities/$id", authenticated = false)
    }

    /**
     * 활동의 타임라인(선발 과정 카드 · 일정 카드의 재료, participation.md "활동의 타임라인"). [trackIds]가 null이면 쿼리를 빼서
     * 내 참가 기록의 구분으로(로그인했을 때) 계산하고, 빈 목록이면 아무것도 고르지 않은 것이다. 토큰이 있으면 내 진행 상태가 붙는다
     * (로그아웃 상태면 세션이 Bearer를 붙이지 않는다)
     */
    suspend fun timeline(id: String, trackIds: List<String>?): ActivityTimeline {
        require(isUuid(id))
        val query = trackIds?.let { ids ->
            mapOf("trackIds" to ids.filter(::isUuid).joinToString(","))
        }
        return api.get("/v1/activities/$id/timeline", query = query.orEmpty())
    }

    /** 이 활동과 이 활동의 시리즈를 관련 활동으로 고른 활동들(고른 순서, 보는 사람에게 열리는 것만) */
    suspend fun relatingActivities(id: String): List<RelatingActivity> {
        require(isUuid(id))
        return api.get<RelatingActivities>(
            "/v1/activities/$id/related-activities",
            authenticated = false,
        ).items
    }

    /** 활동의 쉬는 날(토큰 없이, activity.md "쉬는 날과 회차 예외"). 반복 일정은 쉬는 날에 회차를 내지 않는다 */
    suspend fun holidays(id: String): List<ActivityHoliday> {
        require(isUuid(id))
        return api.get<ActivityHolidays>(
            "/v1/activities/$id/holidays",
            authenticated = false,
        ).holidays
    }

    companion object {
        const val PAGE_SIZE = 20
    }
}
