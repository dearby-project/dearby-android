package io.wid.dearby.views.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.ActivityChoices
import io.wid.dearby.entities.activity.ActivityChoices.Field
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivitySchedule
import io.wid.dearby.entities.activity.SchedulePhase
import io.wid.dearby.entities.activity.ui.trackGroupIcon
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.shared.lib.displayHost
import io.wid.dearby.shared.lib.webUrlOrNull
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.TealFill
import java.time.LocalDate

private data class Point(val id: String, val title: String, val whenText: String?)

/**
 * 활동 상세 응답이 오면 머리 아래에 붙는 묶음들(시안 ③ ④): 일정 → 자격 → 장소 → 주최 → 구분 → 참여비 · 혜택.
 * 서버에 칸이 없는 소개 글은 그리지 않는다. 값이 없는 묶음은 통째로 그리지 않는다.
 * 구분은 묶음과 항목 이름을 나열만 하고, 항목이 덮어쓰는 칸(장소 · 자격 · 참여비 · 혜택 · 활동 기간 · 대신당하는 기본 일정)은
 * 값 대신 `〈묶음〉을 선택하면 볼 수 있어요`를 보인다(서버 표시 규칙, [ActivityChoices]). 덮어쓰기가 없는 칸은 기본값 그대로다.
 * 고르기 · 해석 · 지도 · 캘린더 · 겹침 확인은 활동 상세의 구분 이슈가 더한다
 */
@Composable
fun ActivityDetailSections(
    activity: Activity,
    today: LocalDate,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScheduleSection(activity, today)
        EligibilitySection(activity)
        PlaceSection(activity)
        HostSection(activity, onOpenLink)
        TrackGroupsSection(activity)
        CostSection(activity)
    }
}

// 섹션 카드: 제목(15/600) 아래에 내용
@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    DearbyCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

