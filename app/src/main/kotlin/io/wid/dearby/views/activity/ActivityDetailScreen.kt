package io.wid.dearby.views.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.ActivityApi
import io.wid.dearby.entities.activity.ActivityDetailState
import io.wid.dearby.entities.activity.ActivityDetailStore
import io.wid.dearby.entities.activity.ActivityHoliday
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.JoinMode
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.activity.RelatingActivity
import io.wid.dearby.entities.activity.RememberedTracks
import io.wid.dearby.entities.activity.ui.message
import io.wid.dearby.entities.application.ApplicationAnswer
import io.wid.dearby.entities.application.ApplicationApi
import io.wid.dearby.entities.assignment.AssignmentApi
import io.wid.dearby.entities.block.BlockStore
import io.wid.dearby.entities.calendar.CalendarFileApi
import io.wid.dearby.entities.contactshare.ContactShareApi
import io.wid.dearby.entities.contactshare.MyContactShare
import io.wid.dearby.entities.myactivity.ApprovalStatus
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.myactivity.MyActivityLabels
import io.wid.dearby.entities.myactivity.SaveType
import io.wid.dearby.entities.profile.ProfileSaveFailure
import io.wid.dearby.entities.session.SessionState
import io.wid.dearby.entities.team.Team
import io.wid.dearby.entities.team.TeamApplyMode
import io.wid.dearby.entities.team.TeamState
import io.wid.dearby.entities.team.TeamStore
import io.wid.dearby.entities.timetable.Timetable
import io.wid.dearby.entities.timetable.TimetableApi
import io.wid.dearby.features.block.Person
import io.wid.dearby.features.block.rememberBlockPrompt
import io.wid.dearby.features.calendaroverlap.CalendarOverlapButton
import io.wid.dearby.features.editprofile.rememberSaveFailureText
import io.wid.dearby.features.joinactivity.ApplicationDone
import io.wid.dearby.features.joinactivity.ApplicationMode
import io.wid.dearby.features.joinactivity.ApplicationSheet
import io.wid.dearby.features.joinactivity.ApplicationViewModel
import io.wid.dearby.features.joinactivity.JoinBar
import io.wid.dearby.features.joinactivity.MyApplicationSheet
import io.wid.dearby.features.joinactivity.TeamApplyOption
import io.wid.dearby.features.joinactivity.joinsInApp
import io.wid.dearby.features.team.TeamEditSheet
import io.wid.dearby.features.team.TeamSection
import io.wid.dearby.features.team.attempt
import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.lib.dearbyWebUrl
import io.wid.dearby.shared.lib.openExternal
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.lib.shareLink
import io.wid.dearby.shared.lib.webUrlOrNull
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyButtonSize
import io.wid.dearby.shared.ui.DearbyCoverScaffold
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyFloatingBar
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTopBarHeight
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.rememberNow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 활동 상세(시안 ③ ③-c~③-i ④): `GET /v1/activities/{id}` 응답으로 서버가 주는 것만 그린다(머리 → 일정 → 자격 → 장소 → 주최 → 구분 → 참여비 · 혜택).
 * 목록에서 열었으면 이미 가진 요약([summary])으로 머리를 먼저 그리고 응답이 오면 나머지를 채운다. 없는 활동(404)은 글 하나만 둔다.
 * 구분이 있으면 활동명 아래에서 고르고 화면 값은 고른 구분으로 해석한다. 상태는 [ActivityDetailViewModel]이 맡고 이 진입 Composable만 닿는다.
 * 모집 중이면 아래에 떠 있는 버튼이 신청 링크(없으면 공식 안내)를, 아니면 공식 안내를 연다.
 * 머리 아래 행동 줄에서 지원함 · 찜으로 담고 뺀다([SaveActions]). 탭 막대는 숨는 안쪽 화면이다. 캘린더 · 지도는 뒤 이슈가 더한다. 행동 줄 바로 아래에 "내 캘린더와 겹치는지 보기"([CalendarOverlapButton], 타임라인을 받은 뒤)
 */
