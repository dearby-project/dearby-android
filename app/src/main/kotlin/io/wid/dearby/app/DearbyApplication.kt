package io.wid.dearby.app

import android.app.Application
import io.wid.dearby.BuildConfig
import io.wid.dearby.entities.activity.ActivityApi
import io.wid.dearby.entities.activity.ActivityDetailStore
import io.wid.dearby.entities.activity.ActivityFeedStore
import io.wid.dearby.entities.activity.DiscoverApi
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.activity.RememberedTracks
import io.wid.dearby.entities.affiliation.AffiliationApi
import io.wid.dearby.entities.application.ApplicationApi
import io.wid.dearby.entities.assignment.AssignmentApi
import io.wid.dearby.entities.block.BlockApi
import io.wid.dearby.entities.block.BlockStore
import io.wid.dearby.entities.block.ReportApi
import io.wid.dearby.entities.calendar.CalendarFeedApi
import io.wid.dearby.entities.calendar.CalendarFileApi
import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.entities.category.CategoryApi
import io.wid.dearby.entities.contactshare.ContactShareApi
import io.wid.dearby.entities.follow.FollowApi
import io.wid.dearby.entities.follow.FollowStore
import io.wid.dearby.entities.identity.IdentityApi
import io.wid.dearby.entities.identity.IdentityStore
import io.wid.dearby.entities.matchqueue.MatchQueueStore
import io.wid.dearby.entities.matchqueue.QueueApi
import io.wid.dearby.entities.myactivity.MyActivitiesStore
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.myactivity.ProfileActivitiesStore
import io.wid.dearby.entities.notification.NotificationApi
import io.wid.dearby.entities.notification.NotificationStore
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.pastrecord.PastRecordApi
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.program.ProgramApi
import io.wid.dearby.entities.project.MyProjectsStore
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.entities.region.RegionApi
import io.wid.dearby.entities.session.AccountApi
import io.wid.dearby.entities.session.Session
import io.wid.dearby.entities.session.SessionState
import io.wid.dearby.entities.team.TeamApi
import io.wid.dearby.entities.team.TeamStore
import io.wid.dearby.entities.timetable.TimetableApi
import io.wid.dearby.entities.timetable.TodayStore
import io.wid.dearby.features.affiliation.AffiliationVerifier
import io.wid.dearby.features.auth.SignInController
import io.wid.dearby.features.createprofile.ProfileOnboarding
import io.wid.dearby.features.editproject.GitHubController
import io.wid.dearby.features.follow.SeriesFollowController
import io.wid.dearby.features.inquiry.InquiryApi
import io.wid.dearby.features.liveevent.LiveEventNotifier
import io.wid.dearby.features.push.PushNotifications
import io.wid.dearby.features.push.PushRegistrar
import io.wid.dearby.features.recruitmentalert.AlertOutcome
import io.wid.dearby.features.recruitmentalert.RecruitmentAlertController
import io.wid.dearby.features.todaychanges.TodayChangesStore
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.api.UploadApi
import io.wid.dearby.shared.lib.FirebaseEmailLink
import io.wid.dearby.shared.lib.isUuid
import io.wid.dearby.shared.storage.SecureStore
import io.wid.dearby.shared.storage.ThemeModeStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val PUSH_UNREGISTER_TIMEOUT_MS = 3_000L

/** 앱 프로세스 하나에 하나씩 두는 객체를 조립한다(화면 회전 · 로그인 브라우저를 다녀와도 남는다) */
class DearbyApplication : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        PushNotifications.createChannels(this)
        graph = AppGraph(this)
    }
}

