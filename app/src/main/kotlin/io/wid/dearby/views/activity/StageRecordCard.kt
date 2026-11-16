package io.wid.dearby.views.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.myactivity.MyActivitySchedule
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyMintButton
import java.time.LocalDate

/**
 * 선발 결과 기록(계약 02 "본인 기록", 서버 participation.md "단계 기록", iOS `StageRecordSection`과 같은 구성 · 문구): 지원함에 담은
 * 외부(수집한) 활동에서 결과를 묻는 선발 단계마다 `합격` · `불합격`을 본인이 남긴다(선택지는 종류 `PASSED` · `FAILED`로 찾는다).
 * 남긴 단계에는 `본인이 기록함`(합격 · 불합격이 아닌 선택지면 그 이름도), 고른 단추를 다시 누르면 지운다(대기로 되돌린다)
 */
@Composable
internal fun StageRecordCard(
    schedules: List<MyActivitySchedule>,
    today: LocalDate,
    busy: Boolean,
    onRecord: (scheduleId: String, optionId: String?) -> Unit,
) {
    DearbyCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.stage_record_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            schedules.forEachIndexed { index, schedule ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                StageRow(schedule, today, busy, onRecord)
            }
            Text(
                stringResource(R.string.stage_record_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StageRow(
    schedule: MyActivitySchedule,
    today: LocalDate,
    busy: Boolean,
    onRecord: (scheduleId: String, optionId: String?) -> Unit,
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
            schedule.record?.let { record ->
                val self = stringResource(R.string.self_recorded)
                // 합격 · 불합격이 아닌 선택지(예비 합격 등)는 그 이름을 함께 적는다
                val other = record.kind != "PASSED" && record.kind != "FAILED"
                DearbyBadge(
                    if (other) "${record.label} · $self" else self,
                    kind = DearbyBadgeKind.Mint,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice(R.string.stage_record_passed, "PASSED", schedule, busy, onRecord)
            Choice(R.string.stage_record_failed_choice, "FAILED", schedule, busy, onRecord)
        }
    }
}

@Composable
private fun Choice(
    title: Int,
    kind: String,
    schedule: MyActivitySchedule,
    busy: Boolean,
    onRecord: (scheduleId: String, optionId: String?) -> Unit,
) {
    val option = schedule.statusOptions.firstOrNull { it.kind == kind } ?: return
    val on = schedule.record?.statusOptionId == option.id
    val text = stringResource(title)
    val spoken = "${schedule.title} $text"
    val clearHint = stringResource(R.string.stage_record_clear_hint)
    DearbyMintButton(
        onClick = { onRecord(schedule.id, if (on) null else option.id) },
        enabled = !busy,
        mint = on,
        modifier = Modifier.semantics {
            contentDescription = spoken
            selected = on
            if (on) stateDescription = clearHint
        },
    ) { Text(text) }
}

/**
 * 수료(participation.md "수료", 계약 02 "수료" · 본인 기록 "수료함", iOS와 같은 문구): 선발 결과 묶음과 같은 자리. 수료했으면 날짜와
 * `본인이 기록함` · `주최 측이 표시함`, 본인 기록이면 `수료 기록 지우기`. 아직이고 남길 수 있으면 안내와 `수료로 기록`
 */
@Composable
internal fun CompletionCard(
    view: CompletionView,
    today: LocalDate,
    busy: Boolean,
    onRecord: (Boolean) -> Unit,
) {
    DearbyCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.completion_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            val completion = view.completion
            if (completion != null) {
                Row(
                    Modifier.semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_meta_seal),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        stringResource(
                            R.string.completion_done,
                            completion.date?.parenthesizedText(today).orEmpty(),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    val by = if (completion.selfRecorded) {
                        R.string.self_recorded
                    } else {
                        R.string.completion_by_host
                    }
                    DearbyBadge(
                        stringResource(by),
                        kind = DearbyBadgeKind.Mint,
                    )
                }
                if (view.canRecord && completion.selfRecorded) {
                    DearbyMintButton(onClick = { onRecord(false) }, enabled = !busy, mint = false) {
                        Text(stringResource(R.string.completion_clear))
                    }
                }
            } else {
                Text(
                    stringResource(R.string.completion_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DearbyMintButton(onClick = { onRecord(true) }, enabled = !busy) {
                    Text(stringResource(R.string.completion_record))
                }
            }
        }
    }
}
