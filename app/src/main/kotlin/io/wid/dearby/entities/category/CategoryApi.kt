package io.wid.dearby.entities.category

import io.wid.dearby.shared.api.ApiClient

/**
 * 서버 job-category.md의 직무 분류 나무. 로그인 없이 읽는다(잘못된 Bearer를 붙이면 조회도 401이라 붙이지 않는다).
 * 운영자가 관리하는 짧은 목록이라 한 번 받으면 프로세스가 사는 동안 나눠 쓰고, 받지 못하면 예외를 그대로 던지고
 * 아무것도 남기지 않아 다음 부르기가 다시 받는다
 */
class CategoryApi(private val api: ApiClient) {
    @Volatile
    private var jobs: List<CategoryNode>? = null

    suspend fun jobTree(): List<CategoryNode> =
        jobs ?: tree("/v1/job-categories").also { jobs = it }

    private suspend fun tree(path: String): List<CategoryNode> =
        api.get<CategoryTree>(path, authenticated = false).items
}