class AppGraph(app: Application) {
    // debugStorage · debugHttpClient는 Release에서는 받은 것 · 기본 클라이언트 그대로다(Debug만 가짜 데이터를 끼울 수 있다)
    private val store = debugStorage(app, SecureStore(app))
    val session = Session(BuildConfig.DEARBY_API_ORIGIN, store, debugHttpClient(app))
    private val api = ApiClient(BuildConfig.DEARBY_API_ORIGIN, session.http)
    val profiles = ProfileApi(api)
    val uploads = UploadApi(api)
    val myProfile = MyProfileStore(profiles)
    val projectApi = ProjectApi(api)
    val myProjects = MyProjectsStore(projectApi)
    val onboarding = ProfileOnboarding(myProfile, session)
    val identities = IdentityStore(IdentityApi(api))
    val account = AccountApi(api, session)
    val themeMode = ThemeModeStore(app)
    val inquiries = InquiryApi(api)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // 알림: 종 배지 · 목록 · 설정과 이 기기의 푸시 토큰(README "푸시"). 로그아웃하면 수를 비우고 토큰 id를 잊는다
    val notificationApi = NotificationApi(api)
    val notifications = NotificationStore(notificationApi, scope)
    val push = PushRegistrar(app, notificationApi)

    // 시간표: 활동의 전체 · 내 일정, 내 시간표, 홈의 오늘 카드(로그아웃하면 비운다)
    val timetableApi = TimetableApi(api)

    // 행사 진행 중 알림: 오늘 카드를 받을 때마다 고치고 로그아웃하면 걷는다(README "행사 진행 중 알림")
    val liveEvent = LiveEventNotifier(app)
    val today = TodayStore(timetableApi, scope) { cards ->
        if (cards == null) liveEvent.clear() else liveEvent.update(cards)
    }

    // 챕터와 과제(활동 상세)
    val assignmentApi = AssignmentApi(api)

    // 참가자 목록에서 공유
    val contactShare = ContactShareApi(api)

    // 신고 · 차단(설정 › 차단한 사람, 프로필 · 받은 명함 · 참가자 목록의 메뉴). 로그아웃하면 비운다
    val blocks = BlockStore(BlockApi(api), ReportApi(api))

    // 조직 · 시리즈 팔로우(조직 · 프로그램 화면의 단추, 설정 › 팔로우한 곳). 목록은 로그아웃하면 비운다
    val followApi = FollowApi(api)
    val follows = FollowStore(followApi)

    // 앱 참여 신청과 지원서 질문(활동 상세의 참여 막대)
    val applications = ApplicationApi(api)

    // 팀(활동 상세의 팀 카드 · 팀 화면 · 팀 찾기). 활동 id 열쇠, 로그아웃하면 비운다
    val teams = TeamStore(TeamApi(api))

    // 캘린더 구독 주소(설정)
    val calendarFeeds = CalendarFeedApi(api)

    // 소속 인증(기관 이메일 링크)과 동아리 등록 요청. 메일 링크가 화면 밖에서 돌아오므로 인증은 앱 범위에서 돈다
    val affiliationApi = AffiliationApi(api)
    val affiliationVerifier = AffiliationVerifier(
        api = affiliationApi,
        emailLink = debugEmailLink(app, FirebaseEmailLink(app)),
        storage = store,
        session = session.state,
        continueUrl = BuildConfig.DEARBY_WEB_ORIGIN + AffiliationVerifier.RETURN_PATH,
    )

    // 캘린더 파일로 받기(활동 상세의 행동 타일)
    val calendarFiles = CalendarFileApi(api)

    // 홈의 공개 활동 목록 둘과 활동 상세. 로그인과 관계없는 공개 조회라 로그아웃해도 비우지 않는다
    val activityApi = ActivityApi(api)

    // 발견 목록(서버 discover.md): 프로그램마다 한 줄. 홈은 모집 중의 처음 다섯 줄을, 발견은 모집 예정을 보여 준다
    val discoverApi = DiscoverApi(api)
    val regionApi = RegionApi(api)
    val openActivities = ActivityFeedStore(
        { cursor, size ->
            discoverApi.activities(RecruitmentStatus.Open, size = size, cursor = cursor)
        },
        RecruitmentStatus.Open,
        scope,
        firstSize = DiscoverApi.PREVIEW_SIZE,
    )
    val upcomingActivities = ActivityFeedStore(
        { cursor, size ->
            discoverApi.activities(RecruitmentStatus.Upcoming, size = size, cursor = cursor)
        },
        RecruitmentStatus.Upcoming,
        scope,
        firstSize = DiscoverApi.PREVIEW_SIZE,
    )
    val activityDetails = ActivityDetailStore(activityApi, scope)

    // 활동 상세의 일정 카드에서 고른 트랙(기기에 활동 id로 기억)
    val rememberedTracks = RememberedTracks(app)

