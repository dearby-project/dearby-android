package io.wid.dearby.views.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivitySchedule
import io.wid.dearby.entities.activity.ActivityTimelineLabels
import io.wid.dearby.entities.assignment.Assignment
import io.wid.dearby.entities.assignment.AssignmentLabels
import io.wid.dearby.entities.assignment.Chapter
import io.wid.dearby.shared.lib.EndOfDay
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.mintFill
import java.time.Instant
import java.time.LocalDate

private const val LOOSE = "loose"

/**
 * 챕터와 과제(계약 02 "챕터와 과제", 서버 assignment.md, 시안 Curriculum · CurriculumPast, iOS와 같은 구성 · 문구): 활동 상세의
 * `일정과 과제` 카드. 맨 위 `지금 할 일`(지금 챕터의 가장 가까운 마감과 몇 개를 냈는지) → 챕터마다 펼치는 줄. 지금 챕터만 처음에 펼치고
 * 지난 챕터는 접는다. 펼친 챕터는 속한 일정과, 마감이 같은 과제를 한 덩어리(`과제 n개 마감`)로 묶은 과제 줄(상태 · 남은 날)이다.
 * 과제를 누르면 [onOpen](과제 시트). 챕터에 들지 않은 과제는 끝의 `그 밖의 과제`. 과제는 확정된 참가자에게만 온다
 */
@Composable
internal fun CurriculumCard(
    state: CurriculumState,
    schedules: List<ActivitySchedule>,
    today: LocalDate,
    now: Instant,
    onOpen: (Assignment) -> Unit,
) {
    if (state.isEmpty) return
    val current = AssignmentLabels.currentChapterId(state.chapters, today)
    var expanded by rememberSaveable { mutableStateOf(listOfNotNull(current)) }
    val loose = state.assignments.filter { it.chapterId == null }
    DearbyCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(R.string.curriculum_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            TodoLine(state, current, now)
            state.chapters.forEach { chapter ->
                val items = state.assignments.filter { it.chapterId == chapter.id }
                ChapterRow(
                    name = chapter.name,
                    current = chapter.id == current,
                    summary = summary(chapter, items, chapter.id == current, today),
                    open = chapter.id in expanded,
                    onToggle = {
                        expanded =
                            if (chapter.id in
                                expanded
                            ) {
                                expanded - chapter.id
                            } else {
                                expanded + chapter.id
                            }
                    },
                ) {
                    schedules.filter {
                        it.id in chapter.scheduleIds
                    }.forEach { ScheduleLine(it, today, now) }
                    DueGroups(items, today, now, onOpen)
                }
            }
            if (loose.isNotEmpty()) {
                ChapterRow(
                    name = stringResource(R.string.curriculum_loose),
                    current = false,
                    summary = stringResource(R.string.curriculum_assignment_count, loose.size),
                    open = LOOSE in expanded,
                    onToggle = {
                        expanded =
                            if (LOOSE in expanded) expanded - LOOSE else expanded + LOOSE
                    },
                ) { DueGroups(loose, today, now, onOpen) }
            }
        }
    }
}

// 지금 할 일: 지금 챕터에서 아직 내지 않은 과제의 가장 가까운 마감과 몇 개를 냈는지
@Composable
private fun TodoLine(state: CurriculumState, current: String?, now: Instant) {
    val chapter = state.chapters.firstOrNull { it.id == current } ?: return
    val items = state.assignments.filter { it.chapterId == chapter.id }
    if (items.isEmpty()) return
    val done = items.count { it.done }
    val next = items.filter { it.status == "NOT_SUBMITTED" }.minByOrNull { it.dueInstant }
    Column(
        Modifier.fillMaxWidth().background(mintFill(), MaterialTheme.shapes.small)
            .padding(12.dp).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.curriculum_todo),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(R.string.curriculum_todo_line, chapter.name, items.size, done),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f, fill = false),
            )
            next?.let { AssignmentLabels.dday(it, now) }?.let { DearbyBadge(it) }
        }
    }
}