@Composable
fun ActivityDetailScreen(
    activityId: String,
    details: ActivityDetailStore,
    summary: ActivitySummary?,
    myActivities: MyActivityApi,
    session: StateFlow<SessionState>,
    requireSignIn: suspend () -> Boolean,
    activityApi: ActivityApi,
    rememberedTracks: RememberedTracks,
    timetableApi: TimetableApi,
    assignmentApi: AssignmentApi,
    initialAssignmentId: String?,
    onOpenTimetable: (choose: Boolean) -> Unit,
    contactShareApi: ContactShareApi,
    onOpenParticipants: () -> Unit,
    onOpenProgram: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenActivity: (String) -> Unit = {},
    /**
     * 모집 예정인 활동의 행동 줄에서 담기 타일 뒤에 나란히 놓는 타일("열리면 알림"). 활동 id, 알림을 띄우는 함수,
     * 타일에 줄 Modifier(폭 · 높이)를 받는다
     */
    upcomingExtra: @Composable (
        activityId: String,
        showMessage: (String) -> Unit,
        modifier: Modifier,
    ) -> Unit = { _, _, _ -> },
    /** 행동 타일 "파일로 받기"의 ics 받기. null이면 타일이 없다 */
    calendarFiles: CalendarFileApi? = null,
    /** 행동 타일 "캘린더 구독"(설정 › 캘린더 구독). null이면 타일이 없다 */
    onOpenCalendar: (() -> Unit)? = null,
    /** 앱 참여 신청(앱에서 신청받는 활동의 참여 막대). null이면 막대가 없다 */
    applications: ApplicationApi? = null,
    /** 팀(서버 team.md). null이면 팀 카드 · 팀으로 지원이 없다 */
    teams: TeamStore? = null,
    /** 받은 팀 초대 메시지의 신고와 그 뒤 차단 묻기. null이면 신고 단추가 없다 */
    blocks: BlockStore? = null,
    onOpenTeam: () -> Unit = {},
    onOpenTeamFind: () -> Unit = {},
) {
    val model = viewModel {
        ActivityDetailViewModel(
            activityId,
            details,
            summary,
            createSavedStateHandle(),
            myActivities,
            session,
            requireSignIn,
        )
    }
    val state by model.uiState.collectAsState()
    // 선발 과정 · 일정 카드(서버 타임라인). 받지 못하면 지금의 일정 묶음으로 되돌아간다
    val timelineModel = viewModel {
        ActivityTimelineViewModel(activityId, activityApi, session, rememberedTracks)
    }
    val timeline by timelineModel.state.collectAsState()
    // 시간표 요약(없거나 받지 못하면 카드가 없다). 로그인 상태가 바뀌면 참가 여부가 달라진다
    val signedIn = session.collectAsState().value is SessionState.SignedIn
    // 참가자 목록 줄: 로그인했을 때 내 공유 상태(호스트가 켰는지 · 내가 확정된 참가자인지). 화면에 돌아올 때마다 새로 받는다
    var shareVersion by remember { mutableStateOf(0) }
    LifecycleResumeEffect(Unit) {
        shareVersion++
        onPauseOrDispose {}
    }
    val myShare by produceState<MyContactShare?>(null, activityId, signedIn, shareVersion) {
        value = if (signedIn) runCatching { contactShareApi.mine(activityId) }.getOrNull() else null
    }
    // 이 활동을 관련 활동으로 고른 활동들(받지 못하면 없는 것으로 둔다)
    val relating by produceState(emptyList<RelatingActivity>(), activityId) {
        value = runCatching { activityApi.relatingActivities(activityId) }.getOrDefault(emptyList())
    }
    // 쉬는 날(반복 일정이 있는 활동의 일정 카드에 보인다). 받지 못하면 없는 것으로 둔다
    val holidays by produceState(emptyList<ActivityHoliday>(), activityId) {
        value = runCatching { activityApi.holidays(activityId) }.getOrDefault(emptyList())
    }
    val timetable by produceState<Timetable?>(null, activityId, signedIn) {
        value = runCatching { timetableApi.timetable(activityId) }.getOrNull()
    }
    // 챕터와 과제(과제는 확정된 참가자만)
    val curriculumModel = viewModel { CurriculumViewModel(activityId, assignmentApi, session) }
    val curriculum by curriculumModel.state.collectAsState()
    val applicationModel = applications?.let { api ->
        viewModel { ApplicationViewModel(activityId, api) }
    }
    // 이 활동을 관리하는 사람(웹 · iOS와 같은 판정)에게는 참여 막대 대신 안내 한 줄. 못 받으면 관리자가 아닌 것으로 둔다
    val manages by produceState(false, activityId, signedIn, applications) {
        value = signedIn && applications != null &&
            runCatching { applications.managesActivity(activityId) }
                .getOrElse { if (it is CancellationException) throw it else false }
    }
    // 팀: 화면에 돌아올 때마다(팀 화면에서 바꿨을 수 있다) 다시 받는다
    val userId = (session.collectAsState().value as? SessionState.SignedIn)?.userId
    val teamStates = teams?.states?.collectAsState()?.value
    LaunchedEffect(teams, signedIn, shareVersion) { teams?.load(activityId, signedIn) }
    val teamHooks = teams?.let { store ->
        TeamHooks(
            store = store,
            blocks = blocks,
            state = teamStates?.get(activityId) ?: TeamState(),
            userId = userId,
            requireSignIn = requireSignIn,
            onOpenTeam = onOpenTeam,
            onOpenFind = onOpenTeamFind,
            applyAsTeam = { trackIds, answers ->
                store.apply(activityId, trackIds, answers)
                // 팀원마다 신청이 생겼다: 내 기록을 다시 받는다
                model.refresh()
            },
        )
    }
    ActivityDetailContent(
        manages = manages,
        team = teamHooks,
        application = applicationModel?.let {
            JoinActions(
                model = it,
                requireSignIn = requireSignIn,
                onRecord = { record ->
                    model.applied(record)
                    timelineModel.refresh()
                    curriculumModel.refresh()
                },
                onCancel = model::cancelApplication,
                onReload = model::refresh,
            )
        },
        state = state,
        curriculum = curriculum,
        curriculumModel = curriculumModel,
        initialAssignmentId = initialAssignmentId,
        relating = relating,
        myShare = myShare,
        onOpenParticipants = onOpenParticipants,
        timetable = timetable,
        onOpenTimetable = onOpenTimetable,
        timeline = timeline,
        holidays = holidays,
        onPickTracks = timelineModel::pick,
        actions = remember(model) {
            DetailActions(
                refresh = {
                    model.refresh()
                    timelineModel.refresh()
                    curriculumModel.refresh()
                },
                choose = model::choose,
                clearChoices = model::clearChoices,
                noticeShown = model::noticeShown,
                save = model::save,
                remove = model::remove,
                tracksAsked = model::tracksAsked,
                saveMessageShown = model::saveMessageShown,
                recordCompletion = model::recordCompletion,
                recordStage = { scheduleId, optionId ->
                    model.recordStage(scheduleId, optionId, onDone = timelineModel::refresh)
                },
            )
        },
        onOpenProgram = onOpenProgram,
        onOpenActivity = onOpenActivity,
        onBack = onBack,
        upcomingExtra = upcomingExtra,
        calendarFiles = calendarFiles,
        onOpenCalendar = onOpenCalendar,
        modifier = modifier,
    )
}

