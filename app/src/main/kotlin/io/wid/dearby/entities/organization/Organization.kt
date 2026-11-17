package io.wid.dearby.entities.organization

import kotlinx.serialization.Serializable

// 조직 API의 모양(서버 organization.md). 프로그램이 조직을 한 방향으로 참조하므로 이 파일은 프로그램을 모른다.
// 열거 값(kind)은 서버가 늘려도 목록 전체가 깨지지 않게 문자열로 받는다

/**
 * 조직 한 건(`GET /v1/organizations/{id}`)과 프로그램 응답의 `organization`, 하위 조직 목록과 상위 조직 사슬의 항목이 같은 모양이다.
 * 항목에는 [ancestors]가 없어 비어 있다. [ancestors]는 상위 조직 사슬이고 최상위가 맨 앞, 마지막이 바로 위 상위 조직이며
 * 최상위 조직이면 비어 있다.
 *
 * [logoUrl]은 "보여 줄 로고"다(없으면 상위 조직의 것이 이어진다, organization.md "로고 이어 쓰기").
 * [kind] · [homepageDomain] · [autoIconUrl]은 썸네일을 고르는 칸이고 [region]은 같은 이름의 조직을 가르는 한 줄이다
 */
@Serializable
data class Organization(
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
    val ancestors: List<Organization> = emptyList(),
    /** 목록 · 검색 항목에만 온다: 최상위부터 바로 위 상위 조직까지의 이름(같은 이름의 학과 · 기관을 가르려고 이름 앞에 붙여 그린다) */
    val ancestorNames: List<String> = emptyList(),
    /** 목록 · 검색 항목에만 온다: 공정위 기업집단이면 true(고르기 줄이 "그룹" 배지를 붙인다) */
    val isBusinessGroup: Boolean = false,
    /** 목록 · 검색 · 하위 조직 항목에만 온다: 확인된 바로 아래 하위 조직 수(0이면 최하위 조직) */
    val childCount: Int? = null,
    /** 발견의 조직 목록에만 온다: 모집 중이거나 모집 예정인 공개 활동 수(화면의 "활동 n개") */
    val activityCount: Int? = null,
    /** 조직 한 건(`GET /v1/organizations/{id}`)에만 온다: 팔로워 수(서버 follow.md). 그 밖의 응답에는 없어 0이다 */
    val followerCount: Int = 0,
    /** 조직 한 건에만 온다: 내가 팔로우했는지. 비로그인이거나 한 건이 아니면 null */
    val following: Boolean? = null,
)

/** `GET /v1/organizations/{id}/children`의 한 쪽. [totalCount]는 쪽과 관계없는 바로 아래 하위 조직 수다 */
@Serializable
data class OrganizationPage(val items: List<Organization>, val totalCount: Int)

/**
 * 같은 이름의 조직을 가르는 한 줄: 상위 조직 사슬(`서울대학교 › 공과대학`)과 지역(`경기 수원시`). 목록 · 검색 항목은 이름 사슬
 * [Organization.ancestorNames]가, 프로필 응답은 상위 조직 객체 [Organization.ancestors]가 채워져 온다. 둘 다 없으면 null이다
 */
fun Organization.subtitle(): String? {
    val chain = ancestorNames.ifEmpty { ancestors.map { it.name } }.joinToString(" › ")
    return listOf(chain, region.orEmpty()).filter(String::isNotBlank).joinToString(" · ")
        .takeIf(String::isNotEmpty)
}
