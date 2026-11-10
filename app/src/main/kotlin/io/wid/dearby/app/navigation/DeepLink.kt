package io.wid.dearby.app.navigation

import android.net.Uri
import io.wid.dearby.widgets.tabbar.DearbyTab

// 앱이 받는 `dearby://` 주소. 주소를 이동 그래프에 직접 묶지 않고 여기서 해석해 DearbyApp이 처리한다:
// 로그인 시트나 로그인을 거쳐 이어지는 링크(명함 저장 등)는 이동 그래프만으로 못 다룬다. iOS의 DeepLink와 같은 모양이다.
// 서버와 웹이 정한 경로 중 아래는 받는 화면이 아직 없어 Unrecognized로 둔다. 받는 이슈가 case로 올려 나눈다:
//   dearby://cards/{id}…              명함 교환(명함 QR → 웹 /cards/:id → 앱)
//   dearby://auth/apple?code=…|error= 애플 웹 로그인 끝(서버 303). code는 1회용이라 주소를 로그에 남기지 않는다
//   dearby://social-links/github      GitHub 연결 콜백
// 어느 앱이든 아무 값이나 실어 보낼 수 있으므로 경로와 쿼리는 믿을 수 없는 입력이다. case를 더할 때 모양과 길이를 엄격히 확인한다
sealed interface DeepLink {
    /** 탭 루트로 간다: `dearby://home` · `dearby://discover` · `dearby://cards` · `dearby://profile` */
    data class Tab(val tab: DearbyTab) : DeepLink

    /** 아직 받는 화면이 없는 경로. 이동 없이 무시한다 */
    data object Unrecognized : DeepLink

    companion object {
        private const val SCHEME = "dearby"

        private val tabs =
            mapOf(
                "home" to DearbyTab.Home,
                "discover" to DearbyTab.Discover,
                "cards" to DearbyTab.Cards,
                "profile" to DearbyTab.Profile,
            )

        /** `dearby` 스킴이 아니면 null */
        fun from(uri: Uri?): DeepLink? {
            if (uri?.scheme?.lowercase() != SCHEME) return null
            val isRoot = uri.path.isNullOrEmpty() || uri.path == "/"
            val tab = tabs[uri.host?.lowercase()]
            return if (isRoot && uri.query == null && uri.fragment == null && tab != null) {
                Tab(tab)
            } else {
                Unrecognized
            }
        }
    }
}
