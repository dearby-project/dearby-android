package io.wid.dearby.views.activity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityTrack
import io.wid.dearby.entities.activity.ActivityTrackGroup
import io.wid.dearby.entities.activity.ui.trackGroupIcon

/**
 * 활동명 아래의 구분 표시와 드롭다운(시안 ③-c~③-e): 청록 15/600 글과 ⌄. 누르면 그 아래로 메뉴가 열리고
 * 묶음마다 아이콘 · 소제목과 라디오, 맨 아래 "선택 안 함"(모든 묶음을 풀고 닫는다)이 있다. 고를 때마다 반영하고
 * 모든 묶음이 골라지면 닫히며 바깥을 눌러도 닫힌다. 메뉴는 바탕보다 한 단계 밝은 면이다(회색 채움을 쓰지 않는다)
 */
@Composable
fun TrackPicker(
    groups: List<ActivityTrackGroup<ActivityTrack>>,
    chosen: List<ActivityTrack?>,
    text: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onChoose: (groupId: String, trackId: String) -> Unit,
    onClear: () -> Unit,
    requester: BringIntoViewRequester,
    modifier: Modifier = Modifier,
) {
    Box(modifier.bringIntoViewRequester(requester)) {
        Row(
            Modifier
                .minimumInteractiveComponentSize()
                .clickable(
                    onClickLabel = stringResource(R.string.activity_tracks_choose),
                    role = Role.DropdownList,
                ) { onExpandedChange(true) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            shape = MaterialTheme.shapes.small,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            groups.forEachIndexed { index, group ->
                if (index > 0) HorizontalDivider()
                // 소제목: 묶음 아이콘(꾸밈) + 이름(시안 `tg gh`)
                Row(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
                        .semantics(mergeDescendants = true) { heading() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        painterResource(trackGroupIcon(group.icon)),
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        group.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                group.tracks.forEach { track ->
                    Choice(track.name, selected = chosen[index]?.id == track.id) {
                        onChoose(group.id, track.id)
                        // 이 묶음까지 모든 묶음이 골라졌으면 닫는다
                        val done = groups.indices.all { it == index || chosen[it] != null }
                        if (done) onExpandedChange(false)
                    }
                }
            }
            HorizontalDivider()
            Choice(
                stringResource(R.string.activity_tracks_none),
                selected = chosen.all { it == null },
            ) {
                onClear()
                onExpandedChange(false)
            }
        }
    }
}

// 라디오 한 줄. 화면 읽기에는 라디오 버튼과 골랐는지로 읽힌다
@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        onClick = onClick,
        leadingIcon = { RadioButton(selected = selected, onClick = null) },
        modifier = Modifier.semantics {
            role = Role.RadioButton
            this.selected = selected
        },
    )
}
