package io.wid.dearby.app

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.wid.dearby.app.navigation.AccountSettingsRoute
import io.wid.dearby.app.navigation.ActivityDetailRoute
import io.wid.dearby.app.navigation.AffiliationsRoute
import io.wid.dearby.app.navigation.BlockedUsersRoute
import io.wid.dearby.app.navigation.BookmarkedActivitiesRoute
import io.wid.dearby.app.navigation.CalendarSubscriptionRoute
import io.wid.dearby.app.navigation.CardEditRoute
import io.wid.dearby.app.navigation.ContactsRoute
import io.wid.dearby.app.navigation.DeepLink
import io.wid.dearby.app.navigation.DiscoverRoute
import io.wid.dearby.app.navigation.FollowsRoute
import io.wid.dearby.app.navigation.HomeRoute
import io.wid.dearby.app.navigation.JobRoute
import io.wid.dearby.app.navigation.MatchQueueRoute
import io.wid.dearby.app.navigation.MyActivityHistoryRoute
import io.wid.dearby.app.navigation.MyCardsRoute
import io.wid.dearby.app.navigation.MyTimetableRoute
import io.wid.dearby.app.navigation.NotificationSettingsRoute
import io.wid.dearby.app.navigation.NotificationsRoute
import io.wid.dearby.app.navigation.OpenActivitiesRoute
import io.wid.dearby.app.navigation.OrganizationRoute
import io.wid.dearby.app.navigation.ParticipantsRoute
import io.wid.dearby.app.navigation.PastActivityAddRoute
import io.wid.dearby.app.navigation.PermissionsRoute
import io.wid.dearby.app.navigation.ProfileEditRoute
import io.wid.dearby.app.navigation.ProfileRoute
import io.wid.dearby.app.navigation.ProgramRoute
import io.wid.dearby.app.navigation.ProjectDetailRoute
import io.wid.dearby.app.navigation.QrRoute
import io.wid.dearby.app.navigation.ReceivedCardRoute
import io.wid.dearby.app.navigation.RegionActivitiesRoute
import io.wid.dearby.app.navigation.SettingsRoute
import io.wid.dearby.app.navigation.TeamFindRoute
import io.wid.dearby.app.navigation.TeamRoute
import io.wid.dearby.app.navigation.ThemeModeRoute
import io.wid.dearby.app.navigation.TimetableRoute
import io.wid.dearby.app.navigation.UserProfileRoute
import io.wid.dearby.app.navigation.isSignedInOnly
import io.wid.dearby.app.navigation.route
import io.wid.dearby.entities.activity.ActivityDetailState
import io.wid.dearby.entities.activity.ActivityHoliday
import io.wid.dearby.entities.card.ClaimNotice
import io.wid.dearby.entities.notification.NotificationTarget
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.entities.project.MyProjectsState
import io.wid.dearby.entities.region.RegionFilter
import io.wid.dearby.entities.session.SessionState
import io.wid.dearby.features.auth.LoginSheet
import io.wid.dearby.features.createprofile.CreateProfileSheet
import io.wid.dearby.features.recruitmentalert.RecruitmentAlertTile
import io.wid.dearby.shared.lib.isUuid
import io.wid.dearby.shared.ui.DearbyMotion
import io.wid.dearby.shared.ui.DearbySharedTransitions
import io.wid.dearby.shared.ui.DearbyTheme
import io.wid.dearby.shared.ui.LocalSharedVisibilityScope
import io.wid.dearby.shared.ui.rememberReduceMotion
import io.wid.dearby.views.activity.ActivityDetailScreen
import io.wid.dearby.views.activity.ActivityTimelineViewModel
import io.wid.dearby.views.activity.TimelineState
import io.wid.dearby.views.bookmarkedactivities.BookmarkedActivitiesScreen
import io.wid.dearby.views.bookmarkedactivities.BookmarkedActivitiesViewModel
import io.wid.dearby.views.cards.CardsScreen
import io.wid.dearby.views.contacts.ContactsScreen
import io.wid.dearby.views.discover.DiscoverScreen
import io.wid.dearby.views.discover.DiscoverViewModel
import io.wid.dearby.views.home.HomeScreen
import io.wid.dearby.views.jobedit.JobScreen
import io.wid.dearby.views.matchqueue.MatchQueueScreen
import io.wid.dearby.views.myactivity.MyActivityHistoryScreen
import io.wid.dearby.views.mycards.CardEditScreen
import io.wid.dearby.views.mycards.MyCardsScreen
import io.wid.dearby.views.notifications.NotificationsScreen
import io.wid.dearby.views.notifications.NotificationsViewModel
import io.wid.dearby.views.openactivities.OpenActivitiesScreen
import io.wid.dearby.views.organization.OrganizationScreen
import io.wid.dearby.views.participants.ParticipantsScreen
import io.wid.dearby.views.participants.ParticipantsViewModel
import io.wid.dearby.views.pastrecord.PastActivityAddScreen
import io.wid.dearby.views.profile.ProfileScreen
import io.wid.dearby.views.profileedit.ProfileEditScreen
import io.wid.dearby.views.program.ProgramScreen
import io.wid.dearby.views.projectdetail.ProjectDetailScreen
import io.wid.dearby.views.receivedcard.ReceivedCardScreen
import io.wid.dearby.views.regionactivities.RegionActivitiesScreen
import io.wid.dearby.views.regionactivities.RegionActivitiesViewModel
import io.wid.dearby.views.settings.AccountSettingsScreen
import io.wid.dearby.views.settings.AffiliationsScreen
import io.wid.dearby.views.settings.AffiliationsViewModel
import io.wid.dearby.views.settings.BlockedUsersScreen
import io.wid.dearby.views.settings.CalendarSubscriptionScreen
import io.wid.dearby.views.settings.FollowsScreen
import io.wid.dearby.views.settings.NotificationSettingsScreen
import io.wid.dearby.views.settings.PermissionsScreen
import io.wid.dearby.views.settings.SettingsScreen
import io.wid.dearby.views.settings.ThemeModeScreen
import io.wid.dearby.views.team.TeamFindScreen
import io.wid.dearby.views.team.TeamScreen
import io.wid.dearby.views.timetable.MyTimetableScreen
import io.wid.dearby.views.timetable.TimetableMode
import io.wid.dearby.views.timetable.TimetableScreen
import io.wid.dearby.views.timetable.TimetableViewModel
import io.wid.dearby.views.userprofile.UserProfileScreen
import io.wid.dearby.widgets.tabbar.DearbyTab
import io.wid.dearby.widgets.tabbar.DearbyTabBar
import io.wid.dearby.widgets.tabbar.DearbyTabScaffold
import kotlinx.coroutines.launch

