package io.wid.dearby.features.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

private val random = SecureRandom()
private val base64Url = Base64.getUrlEncoder().withoutPadding()

/** 32바이트 난수의 base64url(패딩 없음, 43자). PKCE verifier(RFC 7636의 문자 범위 안), 애플 웹 방식 verifier, state에 쓴다 */
internal fun randomToken(): String = base64Url.encodeToString(ByteArray(32).also(random::nextBytes))

/** BASE64URL(SHA-256(value)), 패딩 없음(43자). 디스코드 code_challenge(S256)와 애플 verifierHash */
internal fun sha256Base64Url(value: String): String =
    base64Url.encodeToString(MessageDigest.getInstance("SHA-256").digest(value.toByteArray()))

/** 시간 차로 값을 알아내지 못하게 한 같은지 비교(state 확인) */
internal fun constantTimeEquals(a: String, b: String) =
    MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
