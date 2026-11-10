package io.wid.dearby.entities.identity

import io.wid.dearby.shared.api.ApiClient

/** 서버 auth.md의 연결된 로그인 목록 · 해제(로그인한 사용자용). 연결은 로그인과 증표 받기가 같아 features/auth가 한다 */
class IdentityApi(private val api: ApiClient) {
    suspend fun list(): List<Identity> = api.get<IdentityList>("/v1/identities/me").items

    /**
     * 연결을 끊는다. 마지막 로그인 수단이면 409 `LAST_SIGN_IN_METHOD`, 연결돼 있지 않으면 404인 ApiException이다.
     * [provider]는 서버의 소문자 이름이다(연결 주소의 `apple-web`이 아니라 `apple`)
     */
    suspend fun unlink(provider: String) {
        api.delete("/v1/identities/$provider")
    }
}
