package io.wid.dearby.app.navigation

/**
 * GitHub 인가가 앱으로 돌아온 주소(`dearby://social-links/github?code=…&state=…` 또는 `?error=…&state=…`)의 쿼리.
 * 1회용 [code]가 들어 있어 data class가 아니다: toString에 싣지 않아 로그에 남지 않는다. 화면 상태나 링크 대기열에 담지 않는다.
 * android.*를 쓰지 않는다
 */
class GitHubCallback internal constructor(
    val code: String?,
    val state: String,
    val error: String?,
) {
    override fun toString() = "GitHubCallback"

    companion object {
        // 앱이 만든 state: 32바이트 난수의 base64url(패딩 없음)
        private val State = Regex("""[A-Za-z0-9_-]{43}""")

        // GitHub 인가 code와 OAuth 오류 이름. 모양을 문서로 정하지 않아 문자 종류와 길이만 막는다(서버는 code를 512자까지 받는다)
        private val Code = Regex("""[A-Za-z0-9._~-]{1,512}""")
        private val ErrorName = Regex("""[a-z_]{1,64}""")

        private val Allowed =
            setOf("code", "state", "error", "error_description", "error_uri", "iss")

        private const val ISSUER = "https://github.com"

        /**
         * [query]는 이름 → 값들. 모르는 이름이 있거나(GitHub App 설치 뒤 콜백의 `installation_id` · `setup_action` 포함: 앱이 시작하지 않은
         * 인가라 PKCE도 state도 믿을 수 없다) 같은 이름이 두 번 오거나 모양이 틀리면 null이다
         */
        fun parse(query: Map<String, List<String>>): GitHubCallback? {
            if (query.isEmpty() || !Allowed.containsAll(query.keys)) return null
            val single = query.mapValues { it.value.singleOrNull() ?: return null }
            val state = single["state"]?.takeIf(State::matches) ?: return null
            val code = single["code"]
            val error = single["error"]
            val iss = single["iss"]
            val valid = (iss == null || iss == ISSUER) &&
                when {
                    code != null -> error == null && Code.matches(code)
                    else -> error != null && ErrorName.matches(error)
                }
            return if (valid) GitHubCallback(code, state, error) else null
        }
    }
}
