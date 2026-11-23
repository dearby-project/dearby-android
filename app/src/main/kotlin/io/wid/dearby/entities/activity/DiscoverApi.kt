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
     * 발견 목록의 한 쪽: 공개 프로그램마다 한 줄이고 줄에는 대표 회차가 실린다. [status]는 모집 중(Open)이나 모집 예정(Upcoming)만,
     * 빼면 모집 중을 마감이 가까운 순으로, 이어서 모집 예정을 시작이 가까운 순으로 준다. [fieldId]는 분야(태그 id)다
     */
    suspend fun activities(
        status: RecruitmentStatus? = null,
        fieldId: String? = null,
        size: Int = PAGE_SIZE,
        cursor: String? = null,
    ): DiscoverPage {
        require(
            status == null || status == RecruitmentStatus.Open ||
                status == RecruitmentStatus.Upcoming,
        )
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
     * 지역 조건([where])의 발견 목록(서버 region-field.md "목록 조건"). 모집 중 먼저, 이어서 모집 예정이고
     * 내 주변 · 조직 주변이면 가까운 순이다(줄마다 `distanceKm`)
     */
    suspend fun activitiesIn(
        where: RegionQuery,
        size: Int = PAGE_SIZE,
        cursor: String? = null,
    ): DiscoverPage {
        val query = buildMap {
            putAll(where.toQuery())
            put("size", size.toString())
            cursor?.let { put("cursor", it) }
        }
        return api.get("/v1/discover/activities", query = query)
    }

    /** 모집 중이거나 모집 예정인 활동이 있는 분야. 프로그램이 많은 순이다 */
    suspend fun fields(): List<Field> = api.get<FieldList>(
        "/v1/fields",
        query = mapOf("recruiting" to "true"),
        authenticated = false,
    ).items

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
