package io.wid.dearby.views.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.ActivityChoices
import io.wid.dearby.entities.activity.ActivityChoices.Field
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivitySchedule
import io.wid.dearby.entities.activity.ActivityTrack
import io.wid.dearby.entities.activity.ActivityTrackGroup
import io.wid.dearby.entities.activity.PlaceGroup
import io.wid.dearby.entities.activity.SchedulePhase
import io.wid.dearby.entities.activity.SchedulePlaces
import io.wid.dearby.entities.activity.ScheduleRow
import io.wid.dearby.entities.activity.mapTarget
import io.wid.dearby.entities.activity.ui.trackGroupIcon
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.shared.lib.displayHost
import io.wid.dearby.shared.lib.webUrlOrNull
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.PlaceMapBlock
import io.wid.dearby.shared.ui.TealFill
import java.time.LocalDate

private data class Point(
    val id: String,
    val title: String,
    val whenText: String?,
    /** 남은 묶음이 바꾸는 일정이면 날짜 대신 안내 */
    val pending: List<String> = emptyList(),
    /** 안내의 뒷말 */
    val what: String = "볼 수 있는 일정이에요",
)

/**
 * 활동 상세 응답이 오면 머리 아래에 붙는 묶음들(시안 ③ ④): 일정 → 자격 → 장소 → 주최 → 구분 → 참여비 · 혜택.
 * 값은 고른 구분으로 해석한 값([choices])이다. 아직 고르지 않은 묶음이 바꿀 수 있는 칸(장소 · 자격의 필수와 우대 · 참여비 · 혜택 · 활동 기간 ·
 * 그 묶음이 대신하는 기본 일정)은 값 대신 `〈묶음〉을 선택하면 볼 수 있어요`와 선택하기(머리의 구분 메뉴를 연다, [onChoose])를 보인다(서버 표시 규칙).
 * 서버에 칸이 없는 소개 글은 그리지 않는다. 값이 없는 묶음은 통째로 그리지 않는다. 지도 · 캘린더는 뒤 이슈가 더한다(겹침 확인 단추는 행동 줄 아래에 있다)
 */
@Composable
fun ActivityDetailSections(
    activity: Activity,
    choices: ActivityChoicesView,
    today: LocalDate,
    onOpenLink: (String) -> Unit,
    onChoose: () -> Unit,
    onOpenProgram: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** 장소 칸이 일정마다 다른 장소를 가를 때 쓰는 일정들(일정 카드가 보여 주는 것과 같은 것) */
    placeSchedules: List<ActivitySchedule> = emptyList(),
    /** 서버 타임라인으로 그린 선발 과정 · 일정 카드. 있으면 지금의 일정 묶음 자리에 대신 놓는다(없거나 받지 못하면 null) */
    schedule: (@Composable () -> Unit)? = null,
    /** 일정 바로 뒤에 놓는 것(본인 선발 결과 기록) */
    afterSchedule: @Composable () -> Unit = {},
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (schedule != null) schedule() else ScheduleSection(activity, choices, today, onChoose)
        afterSchedule()
        EligibilitySection(choices, onChoose)
        PlaceSection(choices, onChoose, placeSchedules, today)
        HostSection(activity, onOpenLink, onOpenProgram)
        TrackGroupsSection(activity, choices)
        CostSection(choices, onChoose)
    }
}

// 섹션 카드: 제목(15/600, [icon]이 있으면 그 앞에) 아래에 내용
@Composable
private fun SectionCard(
    title: String,
    icon: Int? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    DearbyCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GroupTitle(title, icon, MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

// 아이콘(꾸밈) + 제목. 구분 묶음의 아이콘은 작성자가 정한다(시안 `.gh`)
@Composable
private fun GroupTitle(title: String, icon: Int?, style: TextStyle) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        icon?.let {
            Icon(painterResource(it), contentDescription = null, modifier = Modifier.size(17.dp))
        }
        Text(title, style = style, modifier = Modifier.semantics { heading() })
    }
}

