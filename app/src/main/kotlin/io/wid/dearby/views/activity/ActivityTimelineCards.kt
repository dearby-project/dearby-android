package io.wid.dearby.views.activity

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.ActivityHoliday
import io.wid.dearby.entities.activity.ActivityPlace
import io.wid.dearby.entities.activity.ActivityTimeline
import io.wid.dearby.entities.activity.ActivityTimelineLabels
import io.wid.dearby.entities.activity.OccurrenceMark
import io.wid.dearby.entities.activity.ScheduleOccurrences
import io.wid.dearby.entities.activity.SchedulePlaces
import io.wid.dearby.entities.activity.ScheduleSheetTarget
import io.wid.dearby.entities.activity.StageStatus
import io.wid.dearby.entities.activity.TimelineSelection
import io.wid.dearby.entities.activity.ui.OccurrenceNoteLine
import io.wid.dearby.shared.lib.webUrlOrNull
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbyViewOption
import io.wid.dearby.shared.ui.DearbyViewToggle
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.mintFill
import java.time.Instant
import java.time.LocalDate

/**
 * 활동 상세의 고른 트랙 줄 → 선발 과정 → 일정(계약 "선발 단계" · "트랙마다 다른 선발 과정", 웹 docs/flows/activity.md · iOS와 같은 구성).
 * 지금의 "일정" 묶음 자리에 놓인다. 같은 내용을 두 곳에 두지 않는다: 선발 과정이 앞, 일정에는 활동의 일정만이다.
 * - 선발 과정: 방문자 · 다른 트랙을 둘러보는 지원자는 날짜 목록, 선발 중 · 탈락한 지원자는 접힌 모습(진행 막대 · 상태 한 줄 · 다음 날짜와
 *   남은 날)이고 `날짜 보기`로 그 자리에서 펼친다. 확정된 참가자에게는 없다. 트랙을 고르기 전이면 단계 이름만과 `트랙 고르기`
 * - 일정: `활동` 아래 개강 → 활동 일정(반복은 `정규 일정`) → 쉬는 날 → 수료. 선발 중인 지원자에게는 아래에 캘린더 안내 줄, 온라인 링크.
 *   반복 일정 아래에 다가오는 `바뀐 일정` · `취소` 회차를, 보강 일정 제목 옆에 `보강`을 붙인다([holidays]는 활동의 쉬는 날)
 */
@Composable
internal fun ActivityTimelineCards(
    activity: Activity,
    timeline: ActivityTimeline,
    today: LocalDate,
    now: Instant,
    onChoose: () -> Unit,
    onOpenLink: (String) -> Unit,
    holidays: List<ActivityHoliday> = emptyList(),
    deadlines: List<ScheduleDeadline> = emptyList(),
    /** 고른 구분으로 해석한 활동 장소(일정에 장소가 없으면 물려받는다) */
    activityPlace: ActivityPlace? = null,
) {
    val choice = timeline.trackChoice
    val chosen = ActivityTimelineLabels.chosenTrackText(choice)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (choice.required && chosen.isNotEmpty()) {
            ChosenTrackRow(chosen, mine = choice.mine && choice.myTrackIds != null, onChoose)
        }
        if (!ActivityTimelineLabels.isConfirmed(timeline.selection)) {
            // 트랙을 바꾸면 펼친 것을 접고 처음 모습부터 다시 보인다
            key(choice.trackIds.joinToString(",")) {
                SelectionCard(activity, timeline, today, now, onChoose)
            }
        }
        ScheduleCard(
            timeline,
            holidays,
            today,
            onChoose,
            onOpenLink,
            // 달력은 날짜 있는 일정이 있는 프로그램에만(이벤트는 시간표로 본다, 계약 "활동의 시간표")
            calendar =
            activity.program.mode != "EVENT" && timeline.schedules.any { it.from != null },
            deadlines = deadlines,
            activityPlace = activityPlace,
        )
    }
}