// 고르기 전의 안내 한 줄. 누를 수 없으므로 링크처럼 보이지 않게 보조색 글이다
@Composable
private fun PendingText(names: List<String>, what: String = "볼 수 있어요") {
    Text(
        ActivityChoices.chooseText(names, what),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// 일정

/**
 * 선발 과정: 모집 기간 점 → 선발 일정. 활동 일정: 활동 기간 점 → 활동 일정(서버 순서 그대로).
 * 항목이 대신하는 기본 일정과 항목이 활동 기간을 덮어쓰면 날짜 대신 어떤 묶음을 골라야 보이는지 안내하고,
 * 더하는 일정을 가진 항목이 있으면 카드 아래에 안내를 단다(기본 일정이 없으면 일정을 볼 수 있다는, 있으면 더 있다는 안내)
 */
@Composable
private fun ScheduleSection(activity: Activity, today: LocalDate) {
    val recruitment = ActivityLabels.recruitmentPoint(activity.recruitment, today)
        ?.let { (title, text) -> listOf(Point("recruitment", title, text)) }
        .orEmpty()
    val selection = recruitment + activity.schedules
        .filter { it.phase == SchedulePhase.Selection }.map { schedulePoint(activity, it, today) }
    val activityPoints = periodPoint(activity, today) + activity.schedules
        .filter { it.phase != SchedulePhase.Selection }.map { schedulePoint(activity, it, today) }
    val adding = ActivityChoices.groupsAdding(activity)
    if (selection.isEmpty() && activityPoints.isEmpty() && adding.isEmpty()) return
    SectionCard(stringResource(R.string.activity_section_schedule)) {
        PointGroup(stringResource(R.string.activity_schedule_selection), selection)
        PointGroup(stringResource(R.string.activity_schedule_activity), activityPoints)
        if (adding.isNotEmpty()) {
            PendingText(
                adding,
                if (activity.schedules.isEmpty()) "일정을 볼 수 있어요" else "더 볼 수 있는 일정이 있어요",
            )
        }
    }
}

private fun periodPoint(activity: Activity, today: LocalDate): List<Point> {
    val pending = ActivityChoices.groupsChanging(activity, Field.Period)
    val whenText = if (pending.isNotEmpty()) {
        ActivityChoices.chooseText(pending)
    } else {
        ActivityLabels.headPeriod(activity.period, today)
    } ?: return emptyList()
    return listOf(Point("period", "활동 기간", whenText))
}

private fun schedulePoint(
    activity: Activity,
    schedule: ActivitySchedule,
    today: LocalDate,
): Point {
    val replacing = ActivityChoices.groupsReplacing(activity, schedule.id)
    return Point(
        schedule.id,
        schedule.title,
        if (replacing.isEmpty()) {
            ActivityLabels.scheduleWhen(schedule, today)
        } else {
            ActivityChoices.chooseText(replacing, "볼 수 있는 일정이에요")
        },
    )
}

@Composable
private fun PointGroup(title: String, points: List<Point>) {
    if (points.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        points.forEach { point ->
            Row(
                Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.padding(top = 8.dp)) {
                    // 점은 꾸밈이라 화면 읽기에는 없다
                    Box(
                        Modifier.size(7.dp).background(TealFill, CircleShape),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(point.title, style = MaterialTheme.typography.bodyLarge)
                    point.whenText?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// 자격 · 장소

@Composable
private fun EligibilitySection(activity: Activity) {
    val pending = ActivityChoices.groupsChanging(activity, Field.Eligibility)
    if (activity.eligibility.isEmpty() && pending.isEmpty()) return
    SectionCard(stringResource(R.string.activity_section_eligibility)) {
        if (pending.isNotEmpty()) {
            PendingText(pending)
        } else {
            activity.eligibility.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
        }
    }
}

@Composable
private fun PlaceSection(activity: Activity) {
    val name = ActivityLabels.nonEmpty(activity.place?.name)
    val address = ActivityLabels.nonEmpty(activity.place?.address)
    val short = ActivityLabels.nonEmpty(activity.place?.short)
    val pending = ActivityChoices.groupsChanging(activity, Field.Place)
    if (name == null && address == null && short == null && pending.isEmpty()) return
    SectionCard(stringResource(R.string.activity_section_place)) {
        if (pending.isNotEmpty()) {
            PendingText(pending)
        } else {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(
                    name ?: address ?: short.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (name != null && address != null) {
                    Text(
                        address,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// 주최: 프로그램과 조직, 공식 안내 링크(활동의 공식 안내, 없으면 프로그램의 공식 사이트)

@Composable
private fun HostSection(activity: Activity, onOpenLink: (String) -> Unit) {
    val program = activity.program
    val official = webUrlOrNull(activity.officialUrl) ?: webUrlOrNull(program.websiteUrl)
    SectionCard(stringResource(R.string.activity_section_host)) {
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProgramThumbnail(program, 44.dp)
            Column {
                Text(program.name, style = MaterialTheme.typography.titleMedium)
                program.hostName?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (official != null) {
            Row(
                Modifier.fillMaxWidth()
                    .clickable(
                        onClickLabel = stringResource(R.string.project_open_link),
                        role = Role.Button,
                    ) { onOpenLink(official) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.activity_official_open),
                    style = MaterialTheme.typography.labelLarge,
                )
                displayHost(official)?.let {
                    Text(
                        it,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    painterResource(R.drawable.ic_arrow_outward),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// 구분: 묶음과 항목 이름을 나열만 한다(고르기는 다음 이슈)

@Composable
private fun TrackGroupsSection(activity: Activity) {
    if (activity.trackGroups.isEmpty()) return
    SectionCard(stringResource(R.string.activity_section_tracks)) {
        activity.trackGroups.forEach { group ->
            Row(
                Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painterResource(trackGroupIcon(group.icon)),
                    contentDescription = null,
                    modifier = Modifier.padding(top = 2.dp).size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(Modifier.weight(1f)) {
                    Text(group.name, style = MaterialTheme.typography.labelLarge)
                    Text(
                        group.tracks.joinToString(" · ") { it.name },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// 참여비 · 혜택

@Composable
private fun CostSection(activity: Activity) {
    val fee = ActivityLabels.nonEmpty(activity.fee)
    val feePending = ActivityChoices.groupsChanging(activity, Field.Fee)
    val benefitsPending = ActivityChoices.groupsChanging(activity, Field.Benefits)
    val showsFee = fee != null || feePending.isNotEmpty()
    val showsBenefits = activity.benefits.isNotEmpty() || benefitsPending.isNotEmpty()
    if (!showsFee && !showsBenefits) return
    SectionCard(stringResource(R.string.activity_section_cost)) {
        if (showsFee) Labeled("참여비", fee.orEmpty(), feePending)
        if (showsBenefits) Labeled("혜택", activity.benefits.joinToString(" · "), benefitsPending)
    }
}

// 이름 + 값. 구분이 바꾸는 칸이면 값 대신 고르기 안내
@Composable
private fun Labeled(label: String, value: String, pending: List<String>) {
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Column(Modifier.weight(1f)) {
            if (pending.isEmpty()) {
                Text(
                    value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                PendingText(pending)
            }
        }
    }
}
