package io.wid.dearby.views.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.DayGroup
import io.wid.dearby.entities.activity.PastActivityLabels
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.program.ActivityCounts
import io.wid.dearby.shared.lib.PagedFeed
import io.wid.dearby.shared.ui.DearbyListCard
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.widgets.activitylist.ActivityDayHeader
import io.wid.dearby.widgets.activitylist.ActivityRow
import io.wid.dearby.widgets.activitylist.ActivityRowPlaceholder
import io.wid.dearby.widgets.activitylist.ActivityRowStyle
import io.wid.dearby.widgets.loadstate.LoadFailureRow
import io.wid.dearby.widgets.loadstate.MoreFooter
import java.time.LocalDate

private const val PLACEHOLDER_ROWS = 3

/**
 * 프로그램의 활동 세 묶음(시안 ⑤ ⑥): 모집 중 → 모집 예정 → 지난 활동. 서버가 이 순서로 이어 주므로 순서는 그대로 두고
 * 항목의 `recruitmentStatus`로 나눈다(모르는 상태는 지난 활동에 둬서 개수 줄과 어긋나 사라지는 활동이 없게 한다).
 * 날짜 소제목은 모집 중은 마감일, 모집 예정은 시작일, 지난 활동은 서버가 정한 기준일이다. 빈 묶음은 그리지 않는다
 */
@Composable
fun ProgramActivityGroups(
    state: PagedFeed.State<ActivitySummary>,
    counts: ActivityCounts?,
    today: LocalDate,
    onOpenActivity: (String) -> Unit,
    onRetry: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (state.phase) {
            PagedFeed.Phase.Loading -> DearbyListCard(stringResource(firstGroupTitle(counts))) {
                repeat(PLACEHOLDER_ROWS) {
                    ActivityRowPlaceholder(
                        announcesLoading = it == 0,
                        horizontalPadding = DearbySpacing.cardInset,
                    )
                }
            }

            PagedFeed.Phase.Failed -> DearbyListCard(stringResource(firstGroupTitle(counts))) {
                LoadFailureRow(state.error, R.string.program_activities_load_failed, onRetry)
            }

            PagedFeed.Phase.Loaded -> {
                val open = state.items.filter { it.recruitmentStatus == RecruitmentStatus.Open }
                val upcoming =
                    state.items.filter { it.recruitmentStatus == RecruitmentStatus.Upcoming }
                val past = state.items.filter {
                    it.recruitmentStatus != RecruitmentStatus.Open &&
                        it.recruitmentStatus != RecruitmentStatus.Upcoming
                }
                val recruiting = ActivityRowStyle.Recruiting
                Group(
                    R.string.program_group_open,
                    ActivityLabels.groupByDay(open, RecruitmentStatus.Open),
                    recruiting,
                    today,
                    onOpenActivity,
                )
                Group(
                    R.string.program_group_upcoming,
                    ActivityLabels.groupByDay(upcoming, RecruitmentStatus.Upcoming),
                    recruiting,
                    today,
                    onOpenActivity,
                )
                Group(
                    R.string.program_group_past,
                    PastActivityLabels.groupByDay(past),
                    ActivityRowStyle.Past(today),
                    today,
                    onOpenActivity,
                )
                MoreFooter(state, R.string.more_activities, onMore)
            }
        }
    }
}

// 받는 동안 · 실패했을 때 자리를 잡는 카드의 제목: 개수가 있는 첫 묶음(개수 줄을 모르면 모집 중)
private fun firstGroupTitle(counts: ActivityCounts?): Int = when {
    counts == null || counts.open > 0 -> R.string.program_group_open
    counts.upcoming > 0 -> R.string.program_group_upcoming
    else -> R.string.program_group_past
}

// 묶음 하나: 카드 제목 + 날짜 소제목마다 행. 비었으면 그리지 않는다
@Composable
private fun Group(
    title: Int,
    days: List<DayGroup>,
    style: ActivityRowStyle,
    today: LocalDate,
    onOpenActivity: (String) -> Unit,
) {
    if (days.isEmpty()) return
    DearbyListCard(stringResource(title)) {
        days.forEach { group ->
            group.day?.let {
                ActivityDayHeader(it, today, horizontalPadding = DearbySpacing.cardInset)
            }
            group.items.forEachIndexed { index, activity ->
                if (index > 0) {
                    HorizontalDivider(
                        Modifier.padding(start = DearbySpacing.cardInset + 76.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                ActivityRow(
                    activity,
                    onClick = { onOpenActivity(activity.id) },
                    style = style,
                    horizontalPadding = DearbySpacing.cardInset,
                )
            }
        }
    }
}
