package io.wid.dearby.entities.project

import io.wid.dearby.shared.api.ApiClient
import kotlinx.serialization.Serializable

@Serializable
private data class Projects(val items: List<Project>)

private val ProjectId = Regex("""[0-9a-fA-F]{8}-([0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}""")

/**
 * 서버 project.md의 프로젝트 API와 profile.md의 GitHub 저장소 목록 · 기여 수(로그인한 사용자용, Bearer를 붙인다).
 * 경로에 들어가는 id는 UUID 모양만 받는다(경로 조각에 `/` 등이 들어가지 않게)
 */
class ProjectApi(private val api: ApiClient) {
    /** 내 프로젝트(만든 순서) */
    suspend fun mine(): List<Project> = api.get<Projects>("/v1/projects/me").items

    /** 만든다(목록 맨 뒤에 붙는다). 이미 20개면 409 `PROJECT_LIMIT_REACHED` */
    suspend fun create(body: ProjectBody): Project =
        api.post<ProjectBody, Project>("/v1/projects", body)

    /** 폼 하나를 통째로 고친다 */
    suspend fun update(id: String, body: ProjectBody): Project {
        require(ProjectId.matches(id))
        return api.put<ProjectBody, Project>("/v1/projects/$id", body)
    }

    suspend fun delete(id: String) {
        require(ProjectId.matches(id))
        api.delete("/v1/projects/$id")
    }

    /** 앱 링크 미리 보기. 주소는 쿼리 값으로 인코딩되어 나간다. 틀린 주소는 400 */
    suspend fun preview(url: String): RelatedAppPreview =
        api.get("/v1/related-apps/preview", query = mapOf("url" to url))

    /** 연결한 GitHub 계정의 공개 저장소(최근 push 순, 쪽마다 100개). [page]는 1부터 */
    suspend fun publicRepositories(page: Int): GitHubRepositoryPage =
        api.get("/v1/social-links/github/repositories", query = mapOf("page" to page.toString()))

    /** Dearby GitHub App에 내어 준 저장소(비공개 · 조직 포함). code는 한 번만 쓸 수 있다 */
    suspend fun grantedRepositories(body: GitHubAuthorizationBody): GitHubRepositoryPage =
        api.post<GitHubAuthorizationBody, GitHubRepositoryPage>(
            "/v1/social-links/github/repositories",
            body,
        )

    /** 저장소 1개부터 10개까지의 내 기여 수(보낸 순서로 온다). 서버가 센 숫자를 7일 기록했다가 저장할 때 붙인다 */
    suspend fun contributions(fullNames: List<String>): List<ContributionCount> =
        api.post<ContributionsBody, ContributionCounts>(
            "/v1/social-links/github/contributions",
            ContributionsBody(fullNames),
        ).items

    /** GitHub 연결(`POST /v1/social-links/github`). 성공하면 프로필의 소셜 링크에 github가 생긴다 */
    suspend fun connectGitHub(body: GitHubAuthorizationBody) {
        api.post<GitHubAuthorizationBody, ConnectedLink>("/v1/social-links/github", body)
    }
}

@Serializable
private data class ConnectedLink(val type: String? = null)
