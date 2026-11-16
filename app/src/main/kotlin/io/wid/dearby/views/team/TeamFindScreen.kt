package io.wid.dearby.views.team

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.ui.Avatar
import io.wid.dearby.entities.team.TeamState
import io.wid.dearby.entities.team.TeamStore
import io.wid.dearby.features.team.TeamInviteSheet
import io.wid.dearby.features.team.TeamInvitee
import io.wid.dearby.features.team.TeamJoinRequestSheet
import io.wid.dearby.features.team.attempt
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import kotlinx.coroutines.launch

/**
 * 팀 찾기(활동 안 팀 꾸리기 기간, 서버 team.md "팀 찾기 목록", iOS `TeamFindView`와 같은 구성 · 문구): 팀이 없는 참가자(이름 · 한 줄 소개)와
 * 팀 목록. 연락처는 보이지 않는다. 내가 팀장이면 사람 줄에 `초대`, 팀이 없으면 팀 줄에 `합류 요청`
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamFindScreen(
    activityId: String,
    store: TeamStore,
    userId: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val states by store.states.collectAsState()
    val state = states[activityId] ?: TeamState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var refreshing by remember { mutableStateOf(false) }
    var requestingId by rememberSaveable { mutableStateOf<String?>(null) }
    var invitingId by rememberSaveable { mutableStateOf<String?>(null) }
    val show: (String) -> Unit = { text ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }
    LaunchedEffect(activityId) {
        store.loadMine(activityId)
        store.loadFormation(activityId)
    }
    val leader = state.isLeader(userId)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.team_find)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
        snackbarHost = { DearbySnackbarHost(snackbar) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    store.loadFormation(activityId)
                    refreshing = false
                }
            },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = DearbySpacing.gutter, vertical = 8.dp),
            ) {
                val people = state.candidates.filter { it.teamId == null }
                DearbyGroupHeader(stringResource(R.string.team_find_people))
                DearbyGroup {
                    if (people.isEmpty()) EmptyLine(stringResource(R.string.team_find_people_empty))
                    people.forEachIndexed { index, person ->
                        if (index > 0) DearbyGroupDivider()
                        Line(
                            avatar = person.displayName to person.imageUrl,
                            title = person.displayName,
                            detail = person.bio,
                        ) {
                            if (leader && state.myTeam?.isFull == false) {
                                DearbyMintButton(onClick = {
                                    invitingId = person.userId
                                }, enabled = !state.working) {
                                    Text(stringResource(R.string.team_invite_short))
                                }
                            }
                        }
                    }
                }
                DearbyGroupHeader(stringResource(R.string.team_title))
                DearbyGroup {
                    if (state.teams.isEmpty()) {
                        EmptyLine(
                            stringResource(R.string.team_find_teams_empty),
                        )
                    }
                    state.teams.forEachIndexed { index, team ->
                        if (index > 0) DearbyGroupDivider()
                        Line(
                            avatar = null,
                            title = stringResource(R.string.team_name_line, team.name),
                            detail = listOfNotNull(
                                stringResource(R.string.team_member_count, team.members.size),
                                team.intro,
                            ).joinToString(" · "),
                        ) {
                            if (state.myTeam == null && !team.isFull && team.leaderId != null) {
                                DearbyMintButton(onClick = {
                                    requestingId = team.id
                                }, enabled = !state.working) {
                                    Text(stringResource(R.string.team_join_request))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.teams.firstOrNull { it.id == requestingId }?.let { team ->
        TeamJoinRequestSheet(
            team = team,
            onSend = { message ->
                attempt { store.requestJoin(activityId, team, message.ifEmpty { null }) }
                    .also {
                        if (it ==
                            null
                        ) {
                            show(context.getString(R.string.team_join_requested_done, team.name))
                        }
                    }
            },
            onDismiss = { requestingId = null },
        )
    }
    state.candidates.firstOrNull { it.userId == invitingId }?.let { person ->
        TeamInviteSheet(
            people = listOf(
                TeamInvitee(
                    person.userId,
                    person.handle,
                    person.userId,
                    person.displayName,
                    person.imageUrl,
                    person.bio,
                ),
            ),
            note = stringResource(R.string.team_invite_note_one),
            allowsHandle = false,
            onInvite = { invitee, message ->
                attempt {
                    store.invite(
                        activityId,
                        invitee.handle,
                        invitee.userId,
                        message.ifEmpty {
                            null
                        },
                    )
                }
                    .also {
                        if (it ==
                            null
                        ) {
                            show(context.getString(R.string.team_invited_done, invitee.name))
                        }
                    }
            },
            onDismiss = { invitingId = null },
        )
    }
}

@Composable
private fun EmptyLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp),
    )
}

@Composable
private fun Line(
    avatar: Pair<String, String?>?,
    title: String,
    detail: String?,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        avatar?.let { (name, image) ->
            Avatar(
                name,
                size = 40.dp,
                textStyle = MaterialTheme.typography.titleMedium,
                imageUrl = image,
            )
        }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            detail?.takeIf(String::isNotBlank)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
        trailing()
    }
}
