package io.wid.dearby.shared.storage

/**
 * 암호화해 두는 작은 문자열 저장소(로그인 토큰, 진행 중인 로그인의 verifier).
 * 앱은 [SecureStore](Android Keystore)를 쓰고, android.*를 모르는 쪽(세션)은 이 인터페이스만 본다
 */
interface SecureStorage {
    /** 없거나 풀 수 없으면 null(풀 수 없던 값은 지운다) */
    fun read(key: String): String?

    /** null이면 지운다. 디스크에 쓴 뒤 돌아온다 */
    fun write(key: String, value: String?)
}
