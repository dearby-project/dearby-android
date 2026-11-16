package io.wid.dearby.entities.affiliation

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid

/** 소속 · 동아리 등록 요청(서버 affiliation.md). 모두 로그인이 필요하다 */
class AffiliationApi(private val api: ApiClient) {
    suspend fun mine(): MyAffiliations = api.get("/v1/affiliations/me")

    /**
     * 기관 이메일로 소속을 인증한다(다시 인증도 같다). [idToken]은 기관 주소로 받은 Firebase 이메일 링크로 로그인해 받은 ID 토큰이다.
     * 실패 code: `EMAIL_DOMAIN_MISMATCH` · `ORGANIZATION_NOT_LEAF` · `CLUB_USES_PARTICIPATION`(400), `ORGANIZATION_HAS_NO_DOMAIN`(409),
     * `EMAIL_TOKEN_INVALID` · `EMAIL_TOKEN_ALREADY_USED`(400), 429, `EMAIL_VERIFICATION_DISABLED`(503)
     */
    suspend fun verify(organizationId: String, idToken: String): Affiliation {
        require(isUuid(organizationId))
        return api.post("/v1/affiliations", AffiliationBody(organizationId, idToken))
    }

    suspend fun remove(id: String) {
        require(isUuid(id))
        api.delete("/v1/affiliations/$id")
    }

    suspend fun myClubRequests(): List<ClubRequest> =
        api.get<ClubRequestList>("/v1/club-requests/me").items

    /** 동아리 등록을 요청한다(201). 입력이 규칙에 맞지 않으면 400(`name` · `description` · `officialUrl`) */
    suspend fun requestClub(
        name: String,
        description: String?,
        officialUrl: String,
        parentOrganizationId: String?,
    ): ClubRequest {
        require(ClubRequestRules.validParent(parentOrganizationId))
        return api.post(
            "/v1/club-requests",
            ClubRequestBody(name, description, officialUrl, parentOrganizationId),
        )
    }

    companion object {
        const val DISABLED = "EMAIL_VERIFICATION_DISABLED"
    }
}