// 앱의 루트. 테마, 탭 막대, 탭 루트 네 화면의 이동, 로그인 시트와 프로필 만들기 시트를 조립한다
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DearbyApp(graph: AppGraph, link: DeepLink?, onLinkHandled: () -> Unit) {
    val themeMode by graph.themeMode.mode.collectAsState()
    DearbyTheme(themeMode) {
        SystemBarsEffect()
        val session by graph.session.state.collectAsState()
        val signedIn = session is SessionState.SignedIn
        val signInState by graph.signIn.state.collectAsState()
        val myProfile by graph.myProfile.state.collectAsState()
        val myProjects by graph.myProjects.state.collectAsState()
        val profileActivities by graph.profileActivities.state.collectAsState()
        val identities by graph.identities.state.collectAsState()
        val linkState by graph.signIn.link.collectAsState()
        val createProfileOpen by graph.onboarding.sheetOpen.collectAsState()
        val unreadNotifications by graph.notifications.unread.collectAsState()
        val todayCards by graph.today.cards.collectAsState()
        val todayChanges by graph.todayChanges.changes.collectAsState()
        // "열리면 알림"을 걸면 처음 한 번 시스템 알림 권한을 묻는다(알림이 필요한 동작 바로 뒤, README "푸시")
        NotificationPermissionOnAlert(graph)
        val scope = rememberCoroutineScope()
        val navController = rememberNavController()
        // 지금 탭 루트에 있으면 그 탭, 안쪽 화면이면 null(안쪽 화면에서는 탭 막대를 숨긴다)
        val currentTab = navController.currentBackStackEntryAsState().value?.destination?.tab()
        // 로그인이 필요한 탭(내 프로필 · 명함)을 로그아웃 상태에서 누르면 그 자리에서 로그인 시트를 올리고, 성공하면 이 탭으로 간다
        var tabAfterSignIn by remember { mutableStateOf<DearbyTab?>(null) }
        val canSignIn = signInState.providers.isNotEmpty()
        // 시트를 닫으면(로그인 없이) 원래 탭에 머문다
        LaunchedEffect(signInState.open) {
            if (!signInState.open && !signedIn) tabAfterSignIn = null
        }
        LaunchedEffect(signedIn) {
            val tab = tabAfterSignIn
            if (signedIn && tab != null) {
                tabAfterSignIn = null
                navController.openTab(tab)
            }
        }

        // 명함 QR 링크로 받은 1회용 코드. 명함 탭이 받기 흐름(교환 시트)을 띄우면 비운다(로그인 · 프로필 만들기를 거쳐도 남는다)
        var incomingExchange by remember { mutableStateOf<String?>(null) }

        // 받은 링크(dearby:// · 앱 링크 https)를 처리한다. 받는 화면이 없는 링크(Unrecognized)는 이동 없이 비운다
        LaunchedEffect(link) {
            // 로그인이 필요한 탭은 탭 막대와 같은 규칙: 로그아웃이면 시트부터 올리고 성공하면 그 탭으로.
            // 링크는 그 탭의 첫 화면을 연다: 안쪽 화면에서 탭으로 옮기면 저장해 둔 안쪽 화면이 되살아나고, 홈(시작 화면)으로 갈 때는
            // 방금 떠난 탭의 화면이 홈 자리에 되살아나므로 탭 루트까지 걷어 낸다
            fun openTab(tab: DearbyTab) {
                if (tab.needsSignIn && !signedIn && canSignIn) {
                    tabAfterSignIn = tab
                    graph.signIn.open()
                } else {
                    navController.openTab(tab)
                    navController.popBackStack(tab.route, inclusive = false)
                }
            }
            when (link) {
                is DeepLink.Tab -> openTab(link.tab)

                // 안쪽 화면은 홈 위에 쌓아 뒤로 가면 홈이 나온다(이미 그 화면이면 다시 쌓지 않는다)
                is DeepLink.Activity -> navController.navigate(ActivityDetailRoute(link.id)) {
                    launchSingleTop = true
                }

                is DeepLink.Program -> navController.navigate(ProgramRoute(link.id)) {
                    launchSingleTop = true
                }

                is DeepLink.Organization -> navController.navigate(OrganizationRoute(link.id)) {
                    launchSingleTop = true
                }

                is DeepLink.User -> navController.navigate(UserProfileRoute(link.handle)) {
                    launchSingleTop = true
                }

                // QR 탭이 받고, 받으면 연락처 탭 위에 받은 명함 상세를 연다
                is DeepLink.Exchange -> {
                    incomingExchange = link.code
                    openTab(DearbyTab.Qr)
                }

                // 시스템 알림을 눌렀다: 읽음으로 하고 열 곳으로 간다
                is DeepLink.Notification -> {
                    if (signedIn) link.notificationId?.let { graph.notifications.markRead(it) }
                    when (val target = link.target) {
                        // 로그아웃 상태면 탭 규칙대로 로그인부터
                        is NotificationTarget.ReceivedCard -> if (signedIn) {
                            openNotificationTarget(navController, target)
                        } else {
                            openTab(DearbyTab.Contacts)
                        }

                        NotificationTarget.Qr -> openTab(DearbyTab.Qr)

                        else -> openNotificationTarget(navController, target)
                    }
                }

                // 행사 진행 중 알림: 그 활동의 시간표 "내 일정"(홈의 오늘 카드를 누른 것과 같다)
                is DeepLink.MySchedule -> navController.navigate(
                    TimetableRoute(link.activityId, "MINE"),
                ) { launchSingleTop = true }

                // 소속 인증 메일의 링크: 설정 › 소속을 열고(로그아웃이면 로그인부터) 이어 간다
                is DeepLink.AffiliationLink -> scope.launch {
                    if (graph.signIn.requireSignIn()) {
                        navController.navigate(AffiliationsRoute) { launchSingleTop = true }
                        graph.affiliationVerifier.complete(link.link)
                    }
                }

                // 로그인 · 프로필 만들기를 거쳐 옮긴다. 옮기기 시작하면(Moving) 아래에서 연락처 탭으로 간다
                is DeepLink.Claim -> graph.guestClaim.start(link.code)

                else -> Unit
            }
            if (link != null) onLinkHandled()
        }

        // 받아 둔 명함을 옮기기 시작했다: 연락처 탭의 첫 화면으로 가서 알린다(안쪽 화면에 있었으면 닫는다)
        val claimNotice by graph.guestClaim.notice.collectAsState()
        LaunchedEffect(claimNotice == ClaimNotice.Moving) {
            if (claimNotice == ClaimNotice.Moving) {
                navController.openTab(DearbyTab.Contacts)
                navController.popBackStack<ContactsRoute>(inclusive = false)
            }
        }

        // 받은 명함 상세는 연락처 탭 위에 연다(QR로 받은 직후 · 내 QR이 찍힌 알림에서도)
        fun openReceived(id: String, justReceived: Boolean, from: NavBackStackEntry) {
            if (from.lifecycle.currentState != Lifecycle.State.RESUMED) return
            navController.openTab(DearbyTab.Contacts)
            navController.popBackStack<ContactsRoute>(inclusive = false)
            navController.navigate(ReceivedCardRoute(id, justReceived))
        }

        // 로그아웃 · 탈퇴로 세션이 끝나면 내 프로필 탭(설정 · 프로필 수정 화면 포함)에 있던 사용자를 홈으로 돌려보낸다.
        // 그 밖의 화면(다른 사람 프로필 등)에서 세션이 끝난 경우는 건드리지 않는다
        LaunchedEffect(signedIn) {
            val destination = navController.currentDestination
            val inProfileTab = destination.isSignedInOnly() ||
                destination?.tab()?.needsSignIn == true
            if (!signedIn && inProfileTab) {
                navController.popBackStack<HomeRoute>(inclusive = false)
            }
        }

        val reduceMotion = rememberReduceMotion()
        val scrollBehavior = BottomAppBarDefaults.exitAlwaysScrollBehavior()
        // 탭을 바꾸면 숨었던 막대를 다시 낸다(내용이 짧아 스크롤이 없는 탭에서 막대가 숨은 채 남지 않게)
        LaunchedEffect(currentTab) { scrollBehavior.state.heightOffset = 0f }

        // 탭 막대는 화면 위에 떠 있는 유리 알약이다(시안 `.tabs`). 화면 내용을 녹화해 막대 뒤에 흐려 비춘다
        DearbyTabScaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            tabBarVisible = currentTab != null,
            tabBar = {
                if (currentTab != null) {
                    DearbyTabBar(
                        selected = currentTab,
                        onSelect = { tab ->
                            // 쓸 수 있는 제공자가 없으면 빈 시트를 올리지 않고 안내가 있는 탭으로 보낸다
                            if (tab.needsSignIn && !signedIn && canSignIn) {
                                tabAfterSignIn = tab
                                graph.signIn.open()
                            } else {
                                navController.openTab(tab)
                            }
                        },
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
        ) { contentPadding ->
            DearbySharedTransitions {
                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    // 안쪽 화면이 같은 안전 영역을 다시 더하지 않게 쓴 만큼 비운다(안쪽 Scaffold · 앱 막대 · 목록 아래 여백)
                    modifier = Modifier.padding(
                        contentPadding,
                    ).consumeWindowInsets(contentPadding),
                    // 화면 전환은 Navigation Compose 기본 enter/exit(기본 페이드)이다. 직접 만든 긴 전환은 두지 않고,
                    // 기기의 "동작 줄이기"면 전환 없이 바로 바꾼다(2026-11-17 결정)
                    enterTransition = DearbyMotion.enter(reduceMotion),
                    exitTransition = DearbyMotion.exit(reduceMotion),
                    popEnterTransition = DearbyMotion.enter(reduceMotion),
                    popExitTransition = DearbyMotion.exit(reduceMotion),
                ) {
                    composable<HomeRoute> { entry ->
                        // 빠른 단추 `QR 교환`은 프로필이 있을 때만 보인다. 아직 묻지 않았으면 조용히 받아 둔다(시트는 열지 않는다)
                        LaunchedEffect(signedIn) {
                            if (signedIn && myProfile !is MyProfileState.Loaded) {
                                graph.myProfile.load()
                            }
                        }
                        // 이 화면의 전환 범위를 공유 요소(행의 썸네일 · 제목)에 알린다
                        CompositionLocalProvider(LocalSharedVisibilityScope provides this) {
                            HomeScreen(
                                open = graph.openActivities,
                                mine = graph.myActivities,
                                queue = graph.matchQueue,
                                signedIn = signedIn,
                                onSignIn = graph.signIn::open,
                                onOpenQueue = { navController.open(MatchQueueRoute, entry) },
                                onOpenMyActivities = {
                                    navController.open(MyActivityHistoryRoute, entry)
                                },
                                onOpenAllActivities = {
                                    navController.open(OpenActivitiesRoute, entry)
                                },
                                onOpenActivity = { id ->
                                    navController.open(ActivityDetailRoute(id), entry)
                                },
                                unreadCount = unreadNotifications,
                                todayCards = todayCards,
                                todayChanges = todayChanges,
                                onOpenMyTimetable = { navController.open(MyTimetableRoute, entry) },
                                liveEvent = graph.liveEvent,
                                onOpenSettings = { navController.open(SettingsRoute, entry) },
                                onOpenNotificationSettings = {
                                    navController.open(NotificationSettingsRoute, entry)
                                },
                                onOpenTimetable = { id, choose ->
                                    navController.open(
                                        TimetableRoute(id, if (choose) "ALL" else "MINE"),
                                        entry,
                                    )
                                },
                                onOpenNotifications = {
                                    navController.open(NotificationsRoute, entry)
                                }.takeIf { signedIn },
                            )
                        }
                        // 홈에 올 때마다(알림 목록에서 돌아올 때 포함) 안 읽은 수와 오늘 카드를 새로 받는다
                        LaunchedEffect(signedIn) {
                            if (signedIn) {
                                graph.notifications.refreshUnread()
                                graph.today.refresh()
                                graph.todayChanges.refresh()
                            }
                        }
                    }
                    composable<NotificationsRoute> { entry ->
                        val model = viewModel {
                            NotificationsViewModel(graph.notificationApi, graph.notifications)
                        }
                        NotificationsScreen(
                            model = model,
                            unreadCount = unreadNotifications,
                            onOpen = { item ->
                                if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) {
                                    openNotificationTarget(navController, item.target)
                                }
                            },
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<TimetableRoute> { entry ->
                        val route = entry.toRoute<TimetableRoute>()
                        val model = viewModel {
                            TimetableViewModel(
                                route.activityId,
                                graph.timetableApi,
                                graph.activityDetails,
                                when (route.mode) {
                                    "ALL" -> TimetableMode.All
                                    "MINE" -> TimetableMode.Mine
                                    else -> null
                                },
                            )
                        }
                        // 겹침 확인의 재료(일정 카드와 같은 타임라인 · 쉬는 날). 못 받으면 단추가 없다
                        val timelineModel = viewModel {
                            ActivityTimelineViewModel(
                                route.activityId,
                                graph.activityApi,
                                graph.session.state,
                                graph.rememberedTracks,
                            )
                        }
                        val timeline by timelineModel.state.collectAsState()
                        val holidays by produceState(
                            emptyList<ActivityHoliday>(),
                            route.activityId,
                        ) {
                            value = runCatching { graph.activityApi.holidays(route.activityId) }
                                .getOrDefault(emptyList())
                        }
                        TimetableScreen(
                            model = model,
                            onBack = { navController.back(entry) },
                            timeline = (timeline as? TimelineState.Loaded)?.timeline,
                            holidays = holidays,
                        )
                    }
                    composable<MyTimetableRoute> { entry ->
                        MyTimetableScreen(
                            api = graph.timetableApi,
                            onOpenTimetable = { id, choose ->
                                navController.open(
                                    TimetableRoute(id, if (choose) "ALL" else "MINE"),
                                    entry,
                                )
                            },
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<ParticipantsRoute> { entry ->
                        val activityId = entry.toRoute<ParticipantsRoute>().activityId
                        val model = viewModel {
                            ParticipantsViewModel(activityId, graph.contactShare, graph.cardApi)
                        }
                        // 명함을 만들고 돌아오면 다시 받는다
                        LifecycleResumeEffect(Unit) {
                            model.refresh()
                            onPauseOrDispose {}
                        }
                        ParticipantsScreen(
                            model = model,
                            blocks = graph.blocks,
                            onBack = { navController.back(entry) },
                            onOpenReceived = { received -> openReceived(received, false, entry) },
                            onOpenProfile = { handle ->
                                navController.open(UserProfileRoute(handle), entry)
                            },
                            onOpenMyCards = { navController.open(MyCardsRoute, entry) },
                            onCreateCard = { navController.open(CardEditRoute(), entry) },
                        )
                    }
                    composable<AffiliationsRoute> { entry ->
                        val model = viewModel {
                            AffiliationsViewModel(graph.affiliationApi, graph.affiliationVerifier)
                        }
                        AffiliationsScreen(
                            model = model,
                            organizations = graph.organizationApi,
                            onOpenOrganization = { id ->
                                navController.open(OrganizationRoute(id), entry)
                            },
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<CalendarSubscriptionRoute> { entry ->
                        CalendarSubscriptionScreen(
                            api = graph.calendarFeeds,
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<NotificationSettingsRoute> { entry ->
                        NotificationSettingsScreen(
                            api = graph.notificationApi,
                            push = graph.push,
                            onPermissionChanged = graph::syncPush,
                            onEventInProgress = graph.liveEvent::setEnabled,
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<MyActivityHistoryRoute> { entry ->
                        MyActivityHistoryScreen(
                            api = graph.myActivityApi,
                            assignments = graph.assignmentApi,
                            pastRecords = graph.pastRecordApi,
                            organizations = graph.organizationApi,
                            onAddPast = { navController.open(PastActivityAddRoute, entry) },
                            onOpenActivity = { id ->
                                navController.open(ActivityDetailRoute(id), entry)
                            },
                            onOpenCalendar = {
                                navController.open(CalendarSubscriptionRoute, entry)
                            },
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<PastActivityAddRoute> { entry ->
                        PastActivityAddScreen(
                            activities = graph.activityApi,
                            myActivities = graph.myActivityApi,
                            past = graph.pastRecordApi,
                            organizations = graph.organizationApi,
                            onOpenActivity = { id ->
                                navController.open(ActivityDetailRoute(id), entry)
                            },
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<MatchQueueRoute> { entry ->
                        MatchQueueScreen(
                            store = graph.matchQueue,
                            onOpenActivity = { id ->
                                navController.open(ActivityDetailRoute(id), entry)
                            },
                            onOpenProgram = { id -> navController.open(ProgramRoute(id), entry) },
                            onClose = { navController.back(entry) },
                        )
                    }
                    composable<ActivityDetailRoute> { entry ->
                        val detailRoute = entry.toRoute<ActivityDetailRoute>()
                        val id = detailRoute.activityId
                        // 목록에서 열었으면 가진 요약으로 머리를 먼저 그린다
                        val summary =
                            graph.openActivities.find(id) ?: graph.upcomingActivities.find(id)
                        CompositionLocalProvider(LocalSharedVisibilityScope provides this) {
                            ActivityDetailScreen(
                                activityId = id,
                                details = graph.activityDetails,
                                summary = summary,
                                myActivities = graph.myActivityApi,
                                session = graph.session.state,
                                requireSignIn = graph.signIn::requireSignIn,
                                activityApi = graph.activityApi,
                                rememberedTracks = graph.rememberedTracks,
                                timetableApi = graph.timetableApi,
                                assignmentApi = graph.assignmentApi,
                                contactShareApi = graph.contactShare,
                                onOpenParticipants = {
                                    navController.open(ParticipantsRoute(id), entry)
                                },
                                initialAssignmentId = detailRoute.assignmentId,
                                onOpenTimetable = { choose ->
                                    navController.open(
                                        TimetableRoute(id, if (choose) "ALL" else null),
                                        entry,
                                    )
                                },
                                onOpenProgram = { programId ->
                                    navController.open(ProgramRoute(programId), entry)
                                },
                                onOpenActivity = { activityId ->
                                    navController.open(ActivityDetailRoute(activityId), entry)
                                },
                                onBack = { navController.back(entry) },
                                calendarFiles = graph.calendarFiles,
                                applications = graph.applications,
                                teams = graph.teams,
                                blocks = graph.blocks,
                                onOpenTeam = { navController.open(TeamRoute(id), entry) },
                                onOpenTeamFind = { navController.open(TeamFindRoute(id), entry) },
                                // 로그인하지 않았으면 로그인 뒤 캘린더 구독으로(웹과 같다)
                                onOpenCalendar = {
                                    scope.launch {
                                        if (graph.signIn.requireSignIn()) {
                                            navController.open(CalendarSubscriptionRoute, entry)
                                        }
                                    }
                                },
                                upcomingExtra = { id, showMessage, tile ->
                                    RecruitmentAlertTile(
                                        activityId = id,
                                        signedIn = signedIn,
                                        controller = graph.recruitmentAlerts,
                                        // 발견 목록의 같은 줄도 맞춘다
                                        onChanged = { graph.upcomingActivities.setAlert(id, it) },
                                        showMessage = showMessage,
                                        modifier = tile,
                                    )
                                },
                            )
                        }
                    }
                    composable<ProgramRoute> { entry ->
                        // 활동 행에서 상세로 이어지는 공유 요소 전환의 범위를 알린다
                        CompositionLocalProvider(LocalSharedVisibilityScope provides this) {
                            ProgramScreen(
                                programId = entry.toRoute<ProgramRoute>().programId,
                                programs = graph.programApi,
                                activities = graph.activityApi,
                                follows = graph.followApi,
                                signedIn = signedIn,
                                requireSignIn = graph.signIn::requireSignIn,
                                onBack = { navController.back(entry) },
                                onOpenOrganization = { id ->
                                    navController.open(OrganizationRoute(id), entry)
                                },
                                onOpenActivity = { id ->
                                    navController.open(ActivityDetailRoute(id), entry)
                                },
                            )
                        }
                    }
                    composable<OrganizationRoute> { entry ->
                        OrganizationScreen(
                            organizationId = entry.toRoute<OrganizationRoute>().organizationId,
                            organizations = graph.organizationApi,
                            discover = graph.discoverApi,
                            programs = graph.programApi,
                            follows = graph.followApi,
                            signedIn = signedIn,
                            requireSignIn = graph.signIn::requireSignIn,
                            onBack = { navController.back(entry) },
                            onOpenOrganization = { id ->
                                navController.open(OrganizationRoute(id), entry)
                            },
                            onOpenProgram = { id -> navController.open(ProgramRoute(id), entry) },
                            onOpenActivity = { id ->
                                navController.open(ActivityDetailRoute(id), entry)
                            },
                            onOpenNearby = {
                                val id = entry.toRoute<OrganizationRoute>().organizationId
                                navController.open(
                                    RegionActivitiesRoute("organization", organizationId = id),
                                    entry,
                                )
                            },
                        )
                    }
                    composable<DiscoverRoute> { entry ->
                        val discover = viewModel {
                            DiscoverViewModel(
                                graph.discoverApi,
                                graph.activityApi,
                                graph.programApi,
                                graph.organizationApi,
                                graph.upcomingActivities,
                                graph.recruitmentAlerts,
                                graph.regionApi,
                                graph.seriesFollows,
                            )
                        }
                        CompositionLocalProvider(LocalSharedVisibilityScope provides this) {
                            DiscoverScreen(
                                model = discover,
                                queue = graph.matchQueue,
                                signedIn = signedIn,
                                onSignIn = graph.signIn::open,
                                onOpenQueue = { navController.open(MatchQueueRoute, entry) },
                                onOpenActivity = { id ->
                                    navController.open(ActivityDetailRoute(id), entry)
                                },
                                onOpenProgram = { id ->
                                    navController.open(ProgramRoute(id), entry)
                                },
                                onOpenOrganization = { id ->
                                    navController.open(OrganizationRoute(id), entry)
                                },
                                onOpenRegion = { route -> navController.open(route, entry) },
                                unreadCount = unreadNotifications,
                                onOpenSettings = { navController.open(SettingsRoute, entry) },
                                onOpenNotifications = {
                                    navController.open(NotificationsRoute, entry)
                                }.takeIf { signedIn },
                            )
                        }
                    }
                    composable<BookmarkedActivitiesRoute> { entry ->
                        val model = viewModel { BookmarkedActivitiesViewModel(graph.matchQueueApi) }
                        CompositionLocalProvider(LocalSharedVisibilityScope provides this) {
                            BookmarkedActivitiesScreen(
                                model = model,
                                onBack = { navController.back(entry) },
                                onOpenActivity = { id ->
                                    navController.open(ActivityDetailRoute(id), entry)
                                },
                            )
                        }
                    }
                    composable<RegionActivitiesRoute> { entry ->
                        val route = entry.toRoute<RegionActivitiesRoute>()
                        val initial = when (route.kind) {
                            "online" -> RegionFilter.Online

                            "region" -> route.region?.let { RegionFilter.Province(it) }
                                ?: RegionFilter.Nearby

                            "organization" ->
                                route.organizationId
                                    ?.takeIf { isUuid(it) }?.let { RegionFilter.Organization(it) }
                                    ?: RegionFilter.Nearby

                            else -> RegionFilter.Nearby
                        }
                        val model = viewModel {
                            RegionActivitiesViewModel(
                                initial,
                                graph.discoverApi,
                                graph.regionApi,
                                graph.seriesFollows,
                            )
                        }
                        CompositionLocalProvider(LocalSharedVisibilityScope provides this) {
                            RegionActivitiesScreen(
                                model = model,
                                onBack = { navController.back(entry) },
                                onOpenActivity = { id ->
                                    navController.open(ActivityDetailRoute(id), entry)
                                },
                            )
                        }
                    }
                    composable<OpenActivitiesRoute> { entry ->
                        CompositionLocalProvider(LocalSharedVisibilityScope provides this) {
                            OpenActivitiesScreen(
                                open = graph.openActivities,
                                onBack = { navController.back(entry) },
                                onOpenActivity = { id ->
                                    navController.open(ActivityDetailRoute(id), entry)
                                },
                            )
                        }
                    }
                    composable<QrRoute> { entry ->
                        // 명함은 프로필이 있어야 한다. 탭에 올 때마다 프로필이 있는지 묻는다(내 프로필 탭과 같다)
                        LaunchedEffect(signedIn) {
                            if (signedIn) graph.onboarding.refresh()
                        }
                        CardsScreen(
                            cards = graph.cardApi,
                            myActivities = graph.myActivityApi,
                            signedIn = signedIn,
                            canSignIn = signInState.providers.isNotEmpty(),
                            profile = myProfile,
                            onSignIn = graph.signIn::open,
                            onCreateProfile = graph.onboarding::open,
                            onRetryProfile = graph.onboarding::refresh,
                            onOpenReceived = { id, justReceived ->
                                openReceived(id, justReceived, entry)
                            },
                            onOpenMyCards = { navController.open(MyCardsRoute, entry) },
                            incomingCode = incomingExchange,
                            onIncomingCodeHandled = { incomingExchange = null },
                        )
                    }
                    composable<ContactsRoute> { entry ->
                        LaunchedEffect(signedIn) {
                            if (signedIn) graph.onboarding.refresh()
                        }
                        ContactsScreen(
                            cards = graph.cardApi,
                            signedIn = signedIn,
                            canSignIn = signInState.providers.isNotEmpty(),
                            profile = myProfile,
                            onSignIn = graph.signIn::open,
                            onCreateProfile = graph.onboarding::open,
                            onRetryProfile = graph.onboarding::refresh,
                            onOpenReceived = { id ->
                                navController.open(ReceivedCardRoute(id), entry)
                            },
                            claimNotice = claimNotice,
                            onClaimNoticeShown = graph.guestClaim::noticeShown,
                        )
                    }
                    composable<ReceivedCardRoute> { entry ->
                        val route = entry.toRoute<ReceivedCardRoute>()
                        ReceivedCardScreen(
                            id = route.id,
                            cards = graph.cardApi,
                            myActivities = graph.myActivityApi,
                            blocks = graph.blocks,
                            onBack = { navController.back(entry) },
                            onOpenActivity = { id ->
                                navController.open(ActivityDetailRoute(id), entry)
                            },
                            onOpenMyCards = { navController.open(MyCardsRoute, entry) },
                            onCreateCard = { navController.open(CardEditRoute(), entry) },
                            justReceived = route.justReceived,
                        )
                    }
                    composable<MyCardsRoute> { entry ->
                        MyCardsScreen(
                            cards = graph.cardApi,
                            onBack = { navController.back(entry) },
                            onOpenCard = { id -> navController.open(CardEditRoute(id), entry) },
                        )
                    }
                    composable<CardEditRoute> { entry ->
                        // 담을 항목은 지금 프로필과 프로젝트에서 나온다
                        LaunchedEffect(signedIn) {
                            if (signedIn) {
                                launch { graph.myProfile.load() }
                                graph.myProjects.load()
                            }
                        }
                        CardEditScreen(
                            cardId = entry.toRoute<CardEditRoute>().cardId,
                            cards = graph.cardApi,
                            profile = (myProfile as? MyProfileState.Loaded)?.profile,
                            projects = (myProjects as? MyProjectsState.Loaded)?.projects.orEmpty(),
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<ProfileRoute> { entry ->
                        // 내 프로필 탭에 올 때마다 프로필이 있는지 묻는다(새로 시작해 로그인 상태를 되찾은 경우 포함)
                        LaunchedEffect(signedIn) {
                            if (signedIn) graph.onboarding.refresh()
                        }
                        // 프로젝트와 활동은 프로필이 있을 때만 묻는다(프로필이 없으면 보이지도 않는다).
                        // 탭에 올 때마다 활동을 다시 받아 상세에서 바꾼 참여가 맞는다
                        LaunchedEffect(signedIn, myProfile is MyProfileState.Loaded) {
                            if (signedIn &&
                                myProfile is MyProfileState.Loaded
                            ) {
                                launch { graph.myProjects.load() }
                                graph.profileActivities.refresh()
                            }
                        }
                        ProfileScreen(
                            signedIn = signedIn,
                            unreadCount = unreadNotifications,
                            onOpenNotifications = {
                                navController.open(NotificationsRoute, entry)
                            }.takeIf { signedIn },
                            canSignIn = signInState.providers.isNotEmpty(),
                            profile = myProfile,
                            projects = myProjects,
                            activities = profileActivities,
                            pastRecords = graph.pastRecordApi,
                            organizations = graph.organizationApi,
                            onAddPast = { navController.open(PastActivityAddRoute, entry) },
                            onSignIn = graph.signIn::open,
                            onCreateProfile = graph.onboarding::open,
                            onRetry = graph.onboarding::refresh,
                            onRetryProjects = { scope.launch { graph.myProjects.load() } },
                            onRetryActivities = {
                                scope.launch { graph.profileActivities.refresh() }
                            },
                            onOpenActivity = { id ->
                                navController.open(ActivityDetailRoute(id), entry)
                            },
                            onOpenMyCards = { navController.open(MyCardsRoute, entry) },
                            onOpenBookmarked = {
                                navController.open(BookmarkedActivitiesRoute, entry)
                            },
                            onOpenSettings = {
                                navController.navigate(SettingsRoute) {
                                    launchSingleTop =
                                        true
                                }
                            },
                            onEditProfile = {
                                navController.navigate(ProfileEditRoute) {
                                    launchSingleTop =
                                        true
                                }
                            },
                            onOpenProject = { id ->
                                navController.open(ProjectDetailRoute(id), entry)
                            },
                        )
                    }
                    composable<SettingsRoute> { entry ->
                        SettingsScreen(
                            themeMode = themeMode,
                            profile = (myProfile as? MyProfileState.Loaded)?.profile,
                            inquiryEmail = (myProfile as? MyProfileState.Loaded)?.profile?.contacts
                                ?.firstOrNull { it.type == "email" }?.value.orEmpty(),
                            inquiries = graph.inquiries,
                            onBack = { navController.back(entry) },
                            onOpenProfileEdit = { navController.open(ProfileEditRoute, entry) },
                            onOpenAccount = { navController.open(AccountSettingsRoute, entry) },
                            onOpenPermissions = { navController.open(PermissionsRoute, entry) },
                            onOpenTheme = { navController.open(ThemeModeRoute, entry) },
                            onOpenNotifications = {
                                navController.open(NotificationSettingsRoute, entry)
                            },
                            onOpenCalendar = {
                                navController.open(CalendarSubscriptionRoute, entry)
                            },
                            onOpenAffiliations = {
                                navController.open(AffiliationsRoute, entry)
                            },
                            onOpenFollows = { navController.open(FollowsRoute, entry) },
                            onOpenBlocks = { navController.open(BlockedUsersRoute, entry) },
                            onSignOut = graph::signOut,
                        )
                    }
                    composable<AccountSettingsRoute> { entry ->
                        LaunchedEffect(signedIn) {
                            if (signedIn) graph.identities.load()
                        }
                        AccountSettingsScreen(
                            profile = myProfile,
                            identities = identities,
                            linkable = signInState.providers,
                            link = linkState,
                            profiles = graph.profiles,
                            onBack = { navController.back(entry) },
                            onRetryProfile = graph.onboarding::refresh,
                            onRetryIdentities = { scope.launch { graph.identities.load() } },
                            onProfileChanged = graph.myProfile::replace,
                            onLink = graph.signIn::link,
                            onLinkErrorShown = graph.signIn::linkErrorShown,
                            onUnlink = { provider ->
                                graph.identities.unlink(provider)
                                // 디스코드를 끊으면 프로필 연락처도 달라진다
                                graph.identities.load()
                                graph.myProfile.load()
                            },
                            onRefreshIdentities = { graph.identities.load() },
                            onDelete = graph::deleteAccount,
                        )
                    }
                    composable<ProfileEditRoute> { entry ->
                        ProfileEditScreen(
                            profile = myProfile,
                            store = graph.myProfile,
                            profiles = graph.profiles,
                            uploads = graph.uploads,
                            projects = myProjects,
                            projectsStore = graph.myProjects,
                            projectApi = graph.projectApi,
                            github = graph.github,
                            onBack = { navController.back(entry) },
                            onOpenJob = { navController.open(JobRoute, entry) },
                            onRetry = graph.onboarding::refresh,
                        )
                    }
                    composable<JobRoute> { entry ->
                        JobScreen(
                            profile = myProfile,
                            store = graph.myProfile,
                            organizations = graph.organizationApi,
                            categories = graph.categories,
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<ProjectDetailRoute> { entry ->
                        ProjectDetailScreen(
                            projectId = entry.toRoute<ProjectDetailRoute>().projectId,
                            state = myProjects,
                            onLoad = graph.myProjects::load,
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<PermissionsRoute> { entry ->
                        PermissionsScreen(onBack = { navController.back(entry) })
                    }
                    composable<ThemeModeRoute> { entry ->
                        ThemeModeScreen(
                            selected = themeMode,
                            onSelect = graph.themeMode::set,
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<UserProfileRoute> { entry ->
                        val handle = entry.toRoute<UserProfileRoute>().handle
                        val mine = (myProfile as? MyProfileState.Loaded)?.profile?.handle
                        UserProfileScreen(
                            handle = handle,
                            profiles = graph.profiles,
                            onBack = { navController.back(entry) },
                            // 로그인했고 내 프로필이 아닐 때만 차단 메뉴(내 프로필을 아직 모르면 두지 않는다)
                            blocks = graph.blocks.takeIf {
                                signedIn && mine != null && !mine.equals(handle, true)
                            },
                        )
                    }
                    composable<TeamRoute> { entry ->
                        val activityId = entry.toRoute<TeamRoute>().activityId
                        val details by graph.activityDetails.states.collectAsState()
                        TeamScreen(
                            activityId = activityId,
                            store = graph.teams,
                            userId = (session as? SessionState.SignedIn)?.userId,
                            activity = (details[activityId] as? ActivityDetailState.Loaded)
                                ?.activity,
                            cards = graph.cardApi,
                            applications = graph.applications,
                            myActivities = graph.myActivityApi,
                            onOpenReceived = { id ->
                                navController.open(ReceivedCardRoute(id), entry)
                            },
                            onOpenProfile = { handle ->
                                navController.open(UserProfileRoute(handle), entry)
                            },
                            onOpenQr = { navController.openTab(DearbyTab.Qr) },
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<TeamFindRoute> { entry ->
                        TeamFindScreen(
                            activityId = entry.toRoute<TeamFindRoute>().activityId,
                            store = graph.teams,
                            userId = (session as? SessionState.SignedIn)?.userId,
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<FollowsRoute> { entry ->
                        FollowsScreen(
                            store = graph.follows,
                            onOpenOrganization = { id ->
                                navController.open(OrganizationRoute(id), entry)
                            },
                            onOpenProgram = { id -> navController.open(ProgramRoute(id), entry) },
                            onBack = { navController.back(entry) },
                        )
                    }
                    composable<BlockedUsersRoute> { entry ->
                        BlockedUsersScreen(
                            store = graph.blocks,
                            onOpenProfile = { handle ->
                                navController.open(UserProfileRoute(handle), entry)
                            },
                            onBack = { navController.back(entry) },
                        )
                    }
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

// 알림 목록의 줄을 눌렀다: 활동 상세 · 조직 · 소속은 목록 위에 쌓고(뒤로 가면 목록), 받은 명함은 연락처 탭 위에, QR은 QR 탭 첫 화면으로
private fun openNotificationTarget(navController: NavController, target: NotificationTarget) {
    when (target) {
        is NotificationTarget.Activity ->
            navController.navigate(ActivityDetailRoute(target.id, target.assignmentId))

        is NotificationTarget.ReceivedCard -> {
            navController.openTab(DearbyTab.Contacts)
            navController.popBackStack<ContactsRoute>(inclusive = false)
            navController.navigate(ReceivedCardRoute(target.id))
        }

        is NotificationTarget.Profile -> navController.navigate(UserProfileRoute(target.handle))

        is NotificationTarget.Organization -> navController.navigate(OrganizationRoute(target.id))

        NotificationTarget.Affiliations -> navController.navigate(AffiliationsRoute) {
            launchSingleTop = true
        }

        NotificationTarget.PastActivityAdd -> navController.navigate(PastActivityAddRoute) {
            launchSingleTop = true
        }

        NotificationTarget.Qr -> {
            navController.openTab(DearbyTab.Qr)
            navController.popBackStack<QrRoute>(inclusive = false)
        }

        NotificationTarget.None -> Unit
    }
}

// 전환 중 두 번 눌러도 한 단계만 돌아가고 한 화면만 열린다
private fun NavController.back(entry: NavBackStackEntry) {
    if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) popBackStack()
}

private fun NavController.open(route: Any, from: NavBackStackEntry) {
    if (from.lifecycle.currentState == Lifecycle.State.RESUMED) navigate(route)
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

private val DearbyTab.needsSignIn: Boolean
    get() = this == DearbyTab.Profile || this == DearbyTab.Qr || this == DearbyTab.Contacts
