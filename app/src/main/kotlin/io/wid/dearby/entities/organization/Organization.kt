package io.wid.dearby.entities.organization

import kotlinx.serialization.Serializable

// 조직 API의 모양(서버 organization.md). 프로그램이 조직을 한 방향으로 참조하므로 이 파일은 프로그램을 모른다.
// 열거 값(kind)은 서버가 늘려도 목록 전체가 깨지지 않게 문자열로 받는다

/**
 * 조직 요약(목록 · 하위 조직 · 상위 조직 사슬의 항목).
 * [logoUrl]은 "보여 줄 로고"다(없으면 상위 조직의 것이 이어진다, organization.md "로고 이어 쓰기").
 * [kind] · [homepageDomain] · [autoIconUrl]은 썸네일을 고르는 칸이고 [region]은 같은 이름의 조직을 가르는 한 줄이다
 */
@Serializable
data class OrganizationSummary(
    val id: String,
    val name: String,
    val logoUrl: String? = null,
    val brandColor: String? = null,
    /** 로고가 없을 때 썸네일에 쓰는 한 글자 */
    val initial: String? = null,
    /** `SCHOOL` · `COMPANY` · `GOVERNMENT` · `CLUB`. 모르면 null */
    val kind: String? = null,
    val homepageDomain: String? = null,
    /** 홈페이지에서 받은 정사각 아이콘(없으면 가까운 상위 조직의 것) */
    val autoIconUrl: String? = null,
    /** `경기 수원시` 같은 "시도 약칭 + 시군구". 주소를 모르면 null */
    val region: String? = null,
)

/**
 * 조직 한 건(`GET /v1/organizations/{id}`)과 프로그램 응답의 `organization`. 요약 칸에 상위 조직 사슬 [ancestors]를 더한 모양이다.
 * 사슬은 최상위가 맨 앞이고 마지막이 바로 위 상위 조직이며 최상위 조직이면 비어 있다
 */
@Serializable
data class Organization(
    val id: String,
    val name: String,
    val logoUrl: String? = null,
    val brandColor: String? = null,
    val initial: String? = null,
    val kind: String? = null,
    val homepageDomain: String? = null,
    val autoIconUrl: String? = null,
    val region: String? = null,
    val ancestors: List<OrganizationSummary> = emptyList(),
) {
    val summary: OrganizationSummary
        get() = OrganizationSummary(
            id, name, logoUrl, brandColor, initial, kind, homepageDomain, autoIconUrl, region,
        )

    /** 프로그램 화면의 조직 줄 메뉴 순서: 이 조직부터 위로(서버가 단계를 막지 않으므로 자르지 않는다) */
    val menuChain: List<OrganizationSummary>
        get() = listOf(summary) + ancestors.asReversed()
}

/** `GET /v1/organizations/{id}/children`의 한 쪽. [totalCount]는 쪽과 관계없는 바로 아래 하위 조직 수다 */
@Serializable
data class OrganizationPage(val items: List<OrganizationSummary>, val totalCount: Int)
