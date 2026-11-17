package io.wid.dearby.entities.team

import io.wid.dearby.entities.activity.ActivityRange
import io.wid.dearby.entities.application.ApplicationAnswer
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.profile.Contact
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable

// 팀(서버 team.md, 계약 02 "## 팀"). 연락처를 나눈 회원끼리 지원 전에 팀을 꾸려 팀으로 지원하고, 활동 안 팀 꾸리기 기간에는
// 확정된 참가자끼리 팀을 맺는다. 호스트 화면(팀 나누기 · 팀 승인 · 팀 설정)은 앱에 없다(웹)

/** 지원 방식: `INDIVIDUAL`(개인, 기본) · `TEAM`(팀으로만) · `EITHER`(개인 또는 팀). 모르는 값은 개인으로 읽는다 */
enum class TeamApplyMode {
    INDIVIDUAL,
    TEAM,
    EITHER,
    ;

    /** 지원 전에 팀을 받는다 */
    val acceptsTeams: Boolean get() = this != INDIVIDUAL

    companion object {
        fun of(code: String?): TeamApplyMode = entries.firstOrNull { it.name == code } ?: INDIVIDUAL
    }
}

/** 활동의 팀 설정(`GET /v1/activities/{id}/team-settings`, 토큰 없이) */
@Serializable
data class TeamSettings(
    val applyMode: String? = null,
    val minMembers: Int? = null,
    val maxMembers: Int? = null,
    /** 활동 안 팀 꾸리기를 켰다 */
    val inActivity: Boolean = false,
    /** 활동 안 팀 꾸리기 기간(비운 쪽을 채운 값) */
    val formationPeriod: ActivityRange? = null,
    /** 지금 활동 안 팀 꾸리기 기간이다 */
    val formationOpen: Boolean = false,
) {
    val mode: TeamApplyMode get() = TeamApplyMode.of(applyMode)

    /** 팀 묶음이 쓸 것이 있다(팀을 받거나 활동 안에서 꾸린다) */
    val usesTeams: Boolean get() = mode.acceptsTeams || inActivity
}

/** `2~4명` · `2명부터` · `4명까지`. 둘 다 없으면 null */
fun teamSizeText(min: Int?, max: Int?): String? = when {
    min != null && max != null && min == max -> "${min}명"
    min != null && max != null -> "$min~${max}명"
    min != null -> "${min}명부터"
    max != null -> "${max}명까지"
    else -> null
}

/**
 * 팀원. [contacts] · [receivedCardId]는 지원 전 팀을 그 팀원이 볼 때 나를 뺀 팀원에게만 실린다(서버 team.md "팀원의 연락처", #279):
 * 그 팀원의 공개 연락처와 내게 건넨 명함의 연락처, 그 팀원이 내게 건넨 명함. 실리지 않으면 null
 */
@Serializable
data class TeamMember(
    val userId: String,
    val handle: String? = null,
    val name: String? = null,
    val imageUrl: String? = null,
    val leader: Boolean = false,
    val contacts: List<Contact>? = null,
    val receivedCardId: String? = null,
) {
    val displayName: String get() = name ?: handle ?: "알 수 없는 사람"
}

/** 초대 · 합류 요청에 실리는 사람 */
@Serializable
data class TeamPerson(
    val userId: String,
    val handle: String? = null,
    val name: String? = null,
    val imageUrl: String? = null,
) {
    val displayName: String get() = name ?: handle ?: "알 수 없는 사람"
}

@Serializable
data class TeamSummary(val id: String, val activityId: String, val name: String)

/** 초대(`INVITE`: 팀장이 회원을) · 합류 요청(`JOIN_REQUEST`: 팀이 없는 참가자가 팀에) */
@Serializable
data class TeamInvitation(
    val id: String,
    val kind: String,
    val status: String = "PENDING",
    val team: TeamSummary,
    /** 팀원이 될 사람 */
    val user: TeamPerson,
    val sender: TeamPerson,
    val message: String? = null,
    val reply: String? = null,
) {
    val isJoinRequest: Boolean get() = kind == "JOIN_REQUEST"
}

