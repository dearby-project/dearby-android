package io.wid.dearby.entities.organization

import io.wid.dearby.BuildConfig

private val DomainShape = Regex("""[a-z0-9]([a-z0-9.-]*[a-z0-9])?""")

/**
 * 조직 썸네일에 쓸 로고 주소 후보를 서버 계약 순서대로 돌려준다(organization.md "썸네일"): 보여 줄 로고 → 자동 아이콘 →
 * 회사의 홈페이지 도메인 로고(Brandfetch). 이미지 하나가 실패하면 그리는 쪽이 다음 후보로 넘어가고, 모두 없으면 첫 글자다.
 * 종류 아이콘 단계는 디자인 시스템에 아직 없어(fixabley/dearby-design-system#98) 건너뛴다.
 *
 * Brandfetch는 회사(`kind`가 `COMPANY`)이고 도메인이 있고 [brandfetchClientId]가 있을 때만 부른다. 학교 · 정부기관은
 * 교육청 · 기관 공용 주소를 써서 상위 도메인의 로고가 돌아오고(#219), 종류를 모르면 부르지 않는다.
 * Brandfetch 약관상 내려받아 저장하지 않고 이미지로 바로 띄우기만 한다(Coil의 기본 메모리 · 디스크 캐시는 그대로 둔다)
 */
fun OrganizationSummary.logoCandidates(
    brandfetchClientId: String = BuildConfig.BRANDFETCH_CLIENT_ID,
): List<String> = listOfNotNull(logoUrl, autoIconUrl, brandfetchUrl(brandfetchClientId))

private fun OrganizationSummary.brandfetchUrl(clientId: String): String? {
    val domain = homepageDomain?.takeIf(DomainShape::matches)
    if (kind != "COMPANY" || domain == null || clientId.isEmpty()) return null
    return "https://cdn.brandfetch.io/$domain/fallback/404/icon?c=$clientId"
}
