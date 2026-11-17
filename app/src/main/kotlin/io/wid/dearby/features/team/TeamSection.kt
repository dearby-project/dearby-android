package io.wid.dearby.features.team

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.JoinMode
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.myactivity.ApprovalStatus
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.team.Team
import io.wid.dearby.entities.team.TeamApplyMode
import io.wid.dearby.entities.team.TeamInvitation
import io.wid.dearby.entities.team.TeamState
import io.wid.dearby.entities.team.TeamStore
import io.wid.dearby.entities.team.teamSizeText
import io.wid.dearby.entities.team.ui.teamFailureText
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.dearbySwitchColors
import io.wid.dearby.shared.ui.rememberNow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 활동 상세의 `팀` 카드(서버 team.md, 계약 02 "## 팀", iOS `TeamSection`과 같은 구성 · 문구): 팀을 받거나 활동 안에서 팀을 꾸리는 활동,
 * 또는 이미 팀에 들었거나 초대를 받았을 때만 보인다.
 * 지원 방식 줄 → 받은 초대 · 내 팀에 온 합류 요청(`답하기`) → 내 팀 줄(누르면 팀 화면) 또는 `팀 만들기` · `팀 찾기` → `초대 받지 않기`
 */
@Composable
fun TeamSection(
    activity: Activity,
    state: TeamState,
    store: TeamStore,
    userId: String?,
    /** 내 참가 기록(확정된 참가자인지 · 개인으로 지원했는지) */
    record: MyActivity?,
    requireSignIn: suspend () -> Boolean,
    showMessage: (String) -> Unit,
    onOpenTeam: () -> Unit,
    onOpenFind: () -> Unit,
    /** 받은 초대 · 합류 요청의 메시지 신고(보낸 뒤 차단도 묻는다). null이면 신고 단추가 없다 */
    onReport: ((TeamInvitation) -> Unit)? = null,
) {
    // 바깥에서 지원하는 활동(수집한 활동)은 팀 설정 없이 지원 전 팀을 꾸린다(서버 team.md "수집한 활동의 팀")
    val external = activity.joinMode == JoinMode.External
    if (!state.visible && !external) return
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val text: (Int, Array<out Any>) -> String = { res, args -> context.getString(res, *args) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var answeringId by rememberSaveable { mutableStateOf<String?>(null) }
    val settings = state.settings
    val formationOpen = settings?.formationOpen == true
    val participant = record?.approvalStatus == ApprovalStatus.Approved
    val canCreate = state.myTeam == null && if (external) {
        activity.recruitmentStatus != RecruitmentStatus.Closed
    } else if (formationOpen) {
        participant
    } else {
        settings?.mode?.acceptsTeams == true && record?.approvalStatus == null &&
            activity.recruitmentStatus != RecruitmentStatus.Closed
    }
    val now by rememberNow()

    DearbyCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(
                stringResource(R.string.team_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    .semantics { heading() },
            )
            (
                if (external) {
                    stringResource(R.string.team_mode_external)
                } else {
                    modeLine(state, seoulToday(now))
                }
                )?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
                )
            }
            state.received.forEach { invitation ->
                InvitationRow(invitation, enabled = !state.working) { answeringId = invitation.id }
                DearbyGroupDivider()
            }
            val team = state.myTeam
            if (team != null) {
                TeamRow(team, leader = state.isLeader(userId), onClick = onOpenTeam)
            } else {
                if (canCreate) {
                    ActionRow(Icons.Outlined.PersonAdd, stringResource(R.string.team_create)) {
                        scope.launch { if (requireSignIn()) creating = true }
                    }
                }
                if (formationOpen && participant) {
                    ActionRow(
                        Icons.Outlined.Search,
                        stringResource(R.string.team_find),
                        onClick = onOpenFind,
                    )
                }
            }
            val optedOut = state.optedOut
            if (formationOpen && participant && optedOut != null) {
                DearbyGroupDivider()
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = optedOut,
                        enabled = !state.working,
                        role = Role.Switch,
                        onValueChange = { on ->
                            scope.launch {
                                run(showMessage, text) { store.setOptedOut(activity.id, on) }
                            }
                        },
                    ).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.team_opt_out),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            stringResource(R.string.team_opt_out_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = optedOut,
                        onCheckedChange = null,
                        enabled = !state.working,
                        colors = dearbySwitchColors(),
                    )
                }
            }
        }
    }

    if (creating) {
        TeamEditSheet(
            title = stringResource(R.string.team_create),
            saveLabel = stringResource(R.string.team_create_save),
            onSave = { name, intro ->
                attempt { store.create(activity.id, name, intro.ifEmpty { null }) }.also {
                    if (it == null) showMessage(text(R.string.team_created, arrayOf(name)))
                }
            },
            onDismiss = { creating = false },
        )
    }
    state.received.firstOrNull { it.id == answeringId }?.let { invitation ->
        TeamAnswerSheet(
            invitation = invitation,
            onAnswer = { accept, reply ->
                attempt {
                    store.answer(activity.id, invitation, accept, reply.ifEmpty { null })
                }.also {
                    if (it == null) {
                        showMessage(
                            when {
                                !accept -> text(R.string.team_declined, emptyArray())

                                invitation.isJoinRequest ->
                                    text(
                                        R.string.team_member_joined,
                                        arrayOf(invitation.sender.displayName),
                                    )

                                else -> text(R.string.team_joined, arrayOf(invitation.team.name))
                            },
                        )
                    }
                }
            },
            onDismiss = { answeringId = null },
            onReport = onReport?.let { report ->
                {
                    // 답하기 시트를 닫고 신고 시트를 연다(두 시트가 겹치지 않게)
                    answeringId = null
                    report(invitation)
                }
            },
        )
    }
}

