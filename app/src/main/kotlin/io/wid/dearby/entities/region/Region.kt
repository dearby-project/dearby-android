package io.wid.dearby.entities.region

import io.wid.dearby.shared.api.ApiClient
import kotlinx.serialization.Serializable

/** 시 · 군 · 구. [code]("충북 청주시")는 `region`에 넣는 값이고 [name]("청주시")은 칩에 보일 이름이다 */
@Serializable
data class RegionCity(
    val code: String,
    val name: String,
    val activityCount: Int = 0,
    /** 그 조건의 발견 목록 줄 수(지난 시리즈 포함). [activityCount]는 회차 수라 다르다 */
    val programCount: Int = 0,
)

/** 시 · 도(`GET /v1/regions`). [code]("서울" · "충북")는 약칭이고 `region`에 넣는 값이다. [activityCount]는 그 시 · 도에 위치가 있는 공개 활동 수 */
@Serializable
data class Region(
    val code: String,
    val activityCount: Int = 0,
    /** 그 시 · 도의 발견 목록 줄 수(지난 시리즈 포함) */
    val programCount: Int = 0,
    val cities: List<RegionCity> = emptyList(),
)

/** 온라인 묶음. [code]("온라인")는 `region`에 넣는 값이다 */
@Serializable
data class OnlineRegion(
    val code: String = ONLINE_CODE,
    val activityCount: Int = 0,
    val programCount: Int = 0,
)

@Serializable
data class RegionList(val items: List<Region> = emptyList(), val online: OnlineRegion? = null)

const val ONLINE_CODE = "온라인"

/** 서버 region-field.md "지역 색인": 시 · 도와 시 · 군 · 구, 온라인의 활동 수. 로그인 없이 부른다 */
class RegionApi(private val api: ApiClient) {
    suspend fun regions(): RegionList = api.get("/v1/regions", authenticated = false)
}

/** 목록 조건 하나(내 주변 · 온라인 · 시 · 도[와 시 · 군 · 구] · 조직 주변). 하나만 고른다 */
sealed interface RegionFilter {
    /** 기기 위치 기준. 좌표는 요청에서만 쓰고 저장하지 않는다 */
    data object Nearby : RegionFilter

    data object Online : RegionFilter

    /** [province]는 시 · 도 약칭, [city]는 시 · 군 · 구 코드("충북 청주시")이고 null이면 "전체" */
    data class Province(val province: String, val city: String? = null) : RegionFilter

    /** 그 조직의 좌표 기준 */
    data class Organization(val id: String) : RegionFilter
}

/** 서버로 보낼 쿼리. [near]는 이미 소수 셋째 자리로 줄인 좌표여야 한다 */
data class RegionQuery(
    val filter: RegionFilter,
    val near: Pair<Double, Double>? = null,
    val radiusKm: Int = DEFAULT_RADIUS_KM,
) {
    fun toQuery(): Map<String, String> = buildMap {
        when (val f = filter) {
            RegionFilter.Nearby -> {
                val (lat, lng) = requireNotNull(near)
                put("near", "${fmt(lat)},${fmt(lng)}")
                put("radiusKm", radiusKm.toString())
                put("sort", "distance")
            }

            RegionFilter.Online -> put("online", "true")

            is RegionFilter.Province -> put("region", f.city ?: f.province)

            is RegionFilter.Organization -> {
                put("nearOrganizationId", f.id)
                put("radiusKm", radiusKm.toString())
                put("sort", "distance")
            }
        }
    }

    private fun fmt(value: Double) = String.format(java.util.Locale.US, "%.3f", value)

    companion object {
        const val DEFAULT_RADIUS_KM = 10
        val RADII = listOf(3, 10, 30)
    }
}
