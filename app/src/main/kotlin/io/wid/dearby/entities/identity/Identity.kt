package io.wid.dearby.entities.identity

import kotlinx.serialization.Serializable

/**
 * 연결된 로그인 하나(`GET /v1/identities/me`, 서버 auth.md "내 계정"). 끊은 연결은 오지 않는다.
 * [provider]는 서버가 쓰는 소문자 이름(`apple` · `google` · `discord`)을 문자열로 받아, 앱이 모르는 제공자가 와도 목록 전체를 읽는다
 */
@Serializable
data class Identity(
    val provider: String,
    val email: String? = null,
    val displayName: String? = null,
)

@Serializable
internal data class IdentityList(val items: List<Identity>)
