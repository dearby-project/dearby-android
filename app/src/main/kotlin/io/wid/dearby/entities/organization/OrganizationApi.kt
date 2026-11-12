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

    companion object {
        const val PAGE_SIZE = 20
    }
}
