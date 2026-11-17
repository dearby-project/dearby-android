package io.wid.dearby.app.navigation

import android.net.Uri
import io.wid.dearby.BuildConfig
import io.wid.dearby.core.exchangeCodeFromUrl
import io.wid.dearby.entities.card.isClaimCode
import io.wid.dearby.entities.notification.NotificationTarget
import io.wid.dearby.entities.notification.notificationTarget
import io.wid.dearby.entities.profile.isHandleFormat
import io.wid.dearby.shared.lib.isUuid
import io.wid.dearby.widgets.tabbar.DearbyTab

// 앱이 받는 주소(`dearby://…`와 앱 링크 `https://dearby.wid.io.kr/…`). 주소를 이동 그래프에 직접 묶지 않고 여기서 해석해 처리한다:
// 로그인 콜백이나 로그인을 거쳐 이어지는 링크(명함 저장 등)는 이동 그래프만으로 못 다룬다. iOS의 DeepLink와 같은 모양이다.
// 서버와 웹이 정한 경로 중 아래는 받는 화면이 아직 없어 Unrecognized로 둔다. 받는 이슈가 case로 올려 나눈다:
//   dearby://cards/{id}…              (옛 명함 링크. 지금 명함 QR은 앱 링크 /x#코드다)
// 어느 앱이든 아무 값이나 실어 보낼 수 있으므로 경로와 쿼리는 믿을 수 없는 입력이다. case를 더할 때 모양과 길이를 엄격히 확인하고,
// code처럼 1회용 값이 든 주소는 로그에 남기지 않는다
sealed interface DeepLink {
    /**
     * 탭 루트로 간다: `dearby://home` · `dearby://discover` · `dearby://cards`(QR 탭. 바로가기 "QR 교환"과 옛 링크) ·
     * `dearby://qr` · `dearby://contacts` · `dearby://profile`
     */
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

    /** 활동 상세: `https://<웹 주소>/activities/{id}`. id는 UUID 모양만 받는다 */
    data class Activity(val id: String) : DeepLink

    /** 프로그램 화면: `https://<웹 주소>/programs/{id}` */
    data class Program(val id: String) : DeepLink

    /** 조직 화면: `https://<웹 주소>/organizations/{id}` */
    data class Organization(val id: String) : DeepLink

    /** 다른 사람 프로필: `https://<웹 주소>/users/{handle}`. 핸들은 형식에 맞는 것만 받는다 */
    data class User(val handle: String) : DeepLink

    /**
     * 명함 QR: `https://<웹 주소>/x#<코드>`(기기 카메라로 찍어 앱이 열린 경우). [code]는 1회용이라 로그에 남기지 않고
     * MainActivity가 intent 주소를 비운다. 명함 탭의 받기 흐름으로 넘긴다
     */
    data class Exchange(val code: String) : DeepLink

    /**
     * 웹에서 받아 둔 명함 옮기기(card-exchange.md "가입한 뒤 옮기기"): 앱 링크 `https://<웹 주소>/claim#<코드>`, 또는 Android
     * 웹의 "앱 열기"가 `intent://claim#Intent;scheme=dearby;…;S.claim_code=<코드>;end`로 여는 `dearby://claim` + 문자열 extra
     * `claim_code`(조각 `dearby://claim#<코드>`도 받는다). [code]는 1회용이라 로그에 남기지 않고 MainActivity가 intent의 주소와
     * extra를 비운다
     */
    data class Claim(val code: String) : DeepLink

    /**
     * 시스템 알림을 눌렀다(README "푸시"). [notificationId]로 읽음을 부르고 [target]으로 간다. 알림 intent는 우리 앱이 만들지만
     * MainActivity가 열려 있어 다른 앱도 같은 action을 보낼 수 있으므로 id는 UUID 모양만 받는다
     */
    data class Notification(val notificationId: String?, val target: NotificationTarget) : DeepLink

    /**
     * 소속 인증 메일의 링크(Firebase 이메일 링크가 돌아오는 `https://<웹 주소>/verify-affiliation?apiKey=…&oobCode=…&mode=signIn…`).
     * [link]는 1회용 `oobCode`가 든 주소 전체라 로그에 남기지 않고 MainActivity가 intent 주소를 비운다. 설정 › 소속에서 이어 간다
     */
    data class AffiliationLink(val link: String) : DeepLink

    /**
     * 행사 진행 중 알림을 눌렀다(README "행사 진행 중 알림"): 그 활동의 시간표 "내 일정". 주소가 아니라 알림 intent의 extra로 오고
     * id는 UUID 모양만 받는다
     */
    data class MySchedule(val activityId: String) : DeepLink

    /** 아직 받는 화면이 없는 경로이거나 모양이 틀린 주소. 이동 없이 무시한다 */
    data object Unrecognized : DeepLink

