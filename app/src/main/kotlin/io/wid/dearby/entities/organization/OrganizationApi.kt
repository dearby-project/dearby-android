package io.wid.dearby.entities.organization

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid

/** 서버 organization.md의 공개 조회(로그인 없이. 잘못된 Bearer를 붙이면 조회도 401이라 붙이지 않는다) */
class OrganizationApi(private val api: ApiClient) {
    /** 조직 한 건. 없거나 미확인이면 404([io.wid.dearby.shared.api.ApiException]), id는 UUID 모양만 받는다 */
    suspend fun get(id: String): Organization {
        require(isUuid(id))
        return api.get("/v1/organizations/$id", authenticated = false)
    }

    /** 바로 아래 하위 조직의 한 쪽([page]는 0부터). 순서는 서버가 정한다 */
    suspend fun children(id: String, page: Int = 0, size: Int = PAGE_SIZE): OrganizationPage {
        require(isUuid(id))
        return api.get(
            "/v1/organizations/$id/children",
            query = mapOf("page" to page.toString(), "size" to size.toString()),
            authenticated = false,
        )
    }

    /**
     * 이름 검색(서버 organization.md "GET /v1/organizations"의 `q`)으로 찾은 확인된 조직의 한 쪽([page]는 0부터).
     * 서버가 검색어의 공백 · 한글 조합을 정리하고 지역 낱말("청주", "충북")도 보며, 100자를 넘으면 400이라 부르는 쪽이 자른다
     */
    suspend fun search(query: String, page: Int = 0, size: Int = PAGE_SIZE): OrganizationPage =
        api.get(
            "/v1/organizations",
            query = mapOf("q" to query, "page" to page.toString(), "size" to size.toString()),
            authenticated = false,
        )

    companion object {
        const val PAGE_SIZE = 20
    }
}
