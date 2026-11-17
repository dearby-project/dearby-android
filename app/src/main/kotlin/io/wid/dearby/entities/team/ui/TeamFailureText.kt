package io.wid.dearby.entities.team.ui

import androidx.annotation.StringRes
import io.wid.dearby.R
import io.wid.dearby.shared.api.ApiException
import java.io.IOException

/** 팀 요청이 실패했을 때의 글(서버 team.md, 웹 entities/team/lib/messages.ts · iOS `TeamText`와 같은 글) */
@StringRes
fun teamFailureText(error: Throwable): Int {
    if (error is IOException) return R.string.failure_network
    if (error !is ApiException) return R.string.team_e_failed
    return when (error.code) {
        "TEAMS_NOT_ACCEPTED" -> R.string.team_e_not_accepted

        "TEAM_LOCKED" -> R.string.team_e_locked

        "ALREADY_IN_TEAM" -> R.string.team_e_already_in_team

        "ALREADY_APPLIED" -> R.string.team_e_already_applied

        "NOT_CONNECTED" -> R.string.team_e_not_connected

        "USER_BLOCKED" -> R.string.team_e_user_blocked

        "TEAM_FULL" -> R.string.team_e_team_full

        "ALREADY_INVITED" -> R.string.team_e_already_invited

        "TOO_MANY_INVITATIONS" -> R.string.team_e_too_many

        "INVITATION_CLOSED" -> R.string.team_e_invitation_closed

        "INVITATION_NOT_FOUND" -> R.string.team_e_invitation_not_found

        "LEADER_MUST_TRANSFER" -> R.string.team_e_leader_must_transfer

        "TEAM_APPLIED" -> R.string.team_e_team_applied

        "NOT_TEAM_LEADER" -> R.string.team_e_not_leader

        "TEAM_SIZE_OUT_OF_RANGE" -> R.string.team_e_size

        "MEMBER_ALREADY_APPLIED" -> R.string.team_e_member_applied

        "RECRUITMENT_NOT_OPEN" -> R.string.team_e_not_open

        "ACTIVITY_STARTED" -> R.string.team_e_started

        "FULL" -> R.string.apply_full

        "TRACK_FULL" -> R.string.apply_track_full

        "TRACK_CHANGE_CLOSED" -> R.string.apply_track_change_closed

        "NOT_PARTICIPANT" -> R.string.team_e_not_participant

        "CANNOT_INVITE" -> R.string.team_e_cannot_invite

        "CANNOT_REQUEST" -> R.string.team_e_cannot_request

        "NO_TEAM_LEADER" -> R.string.team_e_no_leader

        "TEAM_MEMBER_NOT_FOUND" -> R.string.team_e_member_gone

        "TEAM_ONLY" -> R.string.apply_team_only

        "IN_TEAM" -> R.string.apply_in_team

        "TEAM_APPLICATION" -> R.string.apply_team_application

        "ALREADY_REQUESTED" -> R.string.team_e_already_requested

        "APPLICATION_DECIDED" -> R.string.team_e_decided

        "ANSWER_REQUIRED" -> R.string.apply_answer_missing

        "PROFILE_NOT_FOUND" -> R.string.team_e_no_profile

        "NOT_APPLIED" -> R.string.team_e_record_not_applied

        "STAGE_NOT_IN_MY_SCHEDULES" -> R.string.team_e_record_not_mine

        "MY_ACTIVITY_NOT_FOUND" -> R.string.team_e_record_not_applied

        "APP_JOIN_ACTIVITY" -> R.string.team_e_app_join

        "NOT_APP_JOIN" -> R.string.team_e_not_app_join

        else -> when (error.status) {
            400 -> R.string.team_e_input
            429 -> R.string.failure_too_many_requests
            else -> R.string.team_e_failed
        }
    }
}