    companion object {
        private const val SCHEME = "dearby"

        /** 시스템 알림의 data(푸시 data 그대로)에서 읽는다 */
        fun fromNotification(data: Map<String, String>): DeepLink = Notification(
            notificationId = data["notificationId"]?.takeIf(::isUuid),
            target = notificationTarget(data["type"].orEmpty(), data["activityId"], data),
        )

        /** 앱 링크로 받는 웹 호스트(매니페스트의 autoVerify intent-filter와 같은 값) */
        private const val APP_LINK_HOST = "dearby.wid.io.kr"
        private const val DISCORD_ISSUER = "https://discord.com"

        private val tabs =
            mapOf(
                "home" to DearbyTab.Home,
                "discover" to DearbyTab.Discover,
                "cards" to DearbyTab.Qr,
                "qr" to DearbyTab.Qr,
                "contacts" to DearbyTab.Contacts,
                "profile" to DearbyTab.Profile,
            )

        private val Uuid = Regex("""[0-9a-fA-F]{8}-([0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}""")

        // 앱이 만든 state: 32바이트 난수의 base64url(패딩 없음)
        private val State = Regex("""[A-Za-z0-9_-]{43}""")

        // 디스코드 인가 code와 OAuth 오류 이름. 모양을 문서로 정하지 않아 문자 종류와 길이만 막는다
        private val DiscordCode = Regex("""[A-Za-z0-9._~-]{1,256}""")
        private val OAuthError = Regex("""[a-z_]{1,64}""")

        /** intent에 실려 오는 이관 코드의 extra 이름(웹의 `intent://` 주소가 정한다) */
        const val CLAIM_CODE_EXTRA = "claim_code"

        /**
         * 앱이 받는 scheme(`dearby`, 디스코드 Client ID가 있으면 `discord-<id>`)이 아니면 null.
         * [claimExtra]는 intent의 문자열 extra `claim_code`(`dearby://claim`에서만 읽는다)
         */
        fun from(uri: Uri?, claimExtra: String? = null): DeepLink? {
            val scheme = uri?.scheme?.lowercase() ?: return null
            return when {
                scheme == SCHEME -> dearby(uri, claimExtra)

                // 앱 링크(https). 매니페스트가 받는 호스트의 주소만 본다
                scheme == "https" && uri.host.equals(APP_LINK_HOST, ignoreCase = true) -> web(uri)

                BuildConfig.DISCORD_CLIENT_ID.isNotEmpty() &&
                    scheme == "discord-${BuildConfig.DISCORD_CLIENT_ID}" -> discord(uri)

                else -> null
            }
        }

        /**
         * 웹 주소(앱 링크): 웹의 경로를 앱의 화면으로 옮긴다. 화면이 없는 경로는 브라우저로 되돌리지 않고 가까운 탭 루트로 보낸다.
         * 경로의 id · 핸들은 믿을 수 없는 입력이라 모양이 맞을 때만 그 화면으로 간다(틀리면 탭 루트).
         * `/x#<코드>`는 코어의 `exchangeCodeFromUrl`이 이 빌드의 웹 주소와 견줘 코드를 꺼낸다: 웹 주소가 다른 빌드
         * (Debug 기본값 10.0.2.2)에서는 코드를 받지 않고 명함 탭만 연다(다른 서버의 코드를 이 서버에 보내지 않는다)
         */
        private fun web(uri: Uri): DeepLink {
            val segments = uri.pathSegments
            val first = segments.firstOrNull()?.lowercase()
            val second = segments.getOrNull(1)
            val single = segments.size == 2
            return when (first) {
                null, "home" -> Tab(DearbyTab.Home)

                "x" -> exchangeCodeFromUrl(uri.toString(), BuildConfig.DEARBY_WEB_ORIGIN)
                    ?.let(::Exchange) ?: Tab(DearbyTab.Qr)

                "cards" -> Tab(DearbyTab.Qr)

                // 코드가 없거나 모양이 틀리면 옮길 것 없이 연락처 탭을 연다
                "claim" -> uri.fragment?.takeIf { segments.size == 1 && isClaimCode(it) }
                    ?.let(::Claim) ?: Tab(DearbyTab.Contacts)

                "discover" -> Tab(DearbyTab.Discover)

                "activities" -> second?.takeIf { single && Uuid.matches(it) }?.let(::Activity)
                    ?: Tab(DearbyTab.Home)

                "programs" -> second?.takeIf { single && Uuid.matches(it) }?.let(::Program)
                    ?: Tab(DearbyTab.Discover)

                "organizations" ->
                    second?.takeIf { single && Uuid.matches(it) }?.let(::Organization)
                        ?: Tab(DearbyTab.Discover)

                // Firebase 링크 확인은 SDK가 한다(모양 · 길이만 막는다)
                "verify-affiliation" -> uri.toString().takeIf {
                    segments.size == 1 && it.length <= 4096 &&
                        uri.getQueryParameter("oobCode") != null
                }?.let(::AffiliationLink) ?: Tab(DearbyTab.Profile)

                "users" -> second?.lowercase()?.takeIf { single && isHandleFormat(it) }?.let(::User)
                    ?: Tab(DearbyTab.Home)

                else -> Unrecognized
            }
        }

        private fun dearby(uri: Uri, claimExtra: String?): DeepLink {
            val host = uri.host?.lowercase()
            if (host == "auth" && uri.path == "/apple") return apple(uri)
            if (host == "social-links" && uri.path == "/github") return github(uri)
            val isRoot = uri.path.isNullOrEmpty() || uri.path == "/"
            if (host == "claim") {
                val code = uri.fragment ?: claimExtra
                return if (isRoot && uri.query == null && isClaimCode(code)) {
                    Claim(code!!)
                } else {
                    Unrecognized
                }
            }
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