@Composable
private fun modeLine(state: TeamState, today: java.time.LocalDate): String? {
    val settings = state.settings ?: return null
    val size = teamSizeText(settings.minMembers, settings.maxMembers)?.let { " · $it" }.orEmpty()
    val until = settings.formationPeriod?.to?.date
    return when {
        settings.formationOpen && until != null ->
            stringResource(R.string.team_mode_formation, until.parenthesizedText(today))

        settings.mode == TeamApplyMode.TEAM -> stringResource(R.string.team_mode_team, size)

        settings.mode == TeamApplyMode.EITHER -> stringResource(R.string.team_mode_either, size)

        settings.inActivity -> stringResource(R.string.team_mode_in_activity, size)

        else -> null
    }
}

@Composable
private fun InvitationRow(invitation: TeamInvitation, enabled: Boolean, onAnswer: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(invitationText(invitation), style = MaterialTheme.typography.titleSmall)
        invitation.message?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
            )
        }
        DearbyMintButton(onClick = onAnswer, enabled = enabled) {
            Text(stringResource(R.string.team_answer))
        }
    }
}

@Composable
private fun TeamRow(team: Team, leader: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Groups,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.team_name_line, team.name),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                listOfNotNull(
                    stringResource(R.string.team_member_count, team.members.size),
                    if (team.selfRecorded) null else teamStatusLabel(team.status),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (leader) DearbyBadge(stringResource(R.string.team_leader), kind = DearbyBadgeKind.Mint)
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(
            min = 48.dp,
        ).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** `꾸리는 중` · `지원함` · `활동 중`. 모르면 null */
@Composable
fun teamStatusLabel(status: String?): String? = when (status) {
    "FORMING" -> stringResource(R.string.team_status_forming)
    "APPLIED" -> stringResource(R.string.team_status_applied)
    "ACTIVE" -> stringResource(R.string.team_status_active)
    else -> null
}

/** 팀 요청 하나를 보내고 실패하면 문장 리소스를 돌려준다(되면 null) */
suspend fun attempt(work: suspend () -> Unit): Int? = try {
    work()
    null
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    teamFailureText(e)
}

// 보내고 실패하면 알린다
private suspend fun run(
    showMessage: (String) -> Unit,
    text: (Int, Array<out Any>) -> String,
    work: suspend () -> Unit,
) {
    attempt(work)?.let { showMessage(text(it, emptyArray())) }
}