// 고르기 전의 안내(보조색 글) 뒤에 선택하기 ›(청록, 머리의 구분 메뉴를 연다). 한 줄에 놓고 넘치면 줄을 바꾼다(시안 ③-f · ③-h)
@Composable
private fun PendingText(names: List<String>, what: String, onChoose: () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            ActivityChoices.chooseText(names, what),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            Modifier.minimumInteractiveComponentSize().clickable(
                onClickLabel = stringResource(R.string.activity_tracks_choose),
                role = Role.Button,
                onClick = onChoose,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.activity_tracks_pick),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

// 일정

/**
 * 선발 과정: 모집 기간 점 → 선발 일정. 활동 일정: 활동 기간 점 → 활동 일정(해석된 순서, 대신한 일정은 그 phase 묶음에 그린다).
 * 남은 묶음이 바꾸는 기본 일정과 활동 기간은 날짜 대신 안내하고, 더하는 일정을 가진 묶음을 고르지 않았으면 카드 아래에 안내를 단다.
 * 보일 일정이 하나도 없으면 모집 점만 남기고 일정을 볼 수 있다고, 있으면 더 있다고 안내한다(시안 ③-h, 서버 표시 규칙)
 */
@Composable
private fun ScheduleSection(
    activity: Activity,
    choices: ActivityChoicesView,
    today: LocalDate,
    onChoose: () -> Unit,
) {
    val recruitment = ActivityLabels.recruitmentPoint(activity.recruitment, today)
        ?.let { (title, text) -> listOf(Point("recruitment", title, text)) }
        .orEmpty()
    val (selectionRows, activityRows) =
        choices.scheduleRows.partition { it.phase == SchedulePhase.Selection }
    val adding = choices.pending.adding
    val noRows = choices.scheduleRows.isEmpty()
    val selection = recruitment + selectionRows.map { schedulePoint(it, today) }
    val activityPoints = if (noRows && adding.isNotEmpty()) {
        emptyList()
    } else {
        periodPoint(choices, today) + activityRows.map { schedulePoint(it, today) }
    }
    if (selection.isEmpty() && activityPoints.isEmpty() && adding.isEmpty()) return
    SectionCard(stringResource(R.string.activity_section_schedule)) {
        PointGroup(stringResource(R.string.activity_schedule_selection), selection, onChoose)
        PointGroup(stringResource(R.string.activity_schedule_activity), activityPoints, onChoose)
        if (adding.isNotEmpty()) {
            PendingText(
                adding,
                if (noRows) "일정을 볼 수 있어요" else "더 볼 수 있는 일정이 있어요",
                onChoose,
            )
        }
    }
}

private val ScheduleRow.phase: SchedulePhase
    get() = when (this) {
        is ScheduleRow.Shown -> schedule.phase
        is ScheduleRow.Pending -> base.phase
    }

private fun periodPoint(choices: ActivityChoicesView, today: LocalDate): List<Point> {
    val pending = choices.pending.of(Field.Period)
    if (pending.isNotEmpty()) return listOf(Point("period", "활동 기간", null, pending, "볼 수 있어요"))
    val text = ActivityLabels.headPeriod(choices.resolved.period, today) ?: return emptyList()
    return listOf(Point("period", "활동 기간", text))
}

private fun schedulePoint(row: ScheduleRow, today: LocalDate): Point = when (row) {
    is ScheduleRow.Pending -> Point(row.base.id, row.base.title, null, row.groups)

    is ScheduleRow.Shown -> Point(
        row.schedule.id,
        row.schedule.title,
        scheduleText(row.schedule, today),
    )
}

// 날짜 뒤에 그 일정의 장소(짧은 꼴 → 이름 → 주소)와 온라인(시안 ③-g `12월 1일 (화) 10:00 · 서울 캠퍼스`, iOS · 웹과 같은 순서)
private fun scheduleText(schedule: ActivitySchedule, today: LocalDate): String? {
    val place = schedule.place?.let {
        ActivityLabels.nonEmpty(it.short) ?: ActivityLabels.nonEmpty(it.name)
            ?: ActivityLabels.nonEmpty(it.address)
    }
    val online = if (webUrlOrNull(schedule.onlineUrl) != null) "온라인" else null
    return listOfNotNull(ActivityLabels.scheduleWhen(schedule, today), place, online)
        .joinToString(" · ").ifEmpty { null }
}

@Composable
private fun PointGroup(title: String, points: List<Point>, onChoose: () -> Unit) {
    if (points.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        points.forEach { point ->
            // 제목 · 날짜(또는 안내)를 한 덩어리로 읽는다. 선택하기는 따로 누를 수 있는 버튼으로 남는다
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
                    Text(point.title, style = MaterialTheme.typography.bodyMedium)
                    point.whenText?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (point.pending.isNotEmpty()) PendingText(point.pending, point.what, onChoose)
                }
            }
        }
    }
}