    // 프로그램 · 조직 화면. 화면마다 ViewModel이 불러온다(공개 조회라 로그아웃해도 비우지 않는다)
    val programApi = ProgramApi(api)
    val organizationApi = OrganizationApi(api)

    // 프로필 수정의 직무 고르기. 나무를 한 번 받아 나눠 쓴다(공개 조회)
    val categories = CategoryApi(api)

    // 홈의 내 활동 묶음(로그인한 사용자). 로그아웃하면 비운다
    val myActivityApi = MyActivityApi(api)
    val myActivities = MyActivitiesStore(myActivityApi, scope, assignmentApi)

    // 홈의 "오늘의 변경": 오늘 걸친 쉬는 날과 오늘 취소된 회차(오늘 카드와 같은 때 받고 로그아웃하면 비운다)
    val todayChanges = TodayChangesStore(timetableApi, activityApi, myActivityApi, scope)
    val profileActivities = ProfileActivitiesStore(myActivityApi, scope)

    // 지난 활동 추가의 등록 요청 · 개인 기록 고치기(내 활동 · 내 프로필 · 지난 활동 추가 화면). 화면마다 부르고 앱 범위에 쥐는 내용은 없다
    val pastRecordApi = PastRecordApi(api)

    // 명함 탭: 내 명함 · QR 교환 · 받은 명함. 화면마다 ViewModel이 불러온다(앱 범위에 쥐는 내용이 없어 로그아웃 때 비울 것이 없다)
    val cardApi = CardApi(api)

    // 맞춤 대기열의 API(상태는 아래 recruitmentAlerts 뒤의 matchQueue가 쥔다)
    val matchQueueApi = QueueApi(api)
    val signIn = SignInController(
        api,
        session,
        store,
        onSignedIn = onboarding::checkAfterSignIn,
        // 연결한 로그인 목록과 프로필(디스코드 연락처가 달라진다)을 다시 받는다
        onLinked = {
            scope.launch { identities.load() }
            scope.launch { myProfile.load() }
        },
    )

    // 웹에서 받아 둔 명함 옮기기(링크의 이관 코드): 로그인 → 프로필 만들기 → 옮기기
    val guestClaim = GuestClaimCoordinator(cardApi, session, signIn, onboarding, myProfile)

    // "열리면 알림": 로그아웃 상태면 로그인 시트를 먼저 올린다
    val recruitmentAlerts = RecruitmentAlertController(discoverApi) { signIn.requireSignIn() }

    // 발견 목록의 지난 시리즈 줄 "시리즈 팔로우": 로그아웃 상태면 로그인 시트를 먼저 올린다. 로그인하면 아래에서 내 팔로우 목록을 받아 둔다
    val seriesFollows =
        SeriesFollowController(followApi, follows, { signIn.requireSignIn() }, scope)

    // 맞춤 대기열(홈 · 발견의 카드와 대기열 화면). 서버의 오늘 묶음이고 로그아웃하면 비운다.
    // 모집 예정 카드의 "열리면 알림"은 위 컨트롤러로 걸어 첫 알림 권한 안내가 같이 걸린다
    val matchQueue = MatchQueueStore(matchQueueApi, scope, followApi) { id, on ->
        recruitmentAlerts.set(id, on) == AlertOutcome.Changed
    }

    // GitHub 연결 · 비공개 저장소 가져오기. 연결하면 프로필(소셜 링크)을 다시 받는다
    val github = GitHubController(
        projectApi,
        session,
        store,
        onConnected = { scope.launch { myProfile.load() } },
        onDisconnected = { scope.launch { myProfile.load() } },
    )

    private val signedIn get() = session.state.value is SessionState.SignedIn

    /** 푸시 토큰을 지금 상태(로그인 · 알림 권한)에 맞춘다 */
    fun syncPush() {
        scope.launch { push.sync(signedIn) }
    }

    /** 설정 앱에서 알림 권한을 바꾸고 돌아왔으면 맞춘다(화면이 다시 보일 때 부른다) */
    fun syncPushIfPermissionChanged() {
        scope.launch { push.syncIfPermissionChanged(signedIn) }
    }