// 팀 카드와 참여 막대의 팀 동작
private class TeamHooks(
    val store: TeamStore,
    val blocks: BlockStore?,
    val state: TeamState,
    val userId: String?,
    val requireSignIn: suspend () -> Boolean,
    val onOpenTeam: () -> Unit,
    val onOpenFind: () -> Unit,
    val applyAsTeam: suspend (List<String>, List<ApplicationAnswer>?) -> Unit,
) {
    /** 내가 팀장인 지원 전 팀 */
    val leadingTeam: Team? get() = state.myTeam?.takeIf { state.isLeader(userId) && it.preApply }

    fun option(): TeamApplyOption? = leadingTeam?.let {
        TeamApplyOption(
            name = it.name,
            memberCount = it.members.size,
            minMembers = it.minMembers,
            maxMembers = it.maxMembers,
            allowsIndividual = state.settings?.mode != TeamApplyMode.TEAM,
        )
    }
}

// 앱 참여 신청의 동작. 신청 응답(내 활동)은 [onRecord]로 상세에 넘긴다
private class JoinActions(
    val model: ApplicationViewModel,
    val requireSignIn: suspend () -> Boolean,
    val onRecord: (MyActivity) -> Unit,
    val onCancel: () -> Unit,
    val onReload: () -> Unit,
)

