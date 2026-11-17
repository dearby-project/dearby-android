package io.wid.dearby.views.team

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.application.ApplicationApi
import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.entities.card.ReceivedCard
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.profile.ui.Avatar
import io.wid.dearby.entities.profile.ui.ContactList
import io.wid.dearby.entities.team.Team
import io.wid.dearby.entities.team.TeamMember
import io.wid.dearby.entities.team.TeamState
import io.wid.dearby.entities.team.TeamStore
import io.wid.dearby.entities.team.teamSizeText
import io.wid.dearby.features.joinactivity.ApplicationMode
import io.wid.dearby.features.joinactivity.ApplicationSheet
import io.wid.dearby.features.joinactivity.ApplicationViewModel
import io.wid.dearby.features.joinactivity.TeamApplyOption
import io.wid.dearby.features.team.TeamEditSheet
import io.wid.dearby.features.team.TeamInviteSheet
import io.wid.dearby.features.team.TeamInvitee
import io.wid.dearby.features.team.TeamRecordSheet
import io.wid.dearby.features.team.attempt
import io.wid.dearby.features.team.teamStatusLabel
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyDropdownMenu
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.dearbyDialogOutline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 팀 화면(서버 team.md "팀", 계약 02 "## 팀", iOS `TeamView`와 같은 구성 · 문구): 이름 · 소개 · 상태 → 팀원(팀장 배지, 누르면 받은 명함이나
 * 공개 프로필, 팀장의 ⋯ `팀장 넘기기` · `내보내기`) → 기다리는 초대(`거두기`) → 팀장의 일(초대하기 · 이름 · 소개 고치기 · 팀으로 지원 ·
 * 팀 지원 취소) → 나가기(팀장은 넘길 팀원을 고르고, 혼자면 해체). 팀이 없어지면(나감 · 해체) 화면을 닫는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamScreen(
    activityId: String,
    store: TeamStore,
    userId: String?,
    activity: Activity?,
    cards: CardApi,
    applications: ApplicationApi,
    /** 수집한 활동의 팀 기록에서 팀장 자신의 내 활동(단계와 지금 값) */
    myActivities: MyActivityApi,
    onOpenReceived: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    /** QR 탭(명함 주고받기) */
    onOpenQr: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val states by store.states.collectAsState()
    val state = states[activityId] ?: TeamState()
    val team = state.myTeam
    val leader = state.isLeader(userId)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val show: (String) -> Unit = { text ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }

    // 성공하면 [success]를, 실패하면 그 문장을 알린다
    fun act(success: String, work: suspend () -> Unit) {
        scope.launch {
            val failure = attempt(work)
            show(failure?.let { context.getString(it) } ?: success)
        }
    }

    var everLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(activityId) {
        store.load(activityId, signedIn = userId != null)
        everLoaded = true
    }
    // 팀이 없어지면(나감 · 해체) 닫는다
    LaunchedEffect(team == null, everLoaded) { if (everLoaded && team == null) onBack() }
    // 받은 명함(팀원을 누르면 받은 명함으로, 지원 전 팀의 초대 후보)
    val received by produceState(emptyList<ReceivedCard>(), userId) {
        value = runCatching { cards.received() }
            .getOrElse { if (it is CancellationException) throw it else emptyList() }
    }

    var editing by rememberSaveable { mutableStateOf(false) }
    var recording by rememberSaveable { mutableStateOf(false) }
    // 팀 기록 시트를 열 때 팀장 자신의 내 활동을 받는다(없으면 null: 아직 담지 않음). 받은 뒤에 시트를 연다
    // (빈 시트를 먼저 열면 내용이 늘어나도 시트 높이가 따라오지 않는다)
    val myRecord by produceState<Pair<Boolean, MyActivity?>>(false to null, recording) {
        if (!recording) return@produceState
        value = false to null
        value = true to runCatching { myActivities.get(activityId) }
            .getOrElse { if (it is CancellationException) throw it else null }
    }
    var inviting by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    var removingId by rememberSaveable { mutableStateOf<String?>(null) }
    var choosingSuccessor by rememberSaveable { mutableStateOf(false) }
    val applyModel = viewModel(key = "team-apply-$activityId") {
        ApplicationViewModel(activityId, applications)
    }
    val applyState by applyModel.state.collectAsState()
    LaunchedEffect(applyState.done) {
        if (applyState.done != null) {
            show(context.getString(R.string.team_applied))
            applyModel.doneShown()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            Column {
                TopAppBar(
                    title = { DearbyScreenTitle(stringResource(R.string.team_title)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    },
                )
                if (state.working) {
                    val label = stringResource(R.string.account_busy)
                    LinearProgressIndicator(
                        Modifier.fillMaxWidth().semantics {
                            contentDescription =
                                label
                        },
                    )
                }
            }
        },
        snackbarHost = { DearbySnackbarHost(snackbar) },
    ) { padding ->
        if (team == null) {
            DearbyEmptyState(
                icon = Icons.Outlined.Groups,
                title = stringResource(R.string.loading),
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = DearbySpacing.gutter, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Head(team)
            DearbyGroupHeader(stringResource(R.string.team_member_count, team.members.size))
            DearbyGroup {
                team.members.forEachIndexed { index, member ->
                    if (index > 0) DearbyGroupDivider()
                    MemberRow(
                        member = member,
                        canManage = leader && team.editable && member.userId != userId,
                        enabled = !state.working,
                        onOpen = {
                            val card = member.receivedCardId ?: received.firstOrNull {
                                it.profile.handle.equals(member.handle, true)
                            }?.id
                            when {
                                card != null -> onOpenReceived(card)
                                member.handle != null -> onOpenProfile(member.handle)
                            }
                        },
                        onMakeLeader = {
                            act(
                                context.getString(R.string.team_leader_changed, member.displayName),
                            ) {
                                store.makeLeader(activityId, member.userId)
                            }
                        },
                        onRemove = { removingId = member.userId },
                    )
                    // 지원 전 팀은 나를 뺀 팀원의 연락처가 실린다(활동 안 · 호스트 팀은 null)
                    if (member.userId != userId && member.contacts != null) {
                        MemberContacts(member, show, onOpenQr)
                    }
                }
            }
            Text(
                stringResource(
                    if (team.preApply) {
                        R.string.team_contact_note_pre
                    } else {
                        R.string.team_contact_note_other
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            // 활동 안 · 호스트 팀은 연락처가 자동으로 공개되지 않아 명함 주고받기를 권한다
            if (!team.preApply) {
                TextButton(onClick = onOpenQr) {
                    Text(stringResource(R.string.team_exchange_cards))
                }
            }
            if (leader && team.invitations.isNotEmpty()) {
                DearbyGroupHeader(stringResource(R.string.team_pending))
                DearbyGroup {
                    team.invitations.forEachIndexed { index, invitation ->
                        if (index > 0) DearbyGroupDivider()
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (invitation.isJoinRequest) {
                                        stringResource(
                                            R.string.team_pending_request,
                                            invitation.sender.displayName,
                                        )
                                    } else {
                                        stringResource(
                                            R.string.team_pending_invite,
                                            invitation.user.displayName,
                                        )
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    invitation.message ?: stringResource(
                                        if (invitation.isJoinRequest) {
                                            R.string.team_waiting_answer
                                        } else {
                                            R.string.team_waiting_accept
                                        },
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                            if (!invitation.isJoinRequest) {
                                DearbyOutlineButton(
                                    onClick = {
                                        act(context.getString(R.string.team_invitation_cancelled)) {
                                            store.cancelInvitation(activityId, invitation)
                                        }
                                    },
                                    enabled = !state.working,
                                ) { Text(stringResource(R.string.team_withdraw)) }
                            }
                        }
                    }
                }
            }
            Actions(
                team = team,
                leader = leader,
                activity = activity,
                enabled = !state.working,
                onInvite = { inviting = true },
                onEdit = { editing = true },
                onRecord = { recording = true },
                onApply = {
                    val target = activity ?: return@Actions
                    applyModel.open(
                        ApplicationMode.Apply,
                        target,
                        null,
                        team = TeamApplyOption(
                            name = team.name,
                            memberCount = team.members.size,
                            minMembers = team.minMembers,
                            maxMembers = team.maxMembers,
                            allowsIndividual = false,
                        ),
                        asTeam = true,
                    )
                },
                onCancelApplication = { confirm = CANCEL },
                onLeave = {
                    when {
                        leader && team.members.size > 1 -> choosingSuccessor = true
                        leader -> confirm = DISBAND
                        else -> confirm = LEAVE
                    }
                },
            )
        }
    }

    if (recording && team != null && myRecord.first) {
        TeamRecordSheet(
            team = team,
            record = myRecord.second,
            loading = false,
            onRecord = { scheduleId, optionId ->
                store.record(
                    activityId,
                    trackIds = myRecord.second?.trackIds,
                    scheduleId = scheduleId,
                    statusOptionId = optionId,
                )
            },
            onDismiss = { recording = false },
        )
    }
    if (editing && team != null) {
        TeamEditSheet(
            title = stringResource(R.string.team_edit),
            saveLabel = stringResource(R.string.apply_save),
            initialName = team.name,
            initialIntro = team.intro.orEmpty(),
            onSave = { name, intro ->
                attempt { store.update(activityId, name, intro.ifEmpty { null }) }
                    .also { if (it == null) show(context.getString(R.string.team_edited)) }
            },
            onDismiss = { editing = false },
        )
    }
    if (inviting && team != null) {
        InviteSheet(
            activityId = activityId,
            state = state,
            team = team,
            store = store,
            received = received,
            onInvited = { show(context.getString(R.string.team_invited_done, it)) },
            onDismiss = { inviting = false },
        )
    }
    if (activity != null && applyState.mode != null) {
        ApplicationSheet(
            activity = activity,
            state = applyState,
            onChooseTrack = applyModel::chooseTrack,
            onText = applyModel::onText,
            onChoice = applyModel::onChoice,
            onRetryQuestions = applyModel::retryQuestions,
            onAsTeam = applyModel::setAsTeam,
            onSubmit = {
                applyModel.submit(activity, onRecord = {}, onTeamApply = { trackIds, answers ->
                    store.apply(activityId, trackIds, answers)
                })
            },
            onDismiss = applyModel::close,
        )
    }
    val removing = team?.members?.firstOrNull { it.userId == removingId }
    if (removing != null) {
        ConfirmDialog(
            title = stringResource(R.string.team_remove_title, removing.displayName),
            message = stringResource(
                if (team?.applied ==
                    true
                ) {
                    R.string.team_remove_message_applied
                } else {
                    R.string.team_remove_message
                },
            ),
            action = stringResource(R.string.team_remove),
            onConfirm = {
                removingId = null
                act(context.getString(R.string.team_removed, removing.displayName)) {
                    store.remove(activityId, removing.userId, leaving = false)
                }
            },
            onDismiss = { removingId = null },
        )
    }
    when (confirm) {
        LEAVE, DISBAND, CANCEL -> {
            val kind = confirm
            ConfirmDialog(
                title = stringResource(
                    when (kind) {
                        LEAVE -> R.string.team_leave_title
                        DISBAND -> R.string.team_disband_title
                        else -> R.string.team_cancel_apply_title
                    },
                ),
                message = stringResource(
                    when {
                        kind == DISBAND -> R.string.team_disband_message
                        kind == CANCEL -> R.string.team_cancel_apply_message
                        team?.applied == true -> R.string.team_leave_message_applied
                        else -> R.string.team_leave_message
                    },
                ),
                action = stringResource(
                    when (kind) {
                        LEAVE -> R.string.team_leave_action
                        DISBAND -> R.string.team_disband_action
                        else -> R.string.team_cancel_apply_action
                    },
                ),
                onConfirm = {
                    confirm = null
                    when (kind) {
                        LEAVE -> act(context.getString(R.string.team_left)) {
                            store.remove(activityId, userId.orEmpty(), leaving = true)
                        }

                        DISBAND -> act(context.getString(R.string.team_disbanded)) {
                            store.disband(activityId)
                        }

                        else -> act(context.getString(R.string.team_application_cancelled)) {
                            store.cancelApplication(activityId)
                        }
                    }
                },
                onDismiss = { confirm = null },
            )
        }
    }
    if (choosingSuccessor && team != null) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { choosingSuccessor = false },
            title = { Text(stringResource(R.string.team_successor_title)) },
            text = {
                Column {
                    team.members.filterNot { it.leader }.forEach { member ->
                        TextButton(onClick = {
                            choosingSuccessor = false
                            act(context.getString(R.string.team_left)) {
                                store.remove(
                                    activityId,
                                    userId.orEmpty(),
                                    leaving = true,
                                    successor = member.userId,
                                )
                            }
                        }) {
                            Text(stringResource(R.string.team_successor_pick, member.displayName))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = {
                    choosingSuccessor = false
                }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private const val LEAVE = "leave"
private const val DISBAND = "disband"
private const val CANCEL = "cancel"

@Composable
private fun Head(team: Team) {
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.team_name_line, team.name),
            style = MaterialTheme.typography.headlineSmall,
        )
        team.intro?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (team.selfRecorded) {
                DearbyBadge(
                    stringResource(R.string.team_origin_collected),
                    kind = DearbyBadgeKind.Outline,
                )
            } else {
                teamStatusLabel(team.status)?.let { DearbyBadge(it, kind = DearbyBadgeKind.Mint) }
            }
            when (team.origin) {
                "IN_ACTIVITY" -> DearbyBadge(
                    stringResource(R.string.team_origin_in_activity),
                    kind = DearbyBadgeKind.Outline,
                )

                "HOST" -> DearbyBadge(
                    stringResource(R.string.team_origin_host),
                    kind = DearbyBadgeKind.Outline,
                )
            }
        }
        Text(
            sizeLine(team),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (team.selfRecorded) {
            Text(
                stringResource(R.string.team_collected_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun sizeLine(team: Team): String {
    val range = teamSizeText(team.minMembers, team.maxMembers)
    return if (range != null) {
        stringResource(R.string.team_size_line, team.members.size, range)
    } else {
        stringResource(R.string.team_member_count, team.members.size)
    }
}

@Composable
private fun MemberRow(
    member: TeamMember,
    canManage: Boolean,
    enabled: Boolean,
    onOpen: () -> Unit,
    onMakeLeader: () -> Unit,
    onRemove: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(
            enabled = member.handle != null,
            role = Role.Button,
            onClick = onOpen,
        )
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(
            member.displayName,
            size = 40.dp,
            textStyle = MaterialTheme.typography.titleMedium,
            imageUrl = member.imageUrl,
        )
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(member.displayName, style = MaterialTheme.typography.titleMedium)
            member.handle?.let {
                Text(
                    "@$it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (member.leader) {
            DearbyBadge(
                stringResource(R.string.team_leader),
                kind = DearbyBadgeKind.Mint,
            )
        }
        if (canManage) {
            Box {
                IconButton(onClick = { menu = true }, enabled = enabled) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = stringResource(
                            R.string.team_member_more,
                            member.displayName,
                        ),
                    )
                }
                DearbyDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.team_make_leader)) },
                        onClick = {
                            menu = false
                            onMakeLeader()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(R.string.team_remove),
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menu = false
                            onRemove()
                        },
                    )
                }
            }
        } else {
            Box(Modifier.padding(end = 12.dp))
        }
    }
}

/**
 * 팀원 줄 아래의 연락처(서버 team.md "팀원의 연락처"): 공개 연락처와 내게 건넨 명함의 연락처. 그 팀원이 아직 명함을 건네지 않았으면
 * 명함 주고받기를 권한다(QR 탭)
 */
@Composable
private fun MemberContacts(
    member: TeamMember,
    showMessage: (String) -> Unit,
    onOpenQr: () -> Unit,
) {
    val contacts = member.contacts.orEmpty()
    Column(Modifier.fillMaxWidth().padding(start = 52.dp, end = 4.dp, bottom = 8.dp)) {
        ContactList(contacts, showMessage)
        if (contacts.isEmpty()) {
            Text(
                stringResource(R.string.team_contacts_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp),
            )
        }
        if (member.receivedCardId == null) {
            Text(
                stringResource(R.string.team_card_missing, member.displayName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 12.dp),
            )
            TextButton(onClick = onOpenQr) {
                Text(stringResource(R.string.team_exchange_cards))
            }
        }
    }
}

@Composable
private fun Actions(
    team: Team,
    leader: Boolean,
    activity: Activity?,
    enabled: Boolean,
    onInvite: () -> Unit,
    onEdit: () -> Unit,
    onRecord: () -> Unit,
    onApply: () -> Unit,
    onCancelApplication: () -> Unit,
    onLeave: () -> Unit,
) {
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 수집한 활동의 팀: 팀장이 팀의 기록(지원함 · 단계 결과)을 남긴다. 마감과 관계없이 언제나
        if (leader && team.selfRecorded) {
            DearbyButton(
                onClick = onRecord,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.team_record_title)) }
        }
        if (leader && team.editable) {
            if (!team.isFull) {
                DearbyOutlineButton(
                    onClick = onInvite,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.team_invite))
                }
            }
            DearbyOutlineButton(
                onClick = onEdit,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.team_edit_action))
            }
        }
        if (leader && team.preApply && team.forming && !team.selfRecorded &&
            activity?.recruitmentStatus == RecruitmentStatus.Open
        ) {
            DearbyButton(
                onClick = onApply,
                enabled = enabled && team.hasValidSize,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.team_apply)) }
            if (!team.hasValidSize) {
                Text(
                    sizeLine(team),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (leader && team.applied) {
            DearbyOutlineButton(
                onClick = onCancelApplication,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.team_cancel_apply_title_short))
            }
        }
        DearbyOutlineButton(
            onClick = onLeave,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                stringResource(
                    if (leader &&
                        team.members.size == 1
                    ) {
                        R.string.team_disband_action
                    } else {
                        R.string.team_leave
                    },
                ),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun InviteSheet(
    activityId: String,
    state: TeamState,
    team: Team,
    store: TeamStore,
    received: List<ReceivedCard>,
    onInvited: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // 활동 안 팀 꾸리기 기간의 활동 안 · 호스트 팀은 팀이 없는 확정된 참가자를, 지원 전 팀은 받은 명함의 사람을 초대한다
    val inActivity = state.settings?.formationOpen == true && !team.preApply
    LaunchedEffect(inActivity) { if (inActivity) store.loadFormation(activityId) }
    val memberHandles = team.members.mapNotNull { it.handle?.lowercase() }.toSet()
    val people = if (inActivity) {
        state.candidates.filter { it.teamId == null }.map {
            TeamInvitee(it.userId, it.handle, it.userId, it.displayName, it.imageUrl, it.bio)
        }
    } else {
        received.filter { it.profile.handle.lowercase() !in memberHandles }.map {
            TeamInvitee(
                it.id,
                it.profile.handle,
                null,
                it.profile.name,
                it.profile.imageUrl,
                "@${it.profile.handle}",
            )
        }
    }
    TeamInviteSheet(
        people = people,
        note = stringResource(
            if (inActivity) {
                R.string.team_invite_note_in_activity
            } else {
                R.string.team_invite_note_pre
            },
        ),
        allowsHandle = !inActivity,
        onInvite = { person, message ->
            attempt {
                store.invite(activityId, person.handle, person.userId, message.ifEmpty { null })
            }
                .also { if (it == null) onInvited(person.name) }
        },
        onDismiss = onDismiss,
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    action: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        modifier = dearbyDialogOutline(),
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(action, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.team_go_back)) }
        },
    )
}