// 자격 · 장소

/**
 * 자격: 필수와 우대(서버 activity.md "자격: 필수와 우대", 시안에 우대 표현이 없어 추천안). 둘 다 있으면 소제목 필수 · 우대로 나누고,
 * 필수만 있으면 지금처럼 소제목 없이(시안 ③), 우대만 있으면 우대 소제목을 단다. 남은 묶음은 칸마다 따로 센다
 */
@Composable
private fun EligibilitySection(choices: ActivityChoicesView, onChoose: () -> Unit) {
    val required = choices.resolved.eligibility
    val requiredPending = choices.pending.of(Field.Eligibility)
    val preferred = choices.resolved.preferredEligibility
    val preferredPending = choices.pending.of(Field.PreferredEligibility)
    val showsRequired = required.isNotEmpty() || requiredPending.isNotEmpty()
    val showsPreferred = preferred.isNotEmpty() || preferredPending.isNotEmpty()
    if (!showsRequired && !showsPreferred) return
    SectionCard(stringResource(R.string.activity_section_eligibility)) {
        if (showsRequired) {
            EligibilityLines(
                title = if (showsPreferred) {
                    stringResource(
                        R.string.activity_eligibility_required,
                    )
                } else {
                    null
                },
                lines = required,
                pending = requiredPending,
                onChoose = onChoose,
            )
        }
        if (showsPreferred) {
            EligibilityLines(
                title = stringResource(R.string.activity_eligibility_preferred),
                lines = preferred,
                pending = preferredPending,
                onChoose = onChoose,
            )
        }
    }
}

