package io.wid.dearby.app.navigation

import android.net.Uri
import io.wid.dearby.BuildConfig
import io.wid.dearby.widgets.tabbar.DearbyTab

// 앱이 받는 주소. 주소를 이동 그래프에 직접 묶지 않고 여기서 해석해 처리한다:
// 로그인 콜백이나 로그인을 거쳐 이어지는 링크(명함 저장 등)는 이동 그래프만으로 못 다룬다. iOS의 DeepLink와 같은 모양이다.
// 서버와 웹이 정한 경로 중 아래는 받는 화면이 아직 없어 Unrecognized로 둔다. 받는 이슈가 case로 올려 나눈다:
//   dearby://cards/{id}…              명함 교환(명함 QR → 웹 /cards/:id → 앱)
// 어느 앱이든 아무 값이나 실어 보낼 수 있으므로 경로와 쿼리는 믿을 수 없는 입력이다. case를 더할 때 모양과 길이를 엄격히 확인하고,
// code처럼 1회용 값이 든 주소는 로그에 남기지 않는다
sealed interface DeepLink {
    /** 탭 루트로 간다: `dearby://home` · `dearby://discover` · `dearby://cards` · `dearby://profile` */
    data class Tab(val tab: DearbyTab) : DeepLink

    /**
     * 애플 웹 로그인 끝(서버 auth.md "웹 방식(Android)"): `dearby://auth/apple?code=<UUID>` 또는 `?error=cancelled|failed`.
     * 둘 중 하나만 있다. code는 그 로그인을 시작한 앱의 verifier로만 바꿀 수 있다
     */
    data class AppleSignIn(val code: String?, val error: String?) : DeepLink

    /**
     * 디스코드 로그인 끝: `discord-<Client ID>:/authorize/callback?code=…&state=…` 또는 `?error=…&state=…`.
     * state가 보낸 값과 같은지는 로그인 쪽이 본다
     */
    data class DiscordSignIn(val code: String?, val state: String, val error: String?) : DeepLink

    /**
     * GitHub 인가 끝(연결 · 비공개 저장소 가져오기): `dearby://social-links/github?code=…&state=…` 또는 `?error=…&state=…`.
     * [callback]이 null이면 모양이 틀리거나 앱이 시작하지 않은 콜백(GitHub App 설치 뒤)이라 무시한다. 어느 쪽이든 1회용 code가 있을 수 있어
     * MainActivity가 intent 주소를 비운다. state가 보낸 값과 같은지는 GitHubController가 본다
     */
    data class GitHub(val callback: GitHubCallback?) : DeepLink

    /** 아직 받는 화면이 없는 경로이거나 모양이 틀린 주소. 이동 없이 무시한다 */
    data object Unrecognized : DeepLink

    companion object {
        private const val SCHEME = "dearby"
        private const val DISCORD_ISSUER = "https://discord.com"

        private val tabs =
            mapOf(
                "home" to DearbyTab.Home,
                "discover" to DearbyTab.Discover,
                "cards" to DearbyTab.Cards,
                "profile" to DearbyTab.Profile,
            )

        private val Uuid = Regex("""[0-9a-fA-F]{8}-([0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}""")

        // 앱이 만든 state: 32바이트 난수의 base64url(패딩 없음)
        private val State = Regex("""[A-Za-z0-9_-]{43}""")

        // 디스코드 인가 code와 OAuth 오류 이름. 모양을 문서로 정하지 않아 문자 종류와 길이만 막는다
        private val DiscordCode = Regex("""[A-Za-z0-9._~-]{1,256}""")
        private val OAuthError = Regex("""[a-z_]{1,64}""")

        /** 앱이 받는 scheme(`dearby`, 디스코드 Client ID가 있으면 `discord-<id>`)이 아니면 null */
        fun from(uri: Uri?): DeepLink? {
            val scheme = uri?.scheme?.lowercase() ?: return null
            return when {
                scheme == SCHEME -> dearby(uri)

                BuildConfig.DISCORD_CLIENT_ID.isNotEmpty() &&
                    scheme == "discord-${BuildConfig.DISCORD_CLIENT_ID}" -> discord(uri)

                else -> null
            }
        }

        private fun dearby(uri: Uri): DeepLink {
            val host = uri.host?.lowercase()
            if (host == "auth" && uri.path == "/apple") return apple(uri)
            if (host == "social-links" && uri.path == "/github") return github(uri)
            val isRoot = uri.path.isNullOrEmpty() || uri.path == "/"
            val tab = tabs[host]
            return if (isRoot && uri.query == null && uri.fragment == null && tab != null) {
                Tab(tab)
            } else {
                Unrecognized
            }
        }

        private fun apple(uri: Uri): DeepLink {
            if (uri.fragment != null) return Unrecognized
            val query = uri.singleQuery(allowed = setOf("code", "error")) ?: return Unrecognized
            val code = query["code"]
            val error = query["error"]
            val valid = when {
                code != null -> error == null && Uuid.matches(code)
                else -> error == "cancelled" || error == "failed"
            }
            return if (valid) AppleSignIn(code, error) else Unrecognized
        }

        private fun github(uri: Uri): DeepLink {
            if (uri.fragment != null) return GitHub(null)
            val query = uri.queryParameterNames.associateWith { uri.getQueryParameters(it) }
            return GitHub(GitHubCallback.parse(query))
        }

        private fun discord(uri: Uri): DeepLink {
            if (uri.path != "/authorize/callback" || uri.fragment != null) return Unrecognized
            val query =
                uri.singleQuery(
                    allowed = setOf("code", "state", "error", "error_description", "iss"),
                )
                    ?: return Unrecognized
            val state = query["state"]?.takeIf(State::matches) ?: return Unrecognized
            val code = query["code"]
            val error = query["error"]
            val iss = query["iss"]
            val valid = (iss == null || iss == DISCORD_ISSUER) &&
                when {
                    code != null -> error == null && DiscordCode.matches(code)
                    else -> error != null && OAuthError.matches(error)
                }
            return if (valid) DiscordSignIn(code, state, error) else Unrecognized
        }

        // 쿼리를 이름 → 값으로. 모르는 이름이 있거나 같은 이름이 두 번 오면 null(어느 값을 믿을지 모호하다)
        private fun Uri.singleQuery(allowed: Set<String>): Map<String, String>? {
            val names = queryParameterNames
            if (names.isEmpty() || !allowed.containsAll(names)) return null
            return names.associateWith { name ->
                getQueryParameters(name).singleOrNull() ?: return null
            }
        }
    }
}
