package io.wid.dearby.views.activity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivityPlace
import io.wid.dearby.entities.activity.PlaceGroup
import io.wid.dearby.entities.activity.SchedulePlaces
import io.wid.dearby.entities.activity.ScheduleSheetTarget
import io.wid.dearby.entities.activity.mapTarget
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.PlaceMapBlock
import io.wid.dearby.shared.ui.dearbySheetOutline

/**
 * 일정 상세 시트(계약 02 "장소와 온라인"): 제목 · 날짜와 시각 · 그 일정의 장소(이름 · 주소) · 지도(좌표가 있으면 핀 하나) · `지도 앱에서 열기`.
 * 온라인 일정은 장소 대신 `온라인`이고, 접속 링크는 일정 카드가 이미 보여 주는 조건 그대로일 때만 한 줄로 보인다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleDetailSheet(
    target: ScheduleSheetTarget,
    onOpenLink: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        modifier = dearbySheetOutline(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = DearbySpacing.gutter).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                target.title,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            target.whenText?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (target.place != null) {
                PlaceBlock(target.place)
            }
            if (target.online) {
                Text(
                    stringResource(R.string.schedule_place_online),
                    style = MaterialTheme.typography.bodyMedium,
                )
                target.linkUrl?.let { url ->
                    Text(
                        stringResource(R.string.timeline_online_link, target.title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                            .clickable(role = Role.Button) { onOpenLink(url) }
                            .padding(vertical = 12.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * 장소 시트: 목록에서 고른 장소의 이름 · 주소 · 지도 · `지도 앱에서 열기`와 그 장소에서 열리는 일정 목록(제목 · 날짜 · 시각 줄)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaceDetailSheet(group: PlaceGroup, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        modifier = dearbySheetOutline(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = DearbySpacing.gutter).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                placeTitle(group.place),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            PlaceBlock(group.place, withName = false)
            Text(
                stringResource(R.string.schedule_place_list_title),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 6.dp).semantics { heading() },
            )
            group.entries.forEach { entry ->
                Column(
                    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(entry.title, style = MaterialTheme.typography.bodyMedium)
                    entry.whenText?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** 장소의 제목 글: 이름, 없으면 짧은 꼴, 없으면 주소 */
internal fun placeTitle(place: ActivityPlace): String = SchedulePlaces.shortName(place).orEmpty()

// 장소 이름 · 주소 글과 지도(좌표가 있을 때). 시트 제목이 이미 이름이면 [withName]을 끈다
@Composable
private fun PlaceBlock(place: ActivityPlace, withName: Boolean = true) {
    val title = placeTitle(place)
    val address = ActivityLabels.nonEmpty(place.address)?.takeIf { it != title }
    if ((withName && title.isNotEmpty()) || address != null) {
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            if (withName && title.isNotEmpty()) {
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            if (address != null) {
                Text(
                    address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    place.mapTarget()?.let { PlaceMapBlock(it) }
}
