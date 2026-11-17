package io.wid.dearby.entities.team

import io.wid.dearby.entities.application.ApplicationAnswer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 한 활동의 팀 상태 */
data class TeamState(
    val settings: TeamSettings? = null,
    /** 그 활동에서 내가 든 팀. 없으면 null */
    val myTeam: Team? = null,
    /** 이 활동의 나에게 온 초대(내가 팀장이면 내 팀에 온 합류 요청도) */
    val received: List<TeamInvitation> = emptyList(),
    /** 활동 안 팀 꾸리기: 팀 찾기 목록 · 팀 목록 · 초대 받지 않기 */
    val candidates: List<TeamCandidate> = emptyList(),
    val teams: List<Team> = emptyList(),
    val optedOut: Boolean? = null,
    /** 바꾸는 요청이 가는 중 */
    val working: Boolean = false,
) {
    /** 팀 묶음을 둘지: 팀을 받거나 활동 안에서 꾸리는 활동, 또는 이미 팀에 들었거나 초대를 받았다 */
    val visible: Boolean get() = settings?.usesTeams == true || myTeam != null ||
        received.isNotEmpty()

    fun isLeader(userId: String?): Boolean = userId != null && myTeam?.leaderId == userId
}

/**
 * 활동마다의 팀(서버 team.md): 팀 설정 · 내 팀 · 이 활동의 초대함 · 활동 안 팀 꾸리기(팀 찾기 · 초대 받지 않기).
 * 활동 상세의 `팀` 묶음, 팀 화면, 팀 찾기, 참여 막대가 함께 쓰도록 앱 범위에 둔다(활동 id 열쇠). 바꾸는 요청은 실패하면 예외를 그대로 던지고
 * (화면이 [teamFailureText]로 문장을 고른다) 되면 내 팀을 다시 받는다. 로그아웃하면 [clear]
 */
class TeamStore(private val api: TeamApi) {
    private val _states = MutableStateFlow<Map<String, TeamState>>(emptyMap())
    val states: StateFlow<Map<String, TeamState>> = _states.asStateFlow()

    private var generation = 0

    fun state(activityId: String): TeamState = _states.value[activityId] ?: TeamState()

    private fun set(activityId: String, change: (TeamState) -> TeamState) =
        _states.update { it + (activityId to change(it[activityId] ?: TeamState())) }

    /** 설정(토큰 없이)과, 로그인했으면([signedIn]) 내 팀 · 초대함 · (기간이면) 초대 받지 않기 */
    suspend fun load(activityId: String, signedIn: Boolean) {
        val mine = generation
        val settings = quietly { api.settings(activityId) }
        if (mine != generation) return
        if (settings != null) set(activityId) { it.copy(settings = settings) }
        if (!signedIn) {
            set(activityId) { it.copy(myTeam = null, received = emptyList(), optedOut = null) }
            return
        }
        loadMine(activityId)
        if (settings?.formationOpen == true) {
            val opted = quietly { api.optedOut(activityId) }
            if (mine == generation) set(activityId) { it.copy(optedOut = opted) }
        }
    }

    /** 내 팀과 초대함만 다시 받는다 */
    suspend fun loadMine(activityId: String) {
        val mine = generation
        coroutineScope {
            val team = async { runCatchingNotCancel { api.mine(activityId) } }
            val inbox = async { quietly { api.inbox() } }
            val teamResult = team.await()
            val inboxResult = inbox.await()
            if (mine != generation) return@coroutineScope
            set(activityId) { s ->
                s.copy(
                    myTeam = teamResult.getOrElse { s.myTeam },
                    received = inboxResult?.received?.filter { it.team.activityId == activityId }
                        ?: s.received,
                )
            }
        }
    }

    /** 활동 안 팀 꾸리기의 팀 찾기 목록과 팀 목록 */
    suspend fun loadFormation(activityId: String) {
        val mine = generation
        coroutineScope {
            val people = async { quietly { api.candidates(activityId) } }
            val list = async { quietly { api.teams(activityId) } }
            val peopleResult = people.await()
            val listResult = list.await()
            if (mine != generation) return@coroutineScope
            set(activityId) { s ->
                s.copy(candidates = peopleResult ?: s.candidates, teams = listResult ?: s.teams)
            }
        }
    }

    suspend fun create(activityId: String, name: String, intro: String?) = change(activityId) {
        val team = api.create(activityId, name, intro)
        set(activityId) { it.copy(myTeam = team) }
    }