@Composable
private fun EligibilityLines(
    title: String?,
    lines: List<String>,
    pending: List<String>,
    onChoose: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        title?.let {
            Text(
                it,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() },
            )
        }
        if (pending.isNotEmpty()) {
            PendingText(pending, "볼 수 있어요", onChoose)
        } else {
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun PlaceSection(
    choices: ActivityChoicesView,
    onChoose: () -> Unit,
    schedules: List<ActivitySchedule>,
    today: LocalDate,
) {
    val place = choices.resolved.place
    val name = ActivityLabels.nonEmpty(place?.name)
    val address = ActivityLabels.nonEmpty(place?.address)
    val short = ActivityLabels.nonEmpty(place?.short)
    val pending = choices.pending.of(Field.Place)
    // 일정마다 장소가 다르면(실제 장소가 둘 이상) 활동 장소 아래에 장소 목록(이름 · 그 장소의 일정 수)
    val groups = remember(schedules, place, today, pending.isEmpty()) {
        if (pending.isEmpty()) SchedulePlaces.groups(schedules, place, today) else emptyList()
    }
    val varies = SchedulePlaces.varies(groups)
    if (name == null && address == null && short == null && pending.isEmpty() && !varies) return
    var sheet by remember { mutableStateOf<String?>(null) }
    groups.firstOrNull { it.key == sheet }?.let { group ->
        PlaceDetailSheet(group) { sheet = null }
    }
    SectionCard(stringResource(R.string.activity_section_place)) {
        if (pending.isNotEmpty()) {
            PendingText(pending, "장소를 볼 수 있어요", onChoose)
        } else {
            if (name != null || address != null || short != null) {
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    Text(
                        name ?: address ?: short.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (name != null && address != null) {
                        Text(
                            address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                place?.mapTarget()?.let { PlaceMapBlock(it, Modifier.padding(top = 8.dp)) }
            }
            if (varies) {
                PlaceList(groups) { sheet = it.key }
            }
        }
    }
}

// 일정마다 장소가 달라요 + 장소 목록. 줄 하나가 하나의 단추로 읽힌다(`SK텔레콤 보라매사옥, 일정 3개`). 누르면 그 장소의 시트
@Composable
private fun PlaceList(groups: List<PlaceGroup>, onOpen: (PlaceGroup) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            stringResource(R.string.schedule_place_differs),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        groups.forEach { group ->
            val title = placeTitle(group.place)
            val count = stringResource(R.string.schedule_place_count, group.count)
            val spoken = stringResource(R.string.schedule_place_count_for, title, group.count)
            Row(
                Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                    .clickable(role = Role.Button) { onOpen(group) }
                    .clearAndSetSemantics { contentDescription = spoken },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    count,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// 주최: 프로그램과 조직, 공식 안내 링크(활동의 공식 안내, 없으면 프로그램의 공식 사이트)

@Composable
private fun HostSection(
    activity: Activity,
    onOpenLink: (String) -> Unit,
    onOpenProgram: (String) -> Unit,
) {
    val program = activity.program
    val official = webUrlOrNull(activity.officialUrl) ?: webUrlOrNull(program.websiteUrl)
    SectionCard(stringResource(R.string.activity_section_host)) {
        // 누르면 프로그램 화면(시안 `.hr`: 썸네일 · 프로그램 · 조직 · 꺾쇠가 한 행). 조직은 프로그램 화면의 조직 줄에서 간다
        Row(
            Modifier.fillMaxWidth()
                .clickable(
                    onClickLabel = stringResource(R.string.program_open),
                    role = Role.Button,
                ) { onOpenProgram(program.id) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProgramThumbnail(program, 44.dp)
            Column(Modifier.weight(1f)) {
                Text(program.name, style = MaterialTheme.typography.titleMedium)
                program.hostName?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
                        style = MaterialTheme.typography.bodySmall,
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

// 구분(시안 ③ · ③-c · ③-g): 묶음이 하나면 그 이름이 카드 제목, 둘 이상이면 "구분" 아래 묶음마다 소제목.
// 고르지 않은 묶음은 항목 칩 한 줄, 고른 묶음은 고른 값 한 줄(다시 고르기는 머리의 메뉴)

@Composable
private fun TrackGroupsSection(activity: Activity, choices: ActivityChoicesView) {
    val groups = activity.trackGroups
    val single = groups.singleOrNull()
    if (single != null) {
        SectionCard(single.name, trackGroupIcon(single.icon)) {
            TrackValue(single, choices.chosen.firstOrNull())
        }
        return
    }
    if (groups.isEmpty()) return
    SectionCard(stringResource(R.string.activity_section_tracks)) {
        groups.forEachIndexed { index, group ->
            val chosen = choices.chosen.getOrNull(index)
            Column(
                Modifier.semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GroupTitle(
                        group.name,
                        trackGroupIcon(group.icon),
                        MaterialTheme.typography.titleSmall,
                    )
                    if (chosen != null) {
                        Text(chosen.name, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (chosen == null) TrackValue(group, null)
            }
        }
    }
}

// 고른 값, 고르지 않았으면 항목 칩(민트)
@Composable
private fun TrackValue(group: ActivityTrackGroup<ActivityTrack>, chosen: ActivityTrack?) {
    if (chosen != null) {
        Text(chosen.name, style = MaterialTheme.typography.bodyMedium)
        return
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        group.tracks.forEach { track ->
            Text(
                track.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

// 참여비 · 혜택

@Composable
private fun CostSection(choices: ActivityChoicesView, onChoose: () -> Unit) {
    val fee = ActivityLabels.nonEmpty(choices.resolved.fee)
    val benefits = choices.resolved.benefits
    val feePending = choices.pending.of(Field.Fee)
    val benefitsPending = choices.pending.of(Field.Benefits)
    val showsFee = fee != null || feePending.isNotEmpty()
    val showsBenefits = benefits.isNotEmpty() || benefitsPending.isNotEmpty()
    if (!showsFee && !showsBenefits) return
    SectionCard(stringResource(R.string.activity_section_cost)) {
        if (showsFee) Labeled("참여비", fee.orEmpty(), feePending, onChoose)
        if (showsBenefits) Labeled("혜택", benefits.joinToString(" · "), benefitsPending, onChoose)
    }
}

// 이름 + 값. 남은 묶음이 바꾸는 칸이면 값 대신 고르기 안내
@Composable
private fun Labeled(label: String, value: String, pending: List<String>, onChoose: () -> Unit) {
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Column(Modifier.weight(1f)) {
            if (pending.isEmpty()) {
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                PendingText(pending, "볼 수 있어요", onChoose)
            }
        }
    }
}
