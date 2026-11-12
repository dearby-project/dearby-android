package io.wid.dearby.entities.category

import io.wid.dearby.shared.api.ApiClient

/** 서버 job-category.md의 직무 분류 나무. 로그인 없이 읽는다(잘못된 Bearer를 붙이면 조회도 401이라 붙이지 않는다) */
class JobCategoryApi(private val api: ApiClient) {
    suspend fun tree(): List<CategoryNode> =
        api.get<CategoryTree>("/v1/job-categories", authenticated = false).items
}