// 화면의 사용자 동작(상태 올리기). 진입 Composable이 ViewModel의 함수로 채운다
private class DetailActions(
    val refresh: () -> Unit,
    val choose: (groupId: String, trackId: String) -> Unit,
    val clearChoices: () -> Unit,
    val noticeShown: () -> Unit,
    val save: (SaveType) -> Unit,
    val remove: () -> Unit,
    val tracksAsked: () -> Unit,
    val saveMessageShown: () -> Unit,
    val recordStage: (scheduleId: String, optionId: String?) -> Unit,
    val recordCompletion: (Boolean) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityDetailContent(
    /** 내가 관리하는 활동이다: 참여 막대 대신 웹에서 관리한다는 한 줄 */
    manages: Boolean,
    team: TeamHooks?,
    application: JoinActions?,
    state: ActivityDetailUiState,
    curriculum: CurriculumState,
    curriculumModel: CurriculumViewModel,
    initialAssignmentId: String?,
    relating: List<RelatingActivity>,
    myShare: MyContactShare?,
    onOpenParticipants: () -> Unit,
    timetable: Timetable?,
    onOpenTimetable: (Boolean) -> Unit,
    timeline: TimelineState,
    holidays: List<ActivityHoliday>,
    onPickTracks: (List<String>) -> Unit,
    actions: DetailActions,
    onOpenProgram: (String) -> Unit,
    onOpenActivity: (String) -> Unit,
    onBack: () -> Unit,
    upcomingExtra: @Composable (
        activityId: String,
        showMessage: (String) -> Unit,
        modifier: Modifier,
    ) -> Unit,
    calendarFiles: CalendarFileApi?,
    onOpenCalendar: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val openFailed = stringResource(R.string.link_open_failed)
    val showMessage: (String) -> Unit = { text ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }
    val openLink: (String) -> Unit = { href ->
        // 열 수 있는 앱이 없으면 알린다
        if (!context.openExternal(href)) showMessage(openFailed)
    }
    // 알림은 화면 범위에서 띄우고 바로 비운다(비워도 Snackbar는 제 시간만큼 남는다)
    LaunchedEffect(state.notice) {
        state.notice?.let {
            showMessage(it)
            actions.noticeShown()
        }
    }
    val failureText = rememberSaveFailureText()
    val saveMessage = state.saveMessage?.let { saveMessageText(it, failureText) }
    LaunchedEffect(state.saveMessage) {
        saveMessage?.let {
            showMessage(it)
            actions.saveMessageShown()
        }
    }
    // 받은 팀 초대 메시지의 신고(보낸 뒤 아직 차단하지 않은 사람이면 차단도 묻는다)
    val blockPrompt = team?.blocks?.let { rememberBlockPrompt(it, showMessage) }
    val joinBar = application?.takeIf { state.activity?.joinsInApp() == true }
    val cta = state.activity?.takeIf { joinBar == null }?.let(::callToAction)
    val barShown = cta != null || joinBar != null
    var barHeight by remember { mutableStateOf(0.dp) }
    val reserve = if (barShown) barHeight else 0.dp
    val applicationState = joinBar?.model?.state?.collectAsState()?.value
    var confirmingCancel by rememberSaveable { mutableStateOf(false) }
    var creatingTeam by rememberSaveable { mutableStateOf(false) }
    if (creatingTeam && team != null) {
        val activityId = state.activity?.id
        TeamEditSheet(
            title = stringResource(R.string.team_create),
            saveLabel = stringResource(R.string.team_create_save),
            onSave = { name, intro ->
                attempt {
                    team.store.create(activityId ?: return@attempt, name, intro.ifEmpty { null })
                }
                    .also {
                        if (it ==
                            null
                        ) {
                            showMessage(context.getString(R.string.team_created, name))
                        }
                    }
            },
            onDismiss = { creatingTeam = false },
        )
    }
    if (joinBar != null) {
        LaunchedEffect(joinBar.model) { joinBar.model.prefetchQuestions() }
        val doneText = applicationState?.done?.let { stringResource(applicationDoneText(it)) }
        LaunchedEffect(doneText) {
            if (doneText != null) {
                showMessage(doneText)
                joinBar.model.doneShown()
            }
        }
        // 그 사이 모집이 바뀌었으면 활동을 다시 받는다(웹과 같다)
        LaunchedEffect(applicationState?.error) {
            if (applicationState?.error == R.string.apply_not_open) joinBar.onReload()
        }
    }

    DearbyCoverScaffold(
        onBack = onBack,
        modifier = modifier,
        actions = state.activity?.let { activity ->
            {
                IconButton(
                    onClick = {
                        context.shareLink(activity.name, dearbyWebUrl("/activities/${activity.id}"))
                    },
                ) {
                    Icon(
                        Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.share),
                    )
                }
            }
        },
    ) { padding ->
        // 고정 버튼과 알림은 Scaffold 막대가 아니라 콘텐츠 위에 겹친다(시안 "하단 CTA는 플로팅")
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (state.detail is ActivityDetailState.NotFound) {
                DearbyEmptyState(
                    icon = Icons.Outlined.Search,
                    title = stringResource(R.string.activity_not_found),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = actions.refresh) {
                    Content(
                        state = state,
                        // 개설자가 자기 활동에 신청했으면 참여 막대가 호스트 안내뿐이라 담기 메뉴에서 신청을 취소한다
                        onCancelApplication = joinBar?.takeIf { manages && state.saveLocked }
                            ?.onCancel,
                        curriculum = curriculum,
                        curriculumModel = curriculumModel,
                        initialAssignmentId = initialAssignmentId,
                        relating = relating,
                        myShare = myShare,
                        onOpenParticipants = onOpenParticipants,
                        timetable = timetable,
                        onOpenTimetable = onOpenTimetable,
                        timeline = timeline,
                        holidays = holidays,
                        onPickTracks = onPickTracks,
                        actions = actions,
                        bottom = reserve,
                        showNote = cta != null,
                        onOpenLink = openLink,
                        onOpenProgram = onOpenProgram,
                        onOpenActivity = onOpenActivity,
                        upcomingExtra = { id, tile -> upcomingExtra(id, showMessage, tile) },
                        teamCard = team?.let { hooks ->
                            {
                                val activity = state.activity
                                if (activity != null) {
                                    TeamSection(
                                        activity = activity,
                                        state = hooks.state,
                                        store = hooks.store,
                                        userId = hooks.userId,
                                        record = state.record,
                                        requireSignIn = hooks.requireSignIn,
                                        showMessage = showMessage,
                                        onOpenTeam = hooks.onOpenTeam,
                                        onOpenFind = hooks.onOpenFind,
                                        onReport = blockPrompt?.let { prompt ->
                                            { invitation ->
                                                prompt.reportInvitation(
                                                    invitation.id,
                                                    Person(
                                                        invitation.sender.handle.orEmpty(),
                                                        invitation.sender.displayName,
                                                    ),
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        },
                        calendarTiles = calendarTiles(
                            calendarFiles,
                            onOpenCalendar,
                            timeline,
                            showMessage,
                        ),
                    )
                }
            }
            if (cta != null) {
                DearbyFloatingBar(onHeightChanged = { barHeight = it }) {
                    CtaButton(cta.title) { openLink(cta.url) }
                }
            }
            val joinActivity = state.activity
            if (joinBar != null && joinActivity != null && manages) {
                DearbyFloatingBar(onHeightChanged = { barHeight = it }) {
                    Text(
                        stringResource(R.string.apply_host_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .wrapContentHeight(Alignment.CenterVertically),
                    )
                }
            } else if (joinBar != null && joinActivity != null && applicationState != null) {
                DearbyFloatingBar(onHeightChanged = { barHeight = it }) {
                    JoinBar(
                        activity = joinActivity,
                        record = state.record,
                        busy = state.saveBusy || applicationState.sending,
                        hasQuestions = applicationState.questions.orEmpty().isNotEmpty(),
                        onApply = {
                            scope.launch {
                                // 로그인을 거쳐 왔으면 기록이 오기를 기다리지 않고 연다(신청은 서버가 다시 본다)
                                if (joinBar.requireSignIn()) {
                                    val option = team?.option()
                                    joinBar.model.open(
                                        ApplicationMode.Apply,
                                        joinActivity,
                                        state.record,
                                        team = option,
                                        asTeam = option != null,
                                    )
                                }
                            }
                        },
                        onChangeTracks = {
                            joinBar.model.open(
                                ApplicationMode.Tracks,
                                joinActivity,
                                state.record,
                                asTeam = state.record?.teamId != null,
                            )
                        },
                        onOpenMine = joinBar.model::openMine,
                        onCancel = { confirmingCancel = true },
                        teamMode = team?.state?.settings?.mode ?: TeamApplyMode.INDIVIDUAL,
                        myTeam = team?.state?.myTeam,
                        isLeader = team?.state?.isLeader(team.userId) == true,
                        onCreateTeam = {
                            scope.launch {
                                if (team?.requireSignIn?.invoke() ==
                                    true
                                ) {
                                    creatingTeam = true
                                }
                            }
                        },
                    )
                }
                ApplicationSheet(
                    activity = joinActivity,
                    state = applicationState,
                    onChooseTrack = joinBar.model::chooseTrack,
                    onText = joinBar.model::onText,
                    onChoice = joinBar.model::onChoice,
                    onRetryQuestions = joinBar.model::retryQuestions,
                    onAsTeam = joinBar.model::setAsTeam,
                    onSubmit = {
                        joinBar.model.submit(
                            joinActivity,
                            joinBar.onRecord,
                            onTeamApply = team?.applyAsTeam,
                        )
                    },
                    onDismiss = joinBar.model::close,
                )
                if (applicationState.mineOpen) {
                    MyApplicationSheet(
                        mine = applicationState.mine,
                        failed = applicationState.mineFailed,
                        canEdit = state.record?.approvalStatus == ApprovalStatus.Pending &&
                            joinActivity.recruitmentStatus == RecruitmentStatus.Open,
                        onEdit = {
                            joinBar.model.closeMine()
                            joinBar.model.open(
                                ApplicationMode.Answers,
                                joinActivity,
                                state.record,
                                asTeam = state.record?.teamId != null,
                            )
                        },
                        onDismiss = joinBar.model::closeMine,
                    )
                }
                if (confirmingCancel) {
                    val approved = state.record?.approvalStatus == ApprovalStatus.Approved
                    val cancelTitle = if (approved) {
                        R.string.apply_cancel_approved_title
                    } else {
                        R.string.apply_cancel_title
                    }
                    val cancelLabel =
                        if (approved) R.string.apply_cancel_approved else R.string.apply_cancel
                    AlertDialog(
                        modifier = dearbyDialogOutline(),
                        onDismissRequest = { confirmingCancel = false },
                        title = {
                            Text(stringResource(cancelTitle))
                        },
                        text = { Text(stringResource(R.string.apply_cancel_message)) },
                        confirmButton = {
                            TextButton(onClick = {
                                confirmingCancel = false
                                joinBar.onCancel()
                            }) {
                                Text(
                                    stringResource(cancelLabel),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { confirmingCancel = false }) {
                                Text(stringResource(R.string.apply_keep))
                            }
                        },
                    )
                }
            }
            DearbySnackbarHost(
                snackbar,
                // 막대가 있으면 그 위(막대 높이에 제스처 막대 자리가 들어 있다), 없으면 제스처 막대 위
                Modifier.align(Alignment.BottomCenter).then(
                    if (barShown) {
                        Modifier.padding(bottom = barHeight)
                    } else {
                        Modifier.navigationBarsPadding()
                    },
                ),
            )
        }
    }
}

@Composable
private fun Content(
    state: ActivityDetailUiState,
    onCancelApplication: (() -> Unit)?,
    curriculum: CurriculumState,
    curriculumModel: CurriculumViewModel,
    initialAssignmentId: String?,
    relating: List<RelatingActivity>,
    myShare: MyContactShare?,
    onOpenParticipants: () -> Unit,
    timetable: Timetable?,
    onOpenTimetable: (Boolean) -> Unit,
    timeline: TimelineState,
    holidays: List<ActivityHoliday>,
    onPickTracks: (List<String>) -> Unit,
    actions: DetailActions,
    bottom: Dp,
    showNote: Boolean,
    onOpenLink: (String) -> Unit,
    onOpenProgram: (String) -> Unit,
    onOpenActivity: (String) -> Unit,
    upcomingExtra: @Composable (activityId: String, modifier: Modifier) -> Unit,
    calendarTiles: List<@Composable (Activity, Modifier) -> Unit>,
    teamCard: (@Composable () -> Unit)? = null,
) {
    val now by rememberNow()
    val today = seoulToday(now)
    val scope = rememberCoroutineScope()
    var pickerOpen by remember { mutableStateOf(false) }
    var trackSheetOpen by rememberSaveable { mutableStateOf(false) }
    // 과제 알림으로 열었으면 그 과제 시트를 띄운다(과제를 받은 뒤에, 한 번)
    var openAssignmentId by rememberSaveable { mutableStateOf(initialAssignmentId) }
    val picker = remember { BringIntoViewRequester() }
    // 카드의 "선택하기"는 머리의 구분 표시를 화면에 보이게 한 뒤 그 아래로 메뉴를 연다(시안 ③-h)
    val openPicker: () -> Unit = {
        scope.launch {
            // 사용자가 스크롤해 끌어오기가 취소돼도 메뉴는 연다
            try {
                picker.bringIntoView()
            } finally {
                pickerOpen = true
            }
        }
    }
    // 지원함에 담았는데 고르지 않은 묶음이 남았으면 구분 메뉴를 열어 준다(시안 ③-d · 설명 글)
    LaunchedEffect(state.askTracks) {
        if (state.askTracks) {
            actions.tracksAsked()
            openPicker()
        }
    }
    val activity = state.activity
    val choices = state.choices
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(
                start = DearbySpacing.gutter,
                end = DearbySpacing.gutter,
                top = DearbyTopBarHeight,
                bottom = 24.dp + bottom,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        state.head?.let { head ->
            ActivityHeadView(head, onOpenProgram = { onOpenProgram(head.program.id) }) {
                if (activity != null && choices != null && activity.trackGroups.isNotEmpty()) {
                    TrackPicker(
                        groups = activity.trackGroups,
                        chosen = choices.chosen,
                        text = choices.pickerText,
                        expanded = pickerOpen,
                        onExpandedChange = { pickerOpen = it },
                        onChoose = actions.choose,
                        onClear = actions.clearChoices,
                        requester = picker,
                        lockedGroupIds = state.lockedGroupIds,
                    )
                }
            }
        }
        if (activity != null) {
            SaveActions(
                saved = state.saved,
                enabled = !state.saveBusy,
                // 앱 참여 활동은 지원함이 신청으로만 된다(서버 409 USE_APPLICATION)
                canApply = activity.joinMode == JoinMode.External ||
                    activity.joinMode == JoinMode.Unknown,
                locked = state.saveLocked,
                applicationStatus = state.record?.approvalStatus,
                onCancelApplication = onCancelApplication,
                confirmRemove = state.removeNeedsConfirm,
                onSave = actions.save,
                onRemove = actions.remove,
                // 모집 예정이면 담기 뒤에 같은 타일로 "열리면 알림"(계약 "열리면 알림"), 이어서 "캘린더 구독" · "파일로 받기"
                trailing = listOfNotNull<@Composable (Modifier) -> Unit>(
                    if (activity.recruitmentStatus == RecruitmentStatus.Upcoming) {
                        { tile -> upcomingExtra(activity.id, tile) }
                    } else {
                        null
                    },
                ) + calendarTiles.map { tile -> { modifier -> tile(activity, modifier) } },
            )
            // 일정 카드가 쓰는 타임라인(고른 트랙의 일정)을 받은 뒤에만: 그 일정을 기기 캘린더와 비교한다
            (timeline as? TimelineState.Loaded)?.timeline?.let { loaded ->
                CalendarOverlapButton(
                    activity = activity,
                    timeline = loaded,
                    holidays = holidays,
                    onChooseTrack = if (loaded.trackChoice.required) {
                        { trackSheetOpen = true }
                    } else {
                        null
                    },
                )
            }
        }
        when (val detail = state.detail) {
            is ActivityDetailState.Loaded -> {
                if (choices != null) {
                    ActivityDetailSections(
                        activity = detail.activity,
                        choices = choices,
                        today = today,
                        onOpenLink = onOpenLink,
                        onChoose = openPicker,
                        onOpenProgram = onOpenProgram,
                        // 일정마다 장소가 다른지는 일정 카드가 쓰는 일정(고른 트랙의 일정)으로 본다
                        placeSchedules = (timeline as? TimelineState.Loaded)?.timeline?.schedules
                            ?: choices.resolved.schedules,
                        schedule = when (timeline) {
                            TimelineState.Loading -> {
                                { TimelineLoadingCard() }
                            }

                            is TimelineState.Loaded -> {
                                {
                                    // 발표가 지난 선발 단계의 결과 질문은 일정 카드 위 첫 카드다(시안 ㉖-b3)
                                    val question = state.record
                                        ?.let { MyActivityLabels.stageQuestion(it, now) }
                                    if (question != null) {
                                        StageQuestionCard(question) { q, passed ->
                                            actions.recordStage(
                                                q.scheduleId,
                                                if (passed) q.passedOptionId else q.failedOptionId,
                                            )
                                        }
                                    }
                                    ActivityTimelineCards(
                                        activity = detail.activity,
                                        timeline = timeline.timeline,
                                        today = today,
                                        now = now,
                                        onChoose = { trackSheetOpen = true },
                                        onOpenLink = onOpenLink,
                                        holidays = holidays,
                                        activityPlace = choices.resolved.place,
                                        deadlines = curriculum.assignments.map {
                                            ScheduleDeadline(
                                                it.id,
                                                it.dueAt.date,
                                                it.title,
                                                it.dueAt.time?.clockText(),
                                            )
                                        },
                                    )
                                }
                            }

                            TimelineState.Unavailable -> null
                        },
                        afterSchedule = {
                            CurriculumCard(
                                state = curriculum,
                                schedules = detail.activity.schedules,
                                today = today,
                                now = now,
                                onOpen = { openAssignmentId = it.id },
                            )
                            timetable?.let { TimetableSummaryCard(it, onOpenTimetable) }
                            if (state.stageRecords.isNotEmpty()) {
                                StageRecordCard(
                                    schedules = state.stageRecords,
                                    today = today,
                                    busy = state.saveBusy,
                                    onRecord = actions.recordStage,
                                )
                            }
                            teamCard?.invoke()
                            ParticipantsEntry(myShare, onOpenParticipants)
                            RelatedActivitiesCard(
                                related = detail.activity.related,
                                relating = relating,
                                onOpenActivity = onOpenActivity,
                                onOpenProgram = onOpenProgram,
                            )
                            state.completion?.let {
                                CompletionCard(
                                    view = it,
                                    today = today,
                                    busy = state.saveBusy,
                                    onRecord = actions.recordCompletion,
                                )
                            }
                        },
                    )
                }
                val assignment = openAssignmentId?.let { id ->
                    curriculum.assignments.firstOrNull {
                        it.id ==
                            id
                    }
                }
                if (assignment != null) {
                    AssignmentSheet(
                        assignment = assignment,
                        chapterName = curriculum.chapters.firstOrNull {
                            it.id ==
                                assignment.chapterId
                        }?.name,
                        sending = curriculum.sending,
                        today = today,
                        now = now,
                        onSend = { links, memo, withdraw ->
                            curriculumModel.send(assignment.id, links, memo, withdraw)
                        },
                        onDismiss = { openAssignmentId = null },
                    )
                }
                val loaded = timeline as? TimelineState.Loaded
                if (trackSheetOpen && loaded != null && loaded.timeline.trackChoice.required) {
                    TrackChoiceSheet(
                        choice = loaded.timeline.trackChoice,
                        onSubmit = {
                            trackSheetOpen = false
                            onPickTracks(it)
                        },
                        onDismiss = { trackSheetOpen = false },
                    )
                }
                if (showNote) {
                    Text(
                        stringResource(R.string.activity_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ActivityDetailState.Loading -> {
                val loading = stringResource(R.string.loading)
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp)
                        .semantics { contentDescription = loading },
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is ActivityDetailState.Failed -> Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    detail.failure.message(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DearbyOutlineButton(onClick = actions.refresh) {
                    Text(stringResource(R.string.retry))
                }
            }

            ActivityDetailState.NotFound -> Unit
        }
    }
}

@Composable
private fun saveMessageText(
    message: SaveMessage,
    failureText: (ProfileSaveFailure) -> String,
): String = when (message) {
    is SaveMessage.Saved -> stringResource(
        if (message.type == SaveType.Applied) {
            R.string.activity_saved_applied
        } else {
            R.string.activity_save_bookmarked
        },
    )

    SaveMessage.Removed -> stringResource(R.string.activity_removed)

    SaveMessage.ApplicationCancelled -> stringResource(R.string.apply_cancelled)

    is SaveMessage.Failed -> failureText(message.failure)

    is SaveMessage.StageFailed -> stringResource(message.text)
}

private fun applicationDoneText(done: ApplicationDone): Int = when (done) {
    ApplicationDone.Applied -> R.string.apply_done_pending
    ApplicationDone.Confirmed -> R.string.apply_done_confirmed
    ApplicationDone.TracksChanged -> R.string.apply_done_tracks
    ApplicationDone.AnswersChanged -> R.string.apply_done_answers
    ApplicationDone.TeamApplied -> R.string.team_applied
    ApplicationDone.TeamChanged -> R.string.team_apply_changed
}

private class CallToAction(val title: Int, val url: String)

// 모집 중이면 `신청하러 가기`(신청 링크, 없으면 공식 안내), 아니면 `공식 안내 보기`. 열 링크가 없으면 버튼이 없다
private fun callToAction(activity: Activity): CallToAction? {
    if (activity.recruitmentStatus == RecruitmentStatus.Open) {
        (webUrlOrNull(activity.applyUrl) ?: webUrlOrNull(activity.officialUrl))?.let {
            return CallToAction(R.string.activity_apply, it)
        }
    }
    return webUrlOrNull(activity.officialUrl)?.let {
        CallToAction(R.string.activity_official_open, it)
    }
}

// 떠 있는 버튼(웹 고정 CTA): 높이 52 · 모서리 14의 청록 채움, 라이트에서만 청록빛 그림자(DearbyButton)
@Composable
private fun CtaButton(title: Int, onClick: () -> Unit) {
    DearbyButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        size = DearbyButtonSize.Large,
    ) {
        Text(stringResource(title))
    }
}

// 행동 타일의 "캘린더 구독" · "파일로 받기"(같은 계층, 웹 행동 타일 줄의 차례). 파일은 확정되지 않은 방문자가 고른 트랙으로 받는다
private fun calendarTiles(
    files: CalendarFileApi?,
    onOpenCalendar: (() -> Unit)?,
    timeline: TimelineState,
    showMessage: (String) -> Unit,
): List<@Composable (Activity, Modifier) -> Unit> = listOfNotNull(
    onOpenCalendar?.let { open ->
        { _: Activity, modifier: Modifier -> CalendarSubscribeTile(open, modifier) }
    },
    files?.let { api ->
        { activity: Activity, modifier: Modifier ->
            CalendarFileTile(
                activityId = activity.id,
                activityName = activity.name,
                trackIds = (timeline as? TimelineState.Loaded)?.timeline?.trackChoice?.trackIds
                    .orEmpty(),
                api = api,
                showMessage = showMessage,
                modifier = modifier,
            )
        }
    },
)
