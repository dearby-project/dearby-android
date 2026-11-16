package io.wid.dearby.views.activity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.RelatedActivity
import io.wid.dearby.entities.activity.RelatingActivity
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.widgets.activitylist.ActivityRow

/**
 * 관련 활동(계약 02 "관련 활동", 서버 activity.md "관련 활동", 웹 docs/flows/activity.md와 같은 문구): 이 활동이 고른 관련 활동
 * (회차 하나, 또는 `{시리즈} 시리즈`와 그 지금 회차, 회차가 없으면 "아직 열린 회차가 없어요")과 "이 활동과 이어진 활동"(이 활동 · 이
 * 시리즈를 고른 활동들). 다른 호스트(회원)가 연 줄에는 `회원이 연 활동`, 카드 아래에 한 번 ""회원이 연 활동"은 이 활동의 호스트가
 * 운영하지 않아요". 줄을 누르면 그 활동, 회차가 없는 시리즈는 시리즈 화면으로 간다
 */
@Composable
internal fun RelatedActivitiesCard(
    related: RelatedActivity?,
    relating: List<RelatingActivity>,
    onOpenActivity: (String) -> Unit,
    onOpenProgram: (String) -> Unit,
) {
    if (related == null && relating.isEmpty()) return
    DearbyCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.related_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp).semantics { heading() },
            )
            if (related != null) {
                val series = related.series
                if (related.isSeries && series != null) {
                    Caption(stringResource(R.string.related_series, series.name))
                }
                if (!related.sameHost) MemberBadge()
                val activity = related.activity
                if (activity != null) {
                    RelatedRow(activity, onOpenActivity)
                } else if (series != null) {
                    SeriesRow(series.name) { onOpenProgram(series.id) }
                    Caption(stringResource(R.string.related_no_current))
                }
            }
            if (relating.isNotEmpty()) {
                if (related != null) {
                    HorizontalDivider(
                        Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                Caption(stringResource(R.string.related_relating))
            }
            relating.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(
                        Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                if (!item.sameHost) MemberBadge()
                RelatedRow(item.activity, onOpenActivity)
            }
            // 다른 호스트(회원)가 연 연결이 있으면 카드 아래에 한 번 적는다(웹과 같다)
            if (related?.sameHost == false || relating.any { !it.sameHost }) {
                Caption(stringResource(R.string.related_not_host))
            }
        }
    }
}

@Composable
private fun MemberBadge() {
    DearbyBadge(
        stringResource(R.string.related_by_member),
        kind = DearbyBadgeKind.Outline,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
}

@Composable
private fun Caption(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
}

@Composable
private fun RelatedRow(activity: ActivitySummary, onOpenActivity: (String) -> Unit) {
    ActivityRow(
        activity = activity,
        onClick = { onOpenActivity(activity.id) },
        showDate = true,
        horizontalPadding = 20.dp,
    )
}

@Composable
private fun SeriesRow(name: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
