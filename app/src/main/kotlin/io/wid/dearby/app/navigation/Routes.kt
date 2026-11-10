package io.wid.dearby.app.navigation

import io.wid.dearby.widgets.tabbar.DearbyTab
import kotlinx.serialization.Serializable

// 탭 루트 목적지(타입 안전 라우트). 탭 안쪽 화면은 화면을 만드는 이슈가 이 옆에 더한다
@Serializable
data object HomeRoute

@Serializable
data object DiscoverRoute

@Serializable
data object CardsRoute

@Serializable
data object ProfileRoute

/** 다른 사람 프로필(교환 전). 탭 루트가 아니라 탭 막대가 숨는다. [handle]은 믿을 수 없는 입력이라 요청 전에 형식을 확인한다 */
@Serializable
data class UserProfileRoute(val handle: String)

val DearbyTab.route: Any
    get() =
        when (this) {
            DearbyTab.Home -> HomeRoute
            DearbyTab.Discover -> DiscoverRoute
            DearbyTab.Cards -> CardsRoute
            DearbyTab.Profile -> ProfileRoute
        }
