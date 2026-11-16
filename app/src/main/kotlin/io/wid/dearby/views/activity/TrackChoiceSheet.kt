package io.wid.dearby.views.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.TrackChoice
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyButtonSize
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.dearbySheetOutline
import io.wid.dearby.shared.ui.mintFill

/**
 * 트랙 고르기 시트(계약 "트랙을 골라야 일정이 보입니다", 웹 `TrackSheet` · iOS `TrackChoiceSheet`): 일정이 갈리는 구분마다 묶음 하나이고
 * 줄을 누르면 그 항목이 골라진다(고른 줄은 민트 면과 라디오). 모든 구분을 골라야 `일정 보기`가 눌린다. 지원자의 트랙에는 `내 트랙`.
 * 열 때 지금 보고 있는 트랙이 골라져 있다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrackChoiceSheet(
    choice: TrackChoice,
    onSubmit: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    // 구분 id → 고른 항목 id
    val picked = remember(choice) {
        mutableStateMapOf<String, String>().apply {
            choice.groups.forEach { group ->
                group.tracks.firstOrNull { it.id in choice.trackIds }?.let { put(group.id, it.id) }
            }
        }
    }
    val complete = choice.groups.all { picked[it.id] != null }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = dearbySheetOutline(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = DearbySpacing.gutter)
                .navigationBarsPadding(),
        ) {
            Text(
                stringResource(R.string.timeline_choose),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            choice.groups.forEach { group ->
                DearbyGroupHeader(group.name)
                DearbyGroup(Modifier.selectableGroup()) {
                    group.tracks.forEachIndexed { index, track ->
                        if (index > 0) DearbyGroupDivider()
                        val selected = picked[group.id] == track.id
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                .then(if (selected) Modifier.background(mintFill()) else Modifier)
                                .selectable(selected = selected, role = Role.RadioButton) {
                                    picked[group.id] = track.id
                                }
                                .padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                track.name,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            if (choice.myTrackIds?.contains(track.id) == true) {
                                // 고른 줄은 민트 면이라 그 위에서는 선 배지로 둔다
                                DearbyBadge(
                                    stringResource(R.string.timeline_my_track),
                                    kind = if (selected) {
                                        DearbyBadgeKind.Outline
                                    } else {
                                        DearbyBadgeKind.Mint
                                    },
                                )
                            }
                            RadioButton(
                                selected = selected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                    }
                }
            }
            DearbyButton(
                onClick = { onSubmit(choice.groups.mapNotNull { picked[it.id] }) },
                enabled = complete,
                size = DearbyButtonSize.Large,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 16.dp),
            ) { Text(stringResource(R.string.timeline_show_schedule)) }
        }
    }
}
