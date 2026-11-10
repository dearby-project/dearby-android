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

val DearbyTab.route: Any
    get() =
        when (this) {
            DearbyTab.Home -> HomeRoute
            DearbyTab.Discover -> DiscoverRoute
            DearbyTab.Cards -> CardsRoute
            DearbyTab.Profile -> ProfileRoute
        }
