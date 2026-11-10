package io.wid.dearby.app

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.wid.dearby.app.navigation.CardsRoute
import io.wid.dearby.app.navigation.DeepLink
import io.wid.dearby.app.navigation.DiscoverRoute
import io.wid.dearby.app.navigation.HomeRoute
import io.wid.dearby.app.navigation.ProfileRoute
import io.wid.dearby.app.navigation.UserProfileRoute
import io.wid.dearby.app.navigation.route
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.entities.session.SessionState
import io.wid.dearby.features.auth.LoginSheet
import io.wid.dearby.features.createprofile.CreateProfileSheet
import io.wid.dearby.shared.ui.DearbyMotion
import io.wid.dearby.shared.ui.DearbyTheme
import io.wid.dearby.views.cards.CardsScreen
import io.wid.dearby.views.discover.DiscoverScreen
import io.wid.dearby.views.home.HomeScreen
import io.wid.dearby.views.profile.ProfileScreen
import io.wid.dearby.views.userprofile.UserProfileScreen
import io.wid.dearby.widgets.tabbar.DearbyTab
import io.wid.dearby.widgets.tabbar.DearbyTabBar
import kotlinx.coroutines.launch

// 앱의 루트. 테마, 탭 막대, 탭 루트 네 화면의 이동, 로그인 시트와 프로필 만들기 시트를 조립한다
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DearbyApp(graph: AppGraph, link: DeepLink?, onLinkHandled: () -> Unit) {
    DearbyTheme {
        val session by graph.session.state.collectAsState()
        val signedIn = session is SessionState.SignedIn
        val signInState by graph.signIn.state.collectAsState()
        val myProfile by graph.myProfile.state.collectAsState()
        val myProjects by graph.myProjects.state.collectAsState()
        val createProfileOpen by graph.onboarding.sheetOpen.collectAsState()
        val scope = rememberCoroutineScope()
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
                // 안쪽 화면이 같은 안전 영역을 다시 더하지 않게 쓴 만큼 비운다(안쪽 Scaffold · 앱 막대 · 목록 아래 여백)
                modifier = Modifier.padding(contentPadding).consumeWindowInsets(contentPadding),
                enterTransition = { DearbyMotion.fadeThroughIn() },
                exitTransition = { DearbyMotion.fadeThroughOut() },
                popEnterTransition = { DearbyMotion.fadeThroughIn() },
                popExitTransition = { DearbyMotion.fadeThroughOut() },
            ) {
                composable<HomeRoute> { HomeScreen() }
                composable<DiscoverRoute> { DiscoverScreen() }
                composable<CardsRoute> { CardsScreen() }
                composable<ProfileRoute> {
                    // 내 프로필 탭에 올 때마다 프로필이 있는지 묻는다(새로 시작해 로그인 상태를 되찾은 경우 포함)
                    LaunchedEffect(signedIn) {
                        if (signedIn) graph.onboarding.refresh()
                    }
                    // 프로젝트는 프로필이 있을 때만 묻는다(프로필이 없으면 보이지도 않는다)
                    LaunchedEffect(signedIn, myProfile is MyProfileState.Loaded) {
                        if (signedIn && myProfile is MyProfileState.Loaded) graph.myProjects.load()
                    }
                    ProfileScreen(
                        signedIn = signedIn,
                        canSignIn = signInState.providers.isNotEmpty(),
                        profile = myProfile,
                        projects = myProjects,
                        onSignIn = graph.signIn::open,
                        onCreateProfile = graph.onboarding::open,
                        onRetry = graph.onboarding::refresh,
                        onRetryProjects = { scope.launch { graph.myProjects.load() } },
                        onSignOut = graph.session::signOut,
                    )
                }
                composable<UserProfileRoute> { entry ->
                    UserProfileScreen(
                        handle = entry.toRoute<UserProfileRoute>().handle,
                        profiles = graph.profiles,
                        // 전환 중 두 번 눌러도 한 단계만 돌아간다
                        onBack = {
                            if (entry.lifecycle.currentState ==
                                Lifecycle.State.RESUMED
                            ) {
                                navController.popBackStack()
                            }
                        },
                    )
                }
            }
        }

        LoginSheet(graph.signIn)
        // 로그인 시트가 다 내려간 뒤에 연다(두 시트가 겹치지 않게)
        if (createProfileOpen &&
            !signInState.open
        ) {
            CreateProfileSheet(graph.onboarding, graph.profiles)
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
