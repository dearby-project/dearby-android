package io.wid.dearby.entities.program

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid

/**
 * 서버 program.md의 공개 조회(로그인 없이도 된다. 잘못된 Bearer를 붙이면 조회도 401이라 목록은 붙이지 않는다).
 * 프로그램 한 건만 로그인했으면 Bearer를 붙인다: 응답의 `following`(내가 팔로우했는지)이 로그인한 사람에게만 온다
 */
class ProgramApi(private val api: ApiClient) {
    /** 프로그램 한 건. 없으면 404([io.wid.dearby.shared.api.ApiException]), id는 UUID 모양만 받는다 */
    suspend fun get(id: String): Program {
        require(isUuid(id))
        return api.get("/v1/programs/$id")
    }

    /**
     * 조직에 바로 딸린 프로그램의 한 쪽([page]는 0부터). 최근 활동 순이고 순서는 서버가 정한다.
     * 하위 조직의 프로그램은 들지 않는다. 없는 조직이면 404다
     */
    suspend fun organizationPrograms(
        organizationId: String,
        page: Int = 0,
        size: Int = PAGE_SIZE,
    ): ProgramPage {
        require(isUuid(organizationId))
        return api.get(
            "/v1/organizations/$organizationId/programs",
            query = mapOf("page" to page.toString(), "size" to size.toString()),
            authenticated = false,
        )
    }

    /**
     * 조직 페이지의 "이 조직에 등록된 활동"(서버 affiliation.md "활동 등록"): 그 조직과 모든 하위 조직에 소속 회원이 등록한 공개 프로그램,
     * 등록 순. 조직이 연 프로그램([organizationPrograms])과 섞지 않는다. 쪽이 없다(서버가 모두 준다)
     */
    suspend fun registeredPrograms(organizationId: String): List<Program> {
        require(isUuid(organizationId))
        return api.get<ProgramSearchPage>(
            "/v1/organizations/$organizationId/registered-programs",
            authenticated = false,
        ).items
    }

    /** 이름 검색(서버 discover.md "검색"): 공개 프로그램 가운데 이름에 그 글자가 든 것, 이름 순의 첫 쪽 */
    suspend fun search(query: String): List<Program> = api.get<ProgramSearchPage>(
        "/v1/programs",
        query = mapOf("q" to query, "size" to PAGE_SIZE.toString()),
        authenticated = false,
    ).items

    companion object {
        const val PAGE_SIZE = 20
    }
}
