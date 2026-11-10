package io.wid.dearby.entities.project

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// 저장하지 않는 조회들의 응답과 요청 모양(서버 project.md "미리 보기", profile.md "GitHub 저장소 목록·가져오기" · "GitHub 기여 수").
// 서버 코드가 문서보다 넓은 곳(null을 줄 수 있는 칸)은 받는 쪽이 깨지지 않게 nullable로 읽는다

/**
 * 링크 미리 보기(`GET /v1/related-apps/preview?url=`). 저장된 관련 앱과 같은 칸이지만 App Store에서 찾지 못했거나
 * Google Play · 웹이면 `name`이 null이다. 서버가 더 주는 `firstReleasedAt`은 쓰지 않는다(작업 기간 제안은 범위 밖)
 */
@Serializable
data class RelatedAppPreview(
    val appLinkType: String,
    val appPlatform: String,
    /** 서버가 저장하는 모양으로 바꾼 주소 */
    val url: String,
    val name: String? = null,
    val iconUrl: String? = null,
    val developer: String? = null,
    val released: Boolean? = null,
    val appSource: String? = null,
) {
    /** 폼에 넣을 관련 앱. 서버가 이름을 주지 못했으면 사용자가 넣은 [typedName]을 쓴다 */
    fun toApp(typedName: String) = RelatedApp(
        appLinkType = appLinkType,
        appPlatform = appPlatform,
        url = url,
        name = name ?: typedName,
        iconUrl = iconUrl,
        developer = developer,
        released = released,
        appSource = appSource,
    )
}

/** 가져올 수 있는 GitHub 저장소(`GET · POST /v1/social-links/github/repositories`의 한 항목). 날짜 칸은 쓰지 않는다 */
@Serializable
data class GitHubRepositorySummary(
    val fullName: String,
    @SerialName("private") val isPrivate: Boolean = false,
    val owned: Boolean = false,
    val fork: Boolean = false,
)

/**
 * 저장소 목록의 한 쪽. 공개 목록(GET)은 [nextPage]가 다음 쪽 번호(마지막이면 null), 가져오기(POST)는 늘 null이고
 * [truncated]가 상한이나 기한에 걸려 일부만 읽었다는 뜻이다
 */
@Serializable
data class GitHubRepositoryPage(
    val items: List<GitHubRepositorySummary> = emptyList(),
    val nextPage: Int? = null,
    val truncated: Boolean = false,
)

/** 내 기여 수 세기 한 줄(`POST /v1/social-links/github/contributions`). [importRequired]면 볼 수 없는 저장소라 숫자가 모두 null이다 */
@Serializable
data class ContributionCount(
    val fullName: String,
    val commitCount: Int? = null,
    val issueCount: Int? = null,
    val pullRequestCount: Int? = null,
    val importRequired: Boolean = false,
) {
    val hasAnyCount: Boolean get() = commitCount != null || issueCount != null ||
        pullRequestCount != null
}

@Serializable
internal data class ContributionCounts(val items: List<ContributionCount> = emptyList())

@Serializable
internal data class ContributionsBody(val fullNames: List<String>)

/** GitHub 인가 결과를 서버에 보내는 본문(연결 · 저장소 가져오기가 함께 쓴다). 설치 화면에서 바로 돌아온 code만 verifier가 없는데 앱은 늘 보낸다 */
@Serializable
data class GitHubAuthorizationBody(
    val code: String,
    val codeVerifier: String? = null,
    val redirectUri: String,
)

/** 가져온 저장소(맨 위)와 공개 저장소를 합친 목록. 같은 이름(대소문자 무시)은 앞의 것 하나만 */
fun mergeRepositories(
    granted: List<GitHubRepositorySummary>,
    public: List<GitHubRepositorySummary>,
): List<GitHubRepositorySummary> {
    val seen = HashSet<String>()
    return (granted + public).filter { seen.add(it.fullName.lowercase()) }
}