@Composable
private fun ChapterRow(
    name: String,
    current: Boolean,
    summary: String?,
    open: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    val expandedText = stringResource(R.string.timeline_expanded)
    val collapsedText = stringResource(R.string.timeline_collapsed)
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics(mergeDescendants = true) {
                stateDescription =
                    if (open) expandedText else collapsedText
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            summary?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (current) {
            DearbyBadge(
                stringResource(R.string.curriculum_now),
                kind = DearbyBadgeKind.Mint,
            )
        }
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(if (open) 0f else -90f),
        )
    }
    if (open) {
        Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

// 챕터의 일정 한 줄(지난 일정은 `끝났어요`)
@Composable
private fun ScheduleLine(schedule: ActivitySchedule, today: LocalDate, now: Instant) {
    val end = schedule.to ?: schedule.from
    val ended =
        end?.let {
            it.date.atTime(it.time ?: EndOfDay).atZone(SeoulZone).toInstant().isBefore(now)
        } ==
            true
    val whenText = ActivityTimelineLabels.join(
        listOf(
            ActivityLabels.scheduleWhen(schedule, today),
            if (ended) stringResource(R.string.curriculum_ended) else null,
        ),
    )
    Row(
        Modifier.padding(start = 12.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.padding(top = 9.dp).size(7.dp).background(TealFill, CircleShape))
        Column {
            Text(schedule.title, style = MaterialTheme.typography.bodyMedium)
            if (whenText.isNotEmpty()) {
                Text(
                    whenText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// 마감이 같은 과제를 한 덩어리로(계약 "과제 4개 마감"): 머리(마감 · 몇 개 냈는지 · 남은 날) 아래 과제 줄
@Composable
private fun DueGroups(
    items: List<Assignment>,
    today: LocalDate,
    now: Instant,
    onOpen: (Assignment) -> Unit,
) {
    items.sortedBy { it.dueInstant }.groupBy { it.dueInstant }.values.forEach { group ->
        val first = group.first()
        val done = group.count { it.done }
        Row(
            Modifier.padding(start = 12.dp, top = 4.dp).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (group.size > 1) {
                        stringResource(R.string.curriculum_due_many, group.size)
                    } else {
                        stringResource(R.string.curriculum_due_one)
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    ActivityTimelineLabels.join(
                        listOf(
                            AssignmentLabels.dueText(first, today),
                            if (done >
                                0
                            ) {
                                stringResource(R.string.curriculum_done_count, done)
                            } else {
                                null
                            },
                        ),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (done < group.size) AssignmentLabels.dday(first, now)?.let { DearbyBadge(it) }
        }
        group.forEach { assignment ->
            val openLabel = stringResource(R.string.assignment_open)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(onClickLabel = openLabel, role = Role.Button) { onOpen(assignment) }
                    .padding(start = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    assignment.title,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                AssignmentLabels.statusText(assignment.status)?.let {
                    DearbyBadge(
                        it,
                        kind = assignment.badgeKind,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// 챕터 줄의 보조 글: 지난 챕터는 `과제 n개 냈어요`, 앞으로의 챕터는 시작 날짜, 지금 챕터는 기간
@Composable
private fun summary(
    chapter: Chapter,
    items: List<Assignment>,
    current: Boolean,
    today: LocalDate,
): String? {
    val from = chapter.period.from?.date
        ?: return if (items.isEmpty()) {
            null
        } else {
            stringResource(
                R.string.curriculum_assignment_count,
                items.size,
            )
        }
    val to = chapter.period.to?.date ?: from
    if (to.isBefore(today)) {
        val done = items.count { it.done }
        return if (items.isEmpty()) {
            stringResource(R.string.curriculum_ended)
        } else {
            stringResource(R.string.curriculum_done_assignments, done)
        }
    }
    if (current || !from.isAfter(today)) {
        return "${from.parenthesizedText(today)} ~ ${to.parenthesizedText(today)}"
    }
    return from.parenthesizedText(today)
}
