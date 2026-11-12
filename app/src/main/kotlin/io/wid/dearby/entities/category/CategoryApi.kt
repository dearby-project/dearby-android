package io.wid.dearby.entities.category

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable

/**
 * 조직에서 쓸 직급(`GET /v1/organizations/{id}/rank-categories`). [rankCategory]는 쓸 직급의 뿌리 노드와 그 아래 분류 모두이고
 * 쓸 것이 없으면 null이다. [source]는 [SOURCE_SELF] · [SOURCE_ANCESTOR] · [SOURCE_DEFAULT] · null(쓸 것 없음)이며
 * 서버가 늘려도 깨지지 않게 문자열로 받는다. [sourceOrganization]은 SELF · ANCESTOR일 때 붙인 조직이다
 */
@Serializable
data class OrganizationRanks(
    val source: String? = null,
    val sourceOrganization: RankSourceOrganization? = null,
    val rankCategory: CategoryNode? = null,
) {
    companion object {
        const val SOURCE_SELF = "SELF"
        const val SOURCE_ANCESTOR = "ANCESTOR"
        const val SOURCE_DEFAULT = "DEFAULT"
    }
}

@Serializable
data class RankSourceOrganization(val id: String, val name: String)

/**
 * 서버 job-category.md · rank-category.md의 분류 나무와 조직에서 쓸 직급. 모두 로그인 없이 읽는다(잘못된 Bearer를 붙이면
 * 조회도 401이라 붙이지 않는다). 나무는 운영자가 관리하는 짧은 목록이라 한 번 받으면 프로세스가 사는 동안 나눠 쓴다.
 * 받지 못하면 예외를 그대로 던지고 아무것도 남기지 않아 다음 부르기가 다시 받는다
 */
class CategoryApi(private val api: ApiClient) {
    @Volatile
    private var jobs: List<CategoryNode>? = null

    @Volatile
    private var ranks: List<CategoryNode>? = null

    suspend fun jobTree(): List<CategoryNode> =
        jobs ?: tree("/v1/job-categories").also { jobs = it }

    suspend fun rankTree(): List<CategoryNode> =
        ranks ?: tree("/v1/rank-categories").also { ranks = it }

    /** 고른 조직에서 쓸 직급(조직마다 달라 저장하지 않는다). 미확인 조직 · 종류를 모르는 조직은 [OrganizationRanks.rankCategory]가 null이고 없는 조직은 404 */
    suspend fun ranksFor(organizationId: String): OrganizationRanks {
        require(isUuid(organizationId))
        return api.get("/v1/organizations/$organizationId/rank-categories", authenticated = false)
    }

    private suspend fun tree(path: String): List<CategoryNode> =
        api.get<CategoryTree>(path, authenticated = false).items
}
