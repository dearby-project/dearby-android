package io.wid.dearby.entities.activity

import io.wid.dearby.entities.region.RegionQuery
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable

@Serializable
private data class AlertState(val alerted: Boolean = false)

/**
 * 서버 discover.md의 발견 목록 · 분야 · "열리면 알림". 목록은 토큰 없이도 되지만 로그인했으면 Bearer를 붙여 부른다
 * (줄마다 내가 알림을 걸었는지가 함께 온다. 만료된 토큰은 세션이 한 번 refresh한다)
 */
class DiscoverApi(private val api: ApiClient) {
    /**
     * 발견 목록의 한 쪽: 공개 프로그램마다 한 줄이고 줄에는 대표 회차가 실린다. [status]는 모집 중(Open) · 모집 예정(Upcoming) ·
     * 지난 시리즈(Closed) 가운데 하나만, 빼면 모집 중을 마감이 가까운 순으로, 이어서 모집 예정을 시작이 가까운 순으로,
     * 그 뒤에 지난 시리즈를 가장 최근 기수 순으로 준다(2026-11-24). 모집 중 · 예정만 보여야 하는 곳은 [status]를 밝혀 부른다.
     * [fieldId]는 분야(태그 id)다
     */
    suspend fun activities(
        status: RecruitmentStatus? = null,
        fieldId: String? = null,
        size: Int = PAGE_SIZE,
        cursor: String? = null,
    ): DiscoverPage {
        require(status == null || status != RecruitmentStatus.Unknown)
        require(fieldId == null || isUuid(fieldId))
        val query = buildMap {
            status?.let { put("recruitmentStatus", it.code) }
            fieldId?.let { put("fieldId", it) }
            put("size", size.toString())
            cursor?.let { put("cursor", it) }
        }
        return api.get("/v1/discover/activities", query = query)
    }

    /**
     * 지역 조건([where])의 발견 목록(서버 region-field.md "목록 조건"). 모집 중 먼저, 이어서 모집 예정, 그 뒤에 지난 시리즈이고
     * 내 주변 · 조직 주변이면 가까운 순이다(줄마다 `distanceKm`). [includePast]가 false면 지난 시리즈를 뺀다(조직 페이지의 "주변 활동"은
     * 모집 중 · 예정만 보인다). 지난 시리즈는 늘 맨 뒤라 한 쪽에 하나라도 있으면 그 뒤로는 모두 지난 시리즈이므로 거기서 쪽 넘기기를 끝낸다
     */
    suspend fun activitiesIn(
        where: RegionQuery,
        size: Int = PAGE_SIZE,
        cursor: String? = null,
        includePast: Boolean = true,
    ): DiscoverPage {
        val query = buildMap {
            putAll(where.toQuery())
            put("size", size.toString())
            cursor?.let { put("cursor", it) }
        }
        val page = api.get<DiscoverPage>("/v1/discover/activities", query = query)
        return if (includePast) page else page.withoutPast(firstPage = cursor == null)
    }

    private fun DiscoverPage.withoutPast(firstPage: Boolean): DiscoverPage {
        val kept = items.filter { it.recruitmentStatus != RecruitmentStatus.Closed }
        if (kept.size == items.size) return this
        return copy(
            items = kept,
            nextCursor = null,
            totalCount = if (firstPage) kept.size else totalCount,
        )
    }

    /** 발견 목록이 비지 않는 분야(지난 시리즈만 있는 분야 포함). 서버 순서 그대로이고 줄 수가 0인 분야는 뺀다 */
    suspend fun fields(): List<Field> = api.get<FieldList>(
        "/v1/fields",
        query = mapOf("recruiting" to "true"),
        authenticated = false,
    ).items.filter { it.programCount > 0 }

    /** 내가 그 활동에 "열리면 알림"을 걸었는지(로그인 필요). 없는 활동이면 false */
    suspend fun alerted(activityId: String): Boolean {
        require(isUuid(activityId))
        return api.get<AlertState>("/v1/recruitment-alerts/$activityId").alerted
    }

    /**
     * "열리면 알림"을 걸거나([on]) 푼다(로그인 필요). 걸기는 모집 예정인 활동에만 된다: 아니면 409 `RECRUITMENT_NOT_UPCOMING`,
     * 없는 활동이면 404. 이미 걸었거나 걸지 않았어도 성공이다
     */
    suspend fun setAlert(activityId: String, on: Boolean) {
        require(isUuid(activityId))
        api.send(if (on) "PUT" else "DELETE", "/v1/recruitment-alerts/$activityId")
    }

    companion object {
        const val PAGE_SIZE = 20

        /** 홈의 "지원할 수 있는 활동"과 발견의 묶음이 처음 보여 주는 줄 수 */
        const val PREVIEW_SIZE = 5
    }
}
