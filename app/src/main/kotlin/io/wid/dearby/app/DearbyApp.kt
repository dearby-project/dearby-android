package io.wid.dearby.app

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.wid.dearby.app.navigation.CardsRoute
import io.wid.dearby.app.navigation.DeepLink
import io.wid.dearby.app.navigation.DiscoverRoute
import io.wid.dearby.app.navigation.HomeRoute
import io.wid.dearby.app.navigation.ProfileRoute
import io.wid.dearby.app.navigation.route
import io.wid.dearby.shared.ui.DearbyMotion
import io.wid.dearby.shared.ui.DearbyTheme
import io.wid.dearby.views.cards.CardsScreen
import io.wid.dearby.views.discover.DiscoverScreen
import io.wid.dearby.views.home.HomeScreen
import io.wid.dearby.views.profile.ProfileScreen
import io.wid.dearby.widgets.tabbar.DearbyTab
import io.wid.dearby.widgets.tabbar.DearbyTabBar

// 앱의 루트. 테마, 탭 막대, 탭 루트 네 화면의 이동을 조립한다
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DearbyApp(link: DeepLink?, onLinkHandled: () -> Unit) {
    DearbyTheme {
        val navController = rememberNavController()
        // 지금 탭 루트에 있으면 그 탭, 안쪽 화면이면 null(안쪽 화면에서는 탭 막대를 숨긴다)
        val currentTab = navController.currentBackStackEntryAsState().value?.destination?.tab()

        // 받은 dearby:// 링크를 처리한다. 받는 화면이 없는 링크(Unrecognized)는 이동 없이 비운다
        LaunchedEffect(link) {
            if (link is DeepLink.Tab) navController.openTab(link.tab)
            if (link != null) onLinkHandled()
        }

        val scrollBehavior =
            BottomAppBarDefaults.exitAlwaysScrollBehavior(snapAnimationSpec = tween(250))
        // 탭을 바꾸면 숨었던 막대를 다시 낸다(내용이 짧아 스크롤이 없는 탭에서 막대가 숨은 채 남지 않게)
        LaunchedEffect(currentTab) {
            val state = scrollBehavior.state
            animate(state.heightOffset, 0f, animationSpec = tween(200)) { offset, _ ->
                state.heightOffset = offset
            }
        }

        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            bottomBar = {
                if (currentTab != null) {
                    DearbyTabBar(
                        selected = currentTab,
                        onSelect = navController::openTab,
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
        ) { contentPadding ->
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
                modifier = Modifier.padding(contentPadding),
                enterTransition = { DearbyMotion.fadeThroughIn() },
                exitTransition = { DearbyMotion.fadeThroughOut() },
                popEnterTransition = { DearbyMotion.fadeThroughIn() },
                popExitTransition = { DearbyMotion.fadeThroughOut() },
            ) {
                composable<HomeRoute> { HomeScreen() }
                composable<DiscoverRoute> { DiscoverScreen() }
                composable<CardsRoute> { CardsScreen() }
                composable<ProfileRoute> { ProfileScreen() }
            }
        }
    }
}

private fun NavDestination.tab(): DearbyTab? =
    DearbyTab.entries.firstOrNull { hasRoute(it.route::class) }

// 탭마다 상태를 저장하고 복원한다
private fun NavController.openTab(tab: DearbyTab) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