/** 팀 하나. [origin]은 `PRE_APPLY` · `IN_ACTIVITY` · `HOST`, [status]는 `FORMING` · `APPLIED` · `ACTIVE` */
@Serializable
data class Team(
    val id: String,
    val activityId: String,
    val name: String,
    val intro: String? = null,
    val origin: String? = null,
    val status: String? = null,
    val leaderId: String? = null,
    val members: List<TeamMember> = emptyList(),
    /** 기다리는 초대 · 합류 요청(팀원에게만 실린다) */
    val invitations: List<TeamInvitation> = emptyList(),
    val minMembers: Int? = null,
    val maxMembers: Int? = null,
    /** 지금 팀원이 팀을 고칠 수 있다(모집 마감 전 · 활동 안 팀 꾸리기 기간) */
    val editable: Boolean = false,
    /**
     * 바깥에서 지원하는 활동(수집한 활동)의 팀이다(서버 team.md "수집한 활동의 팀", #283). 앱으로 지원하지 않고 팀장이 팀의 기록
     * (지원함 · 단계 결과)을 남기면 팀원 모두의 내 활동에 같은 기록이 담긴다. [status]는 늘 `FORMING`이다
     */
    val selfRecorded: Boolean = false,
) {
    val preApply: Boolean get() = origin == "PRE_APPLY"
    val forming: Boolean get() = status == "FORMING"
    val applied: Boolean get() = status == "APPLIED"
    val isFull: Boolean get() = maxMembers?.let { members.size >= it } ?: false

    /** 지원할 수 있는 인원인가(최소 이상 최대 이하) */
    val hasValidSize: Boolean
        get() = (minMembers?.let { members.size >= it } ?: true) &&
            (maxMembers?.let { members.size <= it } ?: true)
}

@Serializable
private data class TeamList(val items: List<Team> = emptyList())

/**
 * 팀 기록 결과(`PUT /v1/teams/{id}/record` · `…/stage-records`): [myActivity]는 팀장 자신의 내 활동, [appliedUserIds]는 남긴 사람,
 * [skippedUserIds]는 남길 수 없어 건너뛴 팀원(지원함이 아님 · 그 단계가 그 사람의 구분에 없음 · 내 활동에서 뺌)
 */
@Serializable
data class TeamRecordResult(
    val myActivity: MyActivity,
    val appliedUserIds: List<String> = emptyList(),
    val skippedUserIds: List<String> = emptyList(),
)

@Serializable
private data class TeamRecordBody(val trackIds: List<String>? = null)

@Serializable
private data class TeamStageBody(val scheduleId: String, val statusOptionId: String)

@Serializable
data class TeamInbox(
    val received: List<TeamInvitation> = emptyList(),
    val sent: List<TeamInvitation> = emptyList(),
)

/** 팀 찾기 목록의 사람(`GET /v1/activities/{id}/team-candidates`). 아직 팀이 없으면 [teamId]가 null */
@Serializable
data class TeamCandidate(
    val userId: String,
    val handle: String? = null,
    val name: String? = null,
    val imageUrl: String? = null,
    val bio: String? = null,
    val teamId: String? = null,
    val teamName: String? = null,
) {
    val displayName: String get() = name ?: handle ?: "알 수 없는 사람"
}

@Serializable
private data class CandidateList(val items: List<TeamCandidate> = emptyList())

@Serializable
private data class OptOut(val optedOut: Boolean = false)

@Serializable
private data class TeamBody(val name: String, val intro: String? = null)

@Serializable
private data class InviteBody(
    val handle: String? = null,
    val userId: String? = null,
    val message: String? = null,
)

@Serializable
private data class AnswerBody(val status: String, val reply: String? = null)

@Serializable
private data class MessageBody(val message: String? = null)

@Serializable
private data class LeaderBody(val userId: String)

@Serializable
private data class TeamApplyBody(
    val trackIds: List<String>,
    val answers: List<ApplicationAnswer>? = null,
)

/** 서버 team.md의 팀 API(호스트 일은 뺐다) */
class TeamApi(private val api: ApiClient) {
    suspend fun settings(activityId: String): TeamSettings {
        require(isUuid(activityId))
        return api.get("/v1/activities/$activityId/team-settings", authenticated = false)
    }

    /** 그 활동에서 내가 든 팀. 없으면(404) null */
    suspend fun mine(activityId: String): Team? {
        require(isUuid(activityId))
        return try {
            api.get("/v1/my-teams/$activityId")
        } catch (e: ApiException) {
            if (e.status == 404) null else throw e
        }
    }

    suspend fun inbox(): TeamInbox = api.get("/v1/team-invitations/me")

    suspend fun teams(activityId: String): List<Team> {
        require(isUuid(activityId))
        return api.get<TeamList>("/v1/activities/$activityId/teams").items
    }