    /** 앱이 앞에 올 때 오늘 카드를 새로 받는다(홈의 "오늘"과 행사 진행 중 알림). 로그인했을 때만 */
    fun refreshToday() {
        if (signedIn) {
            today.refresh()
            todayChanges.refresh()
        }
    }

    // 알림 설정의 "행사 진행 중 표시"는 서버가 저장만 한다(기기마다 같게). 로그인하면 받아 둔다. 못 받으면 둔 값을 쓴다
    private fun syncEventInProgress() {
        scope.launch {
            try {
                liveEvent.setEnabled(notificationApi.settings().eventInProgress)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 다음 로그인 · 설정 화면에서 다시 받는다
            }
        }
    }

    /** 이 기기의 푸시 토큰을 먼저 지우고(세션이 있어야 지울 수 있다) 로그아웃한다. 지우기가 늦어도 3초 뒤에는 로그아웃한다 */
    fun signOut() {
        scope.launch {
            withTimeoutOrNull(PUSH_UNREGISTER_TIMEOUT_MS) { push.unregister() }
            session.signOut()
        }
    }

    /** 탈퇴: 푸시 토큰을 먼저 지운다. 탈퇴가 실패하면 토큰을 다시 올린다 */
    suspend fun deleteAccount() {
        withTimeoutOrNull(PUSH_UNREGISTER_TIMEOUT_MS) { push.unregister() }
        try {
            account.delete()
        } catch (e: Exception) {
            if (e !is CancellationException) syncPush()
            throw e
        }
    }

    /**
     * 선발 결과 묻기 알림의 행동 버튼(`PASSED` · `FAILED`): 알림 data의 `passedStatusOptionId` · `failedStatusOptionId`(없으면 내 기록에서
     * 그 일정의 같은 종류 선택지)를 남기고 읽음으로 한다.
     * 실패해도 조용히 끝낸다(앱을 열면 상세에서 다시 남길 수 있다). 끝나면 [done]
     */
    fun answerStage(data: Map<String, String>, kind: String, done: () -> Unit) {
        scope.launch {
            try {
                val activityId = data["activityId"]?.takeIf(::isUuid) ?: return@launch
                val scheduleId = data["scheduleId"]?.takeIf(::isUuid) ?: return@launch
                if (!signedIn) return@launch
                // 서버가 알림에 실어 준 선택지(STAGE_QUESTION data), 없으면(옛 알림) 내 기록에서 같은 종류를 찾는다
                val given = when (kind) {
                    "PASSED" -> data["passedStatusOptionId"]
                    "FAILED" -> data["failedStatusOptionId"]
                    else -> null
                }?.takeIf(::isUuid)
                val optionId = given ?: myActivityApi.get(activityId)?.resolved?.schedules
                    ?.firstOrNull { it.id == scheduleId }?.statusOptions
                    ?.firstOrNull { it.kind == kind }?.id ?: return@launch
                myActivityApi.recordStage(scheduleId, optionId)
                data["notificationId"]?.takeIf(::isUuid)?.let { notifications.markRead(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 앱 상세에서 다시 남긴다
            } finally {
                done()
            }
        }
    }

    init {
        // 로그인 상태가 되면(시작할 때 되찾은 경우 포함) 푸시 토큰을 올리고 안 읽은 수를 받는다
        scope.launch {
            session.state.collect {
                if (it is SessionState.SignedIn) {
                    seriesFollows.load()
                    push.sync(signedIn = true)
                    notifications.refreshUnread()
                    syncEventInProgress()
                }
            }
        }
        // 로그아웃하면 앞 계정의 프로필 · 프로젝트 · 연결된 로그인이 남지 않게 비운다(다음 로그인이 앞 계정의 내용을 잠깐이라도 보이지 않게)
        scope.launch {
            session.state.collect {
                if (it is SessionState.SignedOut) {
                    myProfile.clear()
                    myProjects.clear()
                    github.clear()
                    identities.clear()
                    blocks.clear()
                    follows.clear()
                    matchQueue.clear()
                    teams.clear()
                    myActivities.clear()
                    profileActivities.clear()
                    notifications.clear()
                    push.forget()
                    today.clear()
                    todayChanges.clear()
                }
            }
        }
    }
}