/** 받는 동안의 일정 카드 자리 */
// 일정 카드의 보기: 달력(기본) · 목록(타임라인 줄)
private enum class ScheduleView { Calendar, List }

@Composable
internal fun TimelineLoadingCard() {
    TimelineCard(stringResource(R.string.activity_section_schedule)) {
        val loading = stringResource(R.string.loading)
        Box(
            Modifier.fillMaxWidth().padding(vertical = 8.dp)
                .semantics { contentDescription = loading },
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) }
    }
}

// 고른 트랙 줄: 묶음 아이콘 · 고른 이름 · (지원한 트랙이면) 내 트랙 · 바꾸기 ›. 누르면 고르기 시트
@Composable
private fun ChosenTrackRow(chosen: String, mine: Boolean, onChoose: () -> Unit) {
    val hint = stringResource(R.string.timeline_track_change)
    DearbyGroup {
        Row(
            Modifier.fillMaxWidth()
                .clickable(onClickLabel = hint, role = Role.Button, onClick = onChoose)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_group_layers),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                chosen,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (mine) {
                DearbyBadge(
                    stringResource(R.string.timeline_my_track),
                    kind = DearbyBadgeKind.Mint,
                )
            }
            Text(
                stringResource(R.string.timeline_change),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// 카드 하나: 제목(15/600)과 오른쪽 단추 자리, 아래 내용
@Composable
private fun TimelineCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    DearbyCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                trailing?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun SelectionCard(
    activity: Activity,
    timeline: ActivityTimeline,
    today: LocalDate,
    now: Instant,
    onChoose: () -> Unit,
) {
    val selection = timeline.selection
    val applicant = ActivityTimelineLabels.isApplicant(selection)
    val rows = listOfNotNull(
        ActivityTimelineLabels.recruitmentRow(activity, applicant, today, now),
    ) + ActivityTimelineLabels.stageRows(selection, today, now)
    if (rows.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    val expandable = applicant && !timeline.datesHidden
    val expanded = stringResource(R.string.timeline_expanded)
    val collapsed = stringResource(R.string.timeline_collapsed)
    TimelineCard(
        title = stringResource(R.string.activity_schedule_selection),
        trailing = if (expandable) {
            {
                TextButton(
                    onClick = { open = !open },
                    modifier = Modifier.semantics {
                        stateDescription = if (open) expanded else collapsed
                    },
                ) {
                    Text(
                        stringResource(
                            if (open) R.string.timeline_collapse else R.string.timeline_show_dates,
                        ),
                    )
                }
            }
        } else {
            null
        },
    ) {
        when {
            timeline.datesHidden -> {
                if (selection.stages.isNotEmpty()) {
                    Text(
                        selection.stages.joinToString(" → ") { it.name },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                ChoosePrompt(onChoose)
            }

            !applicant || open -> Rows(rows)

            else -> Collapsed(selection, today, now)
        }
    }
}

// 접힌 모습: 진행 막대(단계가 둘 이상) → 상태 한 줄(굵게) → 다음 날짜와 남은 날
@Composable
private fun Collapsed(selection: TimelineSelection, today: LocalDate, now: Instant) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (selection.stages.size > 1) ProgressBar(selection)
        Column(
            Modifier.semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                ActivityTimelineLabels.statusText(selection),
                style = MaterialTheme.typography.titleMedium,
            )
            ActivityTimelineLabels.nextText(selection, today)?.let { next ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        next,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ActivityTimelineLabels.nextDday(selection, now)?.let { DearbyBadge(it) }
                }
            }
        }
    }
}

/**
 * 선발의 가로 진행 막대(웹 `ProgressBar`): 단계마다 같은 너비의 칸과 그 아래 이름. 지난 단계는 청록, 지금 단계는 민트 면에 청록 빗금과
 * 굵은 이름, 남은 단계는 선 색과 흐린 이름, 탈락한 단계는 빨강과 줄 그은 이름(색만으로 알리지 않는다). 화면 읽기에는 한 줄로 읽힌다
 */
@Composable
private fun ProgressBar(selection: TimelineSelection) {
    val label = ActivityTimelineLabels.progressLabel(selection)
    val colors = MaterialTheme.colorScheme
    val mint = mintFill()
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        selection.stages.forEach { stage ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val shape = CircleShape
                when (stage.status) {
                    StageStatus.Passed -> Box(
                        Modifier.fillMaxWidth().height(6.dp).clip(shape).background(TealFill),
                    )

                    StageStatus.Failed -> Box(
                        Modifier.fillMaxWidth().height(6.dp).clip(shape).background(colors.error),
                    )

                    StageStatus.Current -> Canvas(
                        Modifier.fillMaxWidth().height(6.dp).clip(shape),
                    ) {
                        drawRect(mint)
                        // 135도 빗금(굵기 3 · 간격 7)
                        val stroke = 3.dp.toPx()
                        val gap = 7.dp.toPx()
                        var x = -size.height
                        while (x < size.width + size.height) {
                            drawLine(
                                TealFill,
                                Offset(x, size.height),
                                Offset(x + size.height, 0f),
                                strokeWidth = stroke,
                            )
                            x += gap
                        }
                    }

                    else -> Box(
                        Modifier.fillMaxWidth().height(
                            6.dp,
                        ).clip(shape).background(colors.outlineVariant),
                    )
                }
                Text(
                    stage.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (stage.status ==
                        StageStatus.Current
                    ) {
                        FontWeight.SemiBold
                    } else {
                        null
                    },
                    color = when (stage.status) {
                        StageStatus.Passed, StageStatus.Current -> colors.onSurface
                        StageStatus.Failed -> colors.error
                        else -> colors.onSurfaceVariant
                    },
                    textDecoration = if (stage.status ==
                        StageStatus.Failed
                    ) {
                        TextDecoration.LineThrough
                    } else {
                        null
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// 타임라인 줄들: 청록 점 · 이름(본문) · 그 아래 날짜 글(보조)과 남은 날 배지. 탈락 뒤의 단계는 흐리게
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Rows(
    rows: List<ActivityTimelineLabels.Row>,
    /** 일정 줄 · 고친 회차 줄을 누르면 일정 상세 시트를 여는 동작(없으면 줄은 눌리지 않는다) */
    onOpenSchedule: ((scheduleId: String, date: LocalDate?) -> Unit)? = null,
) {
    val openLabel = stringResource(R.string.schedule_place_open_sheet)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            val scheduleId = row.scheduleId
            Row(
                Modifier.alpha(if (row.dim) 0.45f else 1f)
                    .then(
                        if (scheduleId != null && onOpenSchedule != null) {
                            Modifier.clickable(onClickLabel = openLabel, role = Role.Button) {
                                onOpenSchedule(scheduleId, null)
                            }
                        } else {
                            Modifier
                        },
                    )
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.padding(top = 9.dp).size(7.dp).background(TealFill, CircleShape))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (row.badge != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(row.title, style = MaterialTheme.typography.bodyMedium)
                            DearbyBadge(row.badge, kind = DearbyBadgeKind.Mint)
                        }
                    } else {
                        Text(row.title, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (row.whenText.isNotEmpty() || row.dday != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (row.whenText.isNotEmpty()) {
                                Text(
                                    row.whenText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            row.dday?.let { DearbyBadge(it) }
                        }
                    }
                    row.place?.let {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Place,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (row.notes.isNotEmpty()) {
                        Column(
                            Modifier.padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            row.notes.forEach { note ->
                                val noteSchedule = note.scheduleId
                                Box(
                                    if (noteSchedule != null && onOpenSchedule != null &&
                                        note.mark != OccurrenceMark.Cancelled
                                    ) {
                                        Modifier.clickable(
                                            onClickLabel = openLabel,
                                            role = Role.Button,
                                        ) { onOpenSchedule(noteSchedule, note.date) }
                                    } else {
                                        Modifier
                                    },
                                ) { OccurrenceNoteLine(note) }
                            }
                        }
                    }
                }
            }
        }
    }
}

// 트랙을 고르기 전의 안내와 고르기 단추
@Composable
private fun ChoosePrompt(onChoose: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.timeline_choose_prompt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DearbyMintButton(onClick = onChoose) { Text(stringResource(R.string.timeline_choose)) }
    }
}

@Composable
private fun ScheduleCard(
    timeline: ActivityTimeline,
    holidays: List<ActivityHoliday>,
    today: LocalDate,
    onChoose: () -> Unit,
    onOpenLink: (String) -> Unit,
    calendar: Boolean,
    deadlines: List<ScheduleDeadline>,
    activityPlace: ActivityPlace?,
) {
    var view by rememberSaveable { mutableStateOf(ScheduleView.Calendar) }
    var sheet by remember { mutableStateOf<ScheduleSheetTarget?>(null) }
    sheet?.let { ScheduleDetailSheet(it, onOpenLink) { sheet = null } }
    val rows = ActivityTimelineLabels.activityRows(
        timeline.period,
        timeline.schedules,
        today,
        holidays,
        activityPlace,
    )
    val title = stringResource(R.string.activity_section_schedule)
    if (rows.isNotEmpty()) {
        val links = timeline.schedules.mapNotNull { schedule ->
            webUrlOrNull(schedule.onlineUrl)?.let { schedule.title to it }
        }
        TimelineCard(
            title,
            // 보기 전환(달력 · 목록): 내용은 같고 모양만 바뀌므로 제목 줄 오른쪽의 아이콘 단추다
            trailing = if (calendar) {
                {
                    DearbyViewToggle(
                        options = listOf(
                            DearbyViewOption(
                                ScheduleView.Calendar,
                                Icons.Outlined.CalendarMonth,
                                stringResource(R.string.schedule_cal_view_calendar),
                            ),
                            DearbyViewOption(
                                ScheduleView.List,
                                Icons.AutoMirrored.Outlined.FormatListBulleted,
                                stringResource(R.string.schedule_cal_view_list),
                            ),
                        ),
                        selected = view,
                        onSelect = { view = it },
                    )
                }
            } else {
                null
            },
        ) {
            DearbyBadge(
                stringResource(R.string.timeline_activity),
                kind = DearbyBadgeKind.Mint,
            )
            if (calendar && view == ScheduleView.Calendar) {
                ScheduleMonthCalendar(
                    timeline.schedules,
                    holidays,
                    deadlines,
                    today,
                    activityPlace = activityPlace,
                    onOpenLink = onOpenLink,
                )
            } else {
                Rows(rows) { scheduleId, date ->
                    val schedule = timeline.schedules.firstOrNull { it.id == scheduleId }
                    if (schedule != null) {
                        val occurrence = date?.let {
                            ScheduleOccurrences.occurrencesIn(listOf(schedule), emptyList(), it, it)
                                .firstOrNull { o -> o.date == it }
                        }
                        sheet = if (occurrence != null) {
                            SchedulePlaces.target(occurrence, schedule, activityPlace, today)
                        } else {
                            SchedulePlaces.target(schedule, activityPlace, today)
                        }
                    }
                }
            }
            if (ActivityTimelineLabels.isSelecting(timeline.selection)) {
                Text(
                    stringResource(R.string.timeline_calendar_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            links.forEach { (name, url) ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(role = Role.Button) { onOpenLink(url) }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Outlined.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        stringResource(R.string.timeline_online_link, name),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    } else if (timeline.datesHidden && timeline.selection.stages.isEmpty()) {
        // 선발 단계가 없는 활동에서 트랙을 고르기 전: 일정 카드가 고르기를 맡는다
        TimelineCard(title) { ChoosePrompt(onChoose) }
    }
}
