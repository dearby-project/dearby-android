package io.wid.dearby.entities.program

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid

/** 서버 program.md의 공개 조회(로그인 없이. 잘못된 Bearer를 붙이면 조회도 401이라 붙이지 않는다) */
class ProgramApi(private val api: ApiClient) {
    /** 프로그램 한 건. 없으면 404([io.wid.dearby.shared.api.ApiException]), id는 UUID 모양만 받는다 */
    suspend fun get(id: String): Program {
        require(isUuid(id))
        return api.get("/v1/programs/$id", authenticated = false)
    }
}