    suspend fun candidates(activityId: String): List<TeamCandidate> {
        require(isUuid(activityId))
        return api.get<CandidateList>("/v1/activities/$activityId/team-candidates").items
    }

    suspend fun optedOut(activityId: String): Boolean {
        require(isUuid(activityId))
        return api.get<OptOut>("/v1/team-opt-outs/$activityId").optedOut
    }

    suspend fun setOptedOut(activityId: String, on: Boolean): Boolean {
        require(isUuid(activityId))
        return api.decode<OptOut>(
            api.send(if (on) "PUT" else "DELETE", "/v1/team-opt-outs/$activityId"),
        ).optedOut
    }

    suspend fun create(activityId: String, name: String, intro: String?): Team {
        require(isUuid(activityId))
        return api.post("/v1/activities/$activityId/teams", TeamBody(name, intro))
    }

    suspend fun update(teamId: String, name: String, intro: String?): Team =
        api.put("/v1/teams/${id(teamId)}", TeamBody(name, intro))

    suspend fun disband(teamId: String) = api.delete("/v1/teams/${id(teamId)}")

    suspend fun makeLeader(teamId: String, userId: String): Team =
        api.put("/v1/teams/${id(teamId)}/leader", LeaderBody(userId))

    /** 내보내기(팀장) · 나가기(본인, 팀장이면 [successor]에게 넘기며) */
    suspend fun removeMember(teamId: String, userId: String, successor: String?) {
        api.send(
            "DELETE",
            "/v1/teams/${id(teamId)}/members/${id(userId)}",
            query = successor?.let { mapOf("successor" to it) }.orEmpty(),
        )
    }

    suspend fun invite(teamId: String, handle: String?, userId: String?, message: String?) {
        api.post<InviteBody, TeamInvitation>(
            "/v1/teams/${id(teamId)}/invitations",
            InviteBody(
                handle = if (userId ==
                    null
                ) {
                    handle
                } else {
                    null
                },
                userId = userId,
                message = message,
            ),
        )
    }

    suspend fun cancelInvitation(invitationId: String) =
        api.delete("/v1/team-invitations/${id(invitationId)}")

    suspend fun answer(invitationId: String, accept: Boolean, reply: String?) {
        api.put<AnswerBody, TeamInvitation>(
            "/v1/team-invitations/${id(invitationId)}",
            AnswerBody(if (accept) "ACCEPTED" else "DECLINED", reply),
        )
    }

    suspend fun requestJoin(teamId: String, message: String?) {
        api.post<MessageBody, TeamInvitation>(
            "/v1/teams/${id(teamId)}/join-requests",
            MessageBody(message),
        )
    }

    /** 팀으로 지원(팀장). 다시 부르면 구분 · 답 바꾸기다 */
    suspend fun apply(
        teamId: String,
        trackIds: List<String>,
        answers: List<ApplicationAnswer>?,
    ): Team = api.post("/v1/teams/${id(teamId)}/application", TeamApplyBody(trackIds, answers))

    suspend fun cancelApplication(teamId: String): Team =
        api.decode(api.send("DELETE", "/v1/teams/${id(teamId)}/application"))

    /** 수집한 활동의 팀: 팀장과 지금 팀원 모두의 기록을 지원함으로(팀장) */
    suspend fun record(teamId: String, trackIds: List<String>?): TeamRecordResult =
        api.put("/v1/teams/${id(teamId)}/record", TeamRecordBody(trackIds))

    /** 수집한 활동의 팀: 선발 단계의 결과를 팀원 모두에게 남긴다(팀장) */
    suspend fun recordStage(teamId: String, scheduleId: String, statusOptionId: String) =
        api.put<TeamStageBody, TeamRecordResult>(
            "/v1/teams/${id(teamId)}/stage-records",
            TeamStageBody(id(scheduleId), id(statusOptionId)),
        )

    /** 수집한 활동의 팀: 선발 단계의 결과를 팀원 모두에게서 지운다(대기로, 팀장) */
    suspend fun clearStage(teamId: String, scheduleId: String): TeamRecordResult = api.decode(
        api.send(
            "DELETE",
            "/v1/teams/${id(teamId)}/stage-records",
            query = mapOf("scheduleId" to id(scheduleId)),
        ),
    )

    // 서버가 준 id만 경로에 넣는다(경로 조각에 `/` 등이 들어가지 않게 글자를 본다)
    private fun id(value: String): String {
        require(PathId.matches(value))
        return value
    }

    private companion object {
        val PathId = Regex("[A-Za-z0-9-]{1,64}")
    }
}
