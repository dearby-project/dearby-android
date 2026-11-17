package io.wid.dearby.features.team

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.SchedulePhase
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivitySchedule
import io.wid.dearby.entities.myactivity.SaveType
import io.wid.dearby.entities.team.Team
import io.wid.dearby.entities.team.TeamRecordResult
import io.wid.dearby.entities.team.ui.teamFailureText
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.dearbySheetOutline
import io.wid.dearby.shared.ui.rememberNow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 팀 기록 남기기(서버 team.md "수집한 활동의 팀", 계약 02 "### 수집한 활동의 팀"): 수집한 활동의 팀장이 팀의 기록을 남기면 팀원 모두의
 * 내 활동에 같은 기록이 담긴다. `지원함` → (지원함이면) 결과를 묻는 선발 단계마다 `합격` · `불합격`(고른 것을 다시 누르면 지운다).
 * 단계와 지금 값은 팀장 자신의 내 활동([record])으로 보인다. 남길 수 없어 건너뛴 팀원(`skippedUserIds`)이 있으면 대화상자로 이름을 알린다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamRecordSheet(
    team: Team,
    /** 팀장 자신의 내 활동. 아직 받는 중이면 null([loading]) */
    record: MyActivity?,
    loading: Boolean,
    onRecord: suspend (scheduleId: String?, statusOptionId: String?) -> TeamRecordResult?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mine by remember(record) { mutableStateOf(record) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    // 남긴 결과 한 줄(시트가 알림창을 덮으므로 시트 안에 둔다)
    var notice by remember { mutableStateOf<String?>(null) }
    var skipped by remember { mutableStateOf<List<String>?>(null) }
    val now by rememberNow()
    val today = seoulToday(now)

    fun send(scheduleId: String?, statusOptionId: String?) {
        if (busy) return
        busy = true
        error = null
        notice = null
        scope.launch {
            try {
                val result = onRecord(scheduleId, statusOptionId) ?: return@launch
                mine = result.myActivity
                val names = result.skippedUserIds.map { id ->
                    team.members.firstOrNull { it.userId == id }?.displayName
                        ?: context.getString(R.string.team_record_someone)
                }
                if (names.isEmpty()) {
                    notice = (
                        context.getString(
                            if (scheduleId == null) {
                                R.string.team_record_applied_done
                            } else {
                                R.string.team_record_stage_done
                            },
                            result.appliedUserIds.size,
                        )
                        )
                } else {
                    skipped = names
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = teamFailureText(e)
            } finally {
                busy = false
            }
        }
    }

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
                stringResource(R.string.team_record_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.team_record_note, team.members.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (loading && mine == null) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                return@Column
            }
            val applied = mine?.saveType == SaveType.Applied
            Text(
                stringResource(R.string.team_record_applied_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp).semantics { heading() },
            )
            Text(
                stringResource(
                    if (applied) {
                        R.string.team_record_applied_on
                    } else {
                        R.string.team_record_applied_off
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DearbyButton(
                onClick = { send(null, null) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(
                        if (applied) {
                            R.string.team_record_applied_again
                        } else {
                            R.string.team_record_applied_action
                        },
                    ),
                )
            }
            val stages = mine?.takeIf {
                applied
            }?.resolved?.schedules.orEmpty().filter { schedule ->
                schedule.phase == SchedulePhase.Selection &&
                    schedule.statusOptions.any { it.kind == "PASSED" || it.kind == "FAILED" }
            }
            if (stages.isNotEmpty()) {
                Text(
                    stringResource(R.string.team_record_stage_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                )
                stages.forEachIndexed { index, schedule ->
                    if (index >
                        0
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    StageRow(schedule, today, busy) { optionId -> send(schedule.id, optionId) }
                }
                Text(
                    stringResource(R.string.team_record_stage_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            notice?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            error?.let {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.team_record_close))
            }
        }
    }

    skipped?.let { names ->
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { skipped = null },
            title = {
                Text(stringResource(R.string.team_record_skipped_title, names.joinToString(" · ")))
            },
            text = { Text(stringResource(R.string.team_record_skipped_message)) },
            confirmButton = {
                TextButton(onClick = { skipped = null }) { Text(stringResource(R.string.confirm)) }
            },
        )
    }
}

@Composable
private fun StageRow(
    schedule: MyActivitySchedule,
    today: java.time.LocalDate,
    busy: Boolean,
    onRecord: (optionId: String?) -> Unit,
) {
    val whenText = ActivityLabels.nonEmpty(schedule.dateLabel)
        ?: schedule.from?.let { ActivityLabels.rangeText(it, schedule.to, today) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(schedule.title, style = MaterialTheme.typography.bodyMedium)
                whenText?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            schedule.record?.let {
                DearbyBadge(it.label, kind = DearbyBadgeKind.Mint)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                R.string.stage_record_passed to "PASSED",
                R.string.stage_record_failed_choice to "FAILED",
            ).forEach { (title, kind) ->
                val option = schedule.statusOptions.firstOrNull { it.kind == kind }
                if (option != null) {
                    val on = schedule.record?.statusOptionId == option.id
                    val text = stringResource(title)
                    val spoken = "${schedule.title} $text"
                    DearbyMintButton(
                        onClick = { onRecord(if (on) null else option.id) },
                        enabled = !busy,
                        mint = on,
                        modifier = Modifier.semantics {
                            contentDescription = spoken
                            selected = on
                        },
                    ) { Text(text) }
                }
            }
        }
    }
}