    suspend fun update(activityId: String, name: String, intro: String?) = change(activityId) {
        val team = state(activityId).myTeam ?: return@change
        val updated = api.update(team.id, name, intro)
        set(activityId) { it.copy(myTeam = updated) }
    }

    suspend fun disband(activityId: String) = change(activityId) {
        val team = state(activityId).myTeam ?: return@change
        api.disband(team.id)
        set(activityId) { it.copy(myTeam = null) }
    }

    suspend fun makeLeader(activityId: String, userId: String) = change(activityId) {
        val team = state(activityId).myTeam ?: return@change
        val updated = api.makeLeader(team.id, userId)
        set(activityId) { it.copy(myTeam = updated) }
    }

    /** 내보내기(팀장) · 나가기([leaving], 팀장이면 [successor]에게 넘기며) */
    suspend fun remove(
        activityId: String,
        userId: String,
        leaving: Boolean,
        successor: String? = null,
    ) = change(activityId) {
        val team = state(activityId).myTeam ?: return@change
        api.removeMember(team.id, userId, successor)
        if (leaving) set(activityId) { it.copy(myTeam = null) } else loadMine(activityId)
    }

    suspend fun invite(activityId: String, handle: String?, userId: String?, message: String?) =
        change(activityId) {
            val team = state(activityId).myTeam ?: return@change
            api.invite(team.id, handle, userId, message)
            loadMine(activityId)
        }

    suspend fun cancelInvitation(activityId: String, invitation: TeamInvitation) =
        change(activityId) {
            api.cancelInvitation(invitation.id)
            loadMine(activityId)
        }

    /** 받은 초대(또는 내 팀에 온 합류 요청)에 답한다 */
    suspend fun answer(
        activityId: String,
        invitation: TeamInvitation,
        accept: Boolean,
        reply: String?,
    ) = change(activityId) {
        api.answer(invitation.id, accept, reply)
        set(activityId) { s ->
            s.copy(received = s.received.filterNot { it.id == invitation.id })
        }
        loadMine(activityId)
    }

    suspend fun requestJoin(activityId: String, team: Team, message: String?) = change(activityId) {
        api.requestJoin(team.id, message)
    }

    suspend fun setOptedOut(activityId: String, on: Boolean) = change(activityId) {
        val now = api.setOptedOut(activityId, on)
        set(activityId) { it.copy(optedOut = now) }
    }

    /** 팀으로 지원(팀장). 다시 부르면 구분 · 답 바꾸기다 */
    suspend fun apply(
        activityId: String,
        trackIds: List<String>,
        answers: List<ApplicationAnswer>?,
    ) = change(activityId) {
        val team = state(activityId).myTeam ?: return@change
        val updated = api.apply(team.id, trackIds, answers)
        set(activityId) { it.copy(myTeam = updated) }
    }

    suspend fun cancelApplication(activityId: String) = change(activityId) {
        val team = state(activityId).myTeam ?: return@change
        val updated = api.cancelApplication(team.id)
        set(activityId) { it.copy(myTeam = updated) }
    }

    /**
     * 수집한 활동의 팀 기록(팀장): [scheduleId]가 없으면 지원함([trackIds]), 있으면 그 단계의 결과([statusOptionId], null이면 지우기).
     * 실패는 그대로 던진다. 가는 중이면(다른 요청) null
     */
    suspend fun record(
        activityId: String,
        trackIds: List<String>? = null,
        scheduleId: String? = null,
        statusOptionId: String? = null,
    ): TeamRecordResult? {
        var result: TeamRecordResult? = null
        change(activityId) {
            val team = state(activityId).myTeam ?: return@change
            result = when {
                scheduleId == null -> api.record(team.id, trackIds)
                statusOptionId == null -> api.clearStage(team.id, scheduleId)
                else -> api.recordStage(team.id, scheduleId, statusOptionId)
            }
        }
        return result
    }

    fun clear() {
        generation++
        _states.value = emptyMap()
    }

    // 바꾸는 요청 하나. 가는 동안 [TeamState.working]이고, 실패는 그대로 던진다
    private suspend fun change(activityId: String, work: suspend () -> Unit) {
        if (state(activityId).working) return
        set(activityId) { it.copy(working = true) }
        try {
            work()
        } finally {
            set(activityId) { it.copy(working = false) }
        }
    }

    private suspend fun <T> quietly(block: suspend () -> T): T? = runCatchingNotCancel {
        block()
    }.getOrNull()

    private suspend fun <T> runCatchingNotCancel(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
