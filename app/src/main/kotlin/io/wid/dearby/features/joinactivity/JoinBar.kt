package io.wid.dearby.features.joinactivity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.JoinMode
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.activity.TRACK_MODE_APPLY
import io.wid.dearby.entities.application.MyApplication
import io.wid.dearby.entities.myactivity.ApprovalStatus
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.team.Team
import io.wid.dearby.entities.team.TeamApplyMode
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyButtonSize
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.dearbySheetOutline

/** 앱에서 신청받는 활동인가(`INSTANT` · `APPROVAL`). 바깥 신청 버튼 대신 참여 막대를 둔다 */
fun Activity.joinsInApp(): Boolean = joinMode == JoinMode.Instant || joinMode == JoinMode.Approval

/** 지원할 때 고르는 트랙이 있는가 */
fun Activity.hasApplyTracks(): Boolean =
    trackGroups.any { it.mode == TRACK_MODE_APPLY && it.tracks.isNotEmpty() }

/**
 * 참여 막대(웹 docs/flows/hosting.md "회차 상세와 참여"의 표와 같은 상태 · 문구): 신청 전이면 모집 중에 `참여하기`(바로 참여) ·
 * `참여 신청`(개설자 승인), 아니면 누를 수 없는 `모집 예정` · `모집 마감`. 신청 뒤에는 상태 글(승인 대기 중 · 참여 확정 · 참여하지 못했어요)과
 * 고른 트랙, 취소 · 다시 신청, 아래 줄에 `지원서` · `트랙 바꾸기`(모집 중이고 지원할 때 고르는 트랙이 있을 때)
 */
@Composable
fun ColumnScope.JoinBar(
    activity: Activity,
    record: MyActivity?,
    busy: Boolean,
    hasQuestions: Boolean,
    onApply: () -> Unit,
    onChangeTracks: () -> Unit,
    onOpenMine: () -> Unit,
    onCancel: () -> Unit,
    /** 지원 방식(서버 team.md). 팀으로만 받으면 팀이 없을 때 `팀 만들기`, 팀장이면 `팀으로 지원` */
    teamMode: TeamApplyMode = TeamApplyMode.INDIVIDUAL,
    myTeam: Team? = null,
    isLeader: Boolean = false,
    onCreateTeam: () -> Unit = {},
) {
    val open = activity.recruitmentStatus == RecruitmentStatus.Open
    val status = record?.approvalStatus?.takeIf { it != ApprovalStatus.Unknown }
    val leadingTeam = myTeam?.takeIf { isLeader && it.preApply }
    if (status == null) {
        // 지원 전 팀의 팀원은 개인으로 지원할 수 없다(서버 409 `IN_TEAM`). 팀장이 지원한다
        val memberOnly =
            myTeam != null && leadingTeam == null && teamMode.acceptsTeams && myTeam.preApply
        val createTeam = !memberOnly && teamMode == TeamApplyMode.TEAM && leadingTeam == null
        DearbyButton(
            onClick = if (createTeam) onCreateTeam else onApply,
            enabled = open && !busy && !memberOnly,
            modifier = Modifier.fillMaxWidth(),
            size = DearbyButtonSize.Large,
        ) {
            Text(
                stringResource(
                    when {
                        open && memberOnly -> R.string.team_leader_applies

                        open && createTeam -> R.string.team_create

                        open && teamMode == TeamApplyMode.TEAM -> R.string.team_apply

                        open -> joinLabel(activity.joinMode == JoinMode.Instant)

                        activity.recruitmentStatus == RecruitmentStatus.Upcoming ->
                            R.string.apply_upcoming

                        else -> R.string.apply_closed
                    },
                ),
            )
        }
        return
    }
    val trackNames = activity.trackGroups.flatMap { it.tracks }
        .filter { it.id in record.trackIds }.joinToString(" · ") { it.name }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            Modifier.weight(1f).semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
            },
        ) {
            Text(
                stringResource(
                    when (status) {
                        ApprovalStatus.Pending -> R.string.apply_status_pending
                        ApprovalStatus.Approved -> R.string.apply_status_approved
                        else -> R.string.apply_status_rejected
                    },
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            if (trackNames.isNotEmpty()) {
                Text(
                    trackNames,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        when {
            status == ApprovalStatus.Rejected &&
                open && activity.joinMode == JoinMode.Approval ->
                DearbyButton(onClick = onApply, enabled = !busy) {
                    Text(stringResource(R.string.apply_again))
                }

            status != ApprovalStatus.Rejected -> DearbyOutlineButton(
                onClick = onCancel,
                enabled = !busy,
            ) {
                Text(
                    stringResource(
                        if (status ==
                            ApprovalStatus.Approved
                        ) {
                            R.string.apply_cancel_approved
                        } else {
                            R.string.apply_cancel
                        },
                    ),
                    color = MaterialTheme.colorScheme.error,
                )
            }

            else -> Unit
        }
    }
    // 팀으로 낸 신청의 트랙 · 답은 팀장만 바꾼다(팀 지원을 다시 보낸다)
    val canChangeOwn = record.teamId == null || leadingTeam != null
    val canChangeTracks = open && status != ApprovalStatus.Rejected && activity.hasApplyTracks() &&
        canChangeOwn
    if (hasQuestions || canChangeTracks) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (hasQuestions) {
                TextButton(onClick = onOpenMine, enabled = !busy) {
                    Text(stringResource(R.string.apply_my_form))
                }
            }
            if (canChangeTracks) {
                TextButton(onClick = onChangeTracks, enabled = !busy) {
                    Text(stringResource(R.string.apply_change_tracks))
                }
            }
        }
    }
}

/**
 * 내 지원서(`GET /v1/my-applications/{id}`): 질문과 낸 답 줄(답하지 않은 질문은 없다). 대기 중이고 모집 중이면 `답 고치기`
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyApplicationSheet(
    mine: MyApplication?,
    failed: Boolean,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = dearbySheetOutline(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = DearbySpacing.gutter, end = DearbySpacing.gutter, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.apply_my_form_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            when {
                mine != null -> {
                    if (mine.answers.isEmpty()) {
                        Text(
                            stringResource(R.string.apply_my_form_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    mine.answers.forEachIndexed { index, answer ->
                        if (index > 0) HorizontalDivider()
                        Column(
                            Modifier.semantics(mergeDescendants = true) {},
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                answer.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                answer.text?.takeIf(String::isNotBlank)
                                    ?: answer.choices.joinToString(", "),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                    if (canEdit) {
                        DearbyOutlineButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.apply_edit_answers))
                        }
                    }
                }

                failed -> Text(
                    stringResource(R.string.apply_my_form_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )

                else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}
