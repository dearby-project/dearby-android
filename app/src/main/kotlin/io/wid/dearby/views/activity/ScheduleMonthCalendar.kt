package io.wid.dearby.views.activity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityHoliday
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivityPlace
import io.wid.dearby.entities.activity.ActivitySchedule
import io.wid.dearby.entities.activity.ExpandedOccurrence
import io.wid.dearby.entities.activity.ScheduleOccurrences
import io.wid.dearby.entities.activity.SchedulePlaces
import io.wid.dearby.entities.activity.ScheduleSheetTarget
import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.ui.CAPPED_FONT_SCALE
import io.wid.dearby.shared.ui.CapTextScale
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.trackFill
import java.time.LocalDate
import java.time.YearMonth

/** 달력에 막대로 놓는 과제 마감 하나 */
internal data class ScheduleDeadline(
    val id: String,
    val date: LocalDate,
    val title: String,
    val time: String?,
)

// 일정 달력(2026-11-17 결정: 점 대신 구글 캘린더 월 보기처럼): 칸 구분선 격자, 날짜 숫자는 칸 위, 칸 안에 일정 막대(둥근 4dp, 높이 18dp, 제목 12sp 한 줄 말줄임),
// 종류별 색(일정 청록 채움 · 바뀜 · 보강 호박 · 취소 빨강 + 취소선 · 과제 마감 짙은 색), 여러 날 일정은 이어지는 막대, 넘치면 "+n", 쉬는 날은 칸 바탕을 옅게.
// 날짜를 누르면 아래에 그날의 목록이 나온다. 좁은 칸에서도 막대는 늘 보이고 제목만 말줄임이 된다

private val NumberHeight = 26.dp
private val BarHeight = 18.dp
private val BarGap = 2.dp
private const val MAX_LANES = 3
private val MoreHeight = 16.dp
private val NumberCircle = 20.dp

// 칸 안 글자(날짜 · 막대 제목 · "+n")는 배율 1.3배까지만 키우고 칸 높이도 그만큼 키운다: 큰 글자에서도 글자가 칸에 온전히 들어간다
@Composable
private fun cellScale(): Float = LocalDensity.current.fontScale.coerceIn(1f, CAPPED_FONT_SCALE)

// 칸 글자: 테마 글자 모양(Pretendard)에 크기 12/14만 맞춘다. 글꼴을 따로 안 정하면 시스템 글꼴로 그려진다
@Composable
private fun cellStyle(weight: FontWeight): TextStyle = MaterialTheme.typography.labelSmall.copy(
    fontSize = 12.sp,
    lineHeight = 14.sp,
    fontWeight = weight,
)

private enum class BarKind { Schedule, Changed, Cancelled, Deadline }

private class Bar(
    val kind: BarKind,
    val title: String,
    val first: Int,
    val last: Int,
    val fromPrev: Boolean,
    val toNext: Boolean,
    val day: List<LocalDate>,
) {
    var lane = 0
}

@Composable
private fun barColors(kind: BarKind): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return when (kind) {
        BarKind.Schedule -> TealFill to OnTealFill
        BarKind.Changed -> colors.tertiary to colors.onTertiary
        BarKind.Cancelled -> colors.error to colors.onError
        BarKind.Deadline -> colors.onBackground to colors.background
    }
}

/** 한 달 달력과 고른 날의 목록. 처음 달은 진행 중이면 이번 달, 시작 전이면 첫 날짜의 달, 끝났으면 마지막 달이다 */
@Composable
internal fun ScheduleMonthCalendar(
    schedules: List<ActivitySchedule>,
    holidays: List<ActivityHoliday>,
    deadlines: List<ScheduleDeadline>,
    today: LocalDate,
    modifier: Modifier = Modifier,
    /** 고른 구분으로 해석한 활동 장소(일정에 장소가 없을 때 물려받는다) */
    activityPlace: ActivityPlace? = null,
    onOpenLink: (String) -> Unit = {},
) {
    val firstMonth = remember(schedules) { ScheduleOccurrences.firstMonth(schedules, today) }
    var monthText by rememberSaveable { mutableStateOf(firstMonth.toString()) }
    val month = YearMonth.parse(monthText)
    var selectedText by rememberSaveable {
        mutableStateOf(
            (if (firstMonth == YearMonth.from(today)) today else firstMonth.atDay(1)).toString(),
        )
    }
    val selected = LocalDate.parse(selectedText)
    val start = month.atDay(1).minusDays((month.atDay(1).dayOfWeek.value % 7).toLong())
    val last = month.atEndOfMonth()
    val weekCount = ((java.time.temporal.ChronoUnit.DAYS.between(start, last) / 7) + 1).toInt()
    val end = start.plusDays(weekCount * 7L - 1)
    val occurrences = remember(schedules, holidays, start, end) {
        ScheduleOccurrences.occurrencesIn(schedules, holidays, start, end)
    }
    // 일정마다 장소가 다른 활동에서만 줄에 장소를 보이고, 줄을 누르면 일정 상세 시트가 열린다
    val varies = remember(schedules, activityPlace, today) {
        SchedulePlaces.varies(SchedulePlaces.groups(schedules, activityPlace, today))
    }
    var sheet by remember { mutableStateOf<ScheduleSheetTarget?>(null) }
    sheet?.let { ScheduleDetailSheet(it, onOpenLink) { sheet = null } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MonthHeader(
            month,
            onPrev = { monthText = month.minusMonths(1).toString() },
            onNext = { monthText = month.plusMonths(1).toString() },
        )
        // 칸이 정해진 격자라 글자 배율은 1.3배까지만 키운다(칸 높이도 같이 큰다). 아래 날짜 목록은 기기 설정 그대로 키운다
        CapTextScale {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WeekdayRow()
                Column(Modifier.fillMaxWidth().border(BorderStroke(0.5.dp, gridColor()))) {
                    repeat(weekCount) { week ->
                        val days = List(7) { start.plusDays(week * 7L + it) }
                        WeekRow(
                            days = days,
                            month = month,
                            today = today,
                            selected = selected,
                            occurrences = occurrences,
                            holidays = holidays,
                            deadlines = deadlines,
                            onPick = {
                                selectedText = it.toString()
                                monthText = YearMonth.from(it).toString()
                            },
                        )
                    }
                }
            }
        }
        Legend()
        DayList(
            selected,
            today,
            occurrences,
            holidays,
            deadlines,
            varies = varies,
            activityPlace = activityPlace,
            onOpen = { occurrence ->
                sheet = SchedulePlaces.target(
                    occurrence,
                    schedules.firstOrNull { it.id == occurrence.scheduleId },
                    activityPlace,
                    today,
                )
            },
        )
    }
}

@Composable
private fun gridColor(): Color = MaterialTheme.colorScheme.outlineVariant

@Composable
private fun MonthHeader(month: YearMonth, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.schedule_cal_month, month.year, month.monthValue),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(onClick = onPrev) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.schedule_cal_prev),
            )
        }
        IconButton(onClick = onNext) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.schedule_cal_next),
            )
        }
    }
}

@Composable
private fun WeekdayRow() {
    val names = stringResource(R.string.schedule_cal_weekdays).split(',')
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        names.forEach {
            Text(
                it,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// 한 주 칸. 칸(숫자 · 선택 · 쉬는 날 · "+n")이 뒤에 깔리고 그 위에 막대가 놓인다. 막대는 눌림을 가로채지 않아 칸이 눌린다
@Composable
private fun WeekRow(
    days: List<LocalDate>,
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate,
    occurrences: List<ExpandedOccurrence>,
    holidays: List<ActivityHoliday>,
    deadlines: List<ScheduleDeadline>,
    onPick: (LocalDate) -> Unit,
) {
    val prefixes = BarPrefixes(
        due = stringResource(R.string.schedule_cal_due_prefix),
        changed = stringResource(R.string.schedule_cal_changed),
        makeup = stringResource(R.string.schedule_cal_makeup),
        cancelled = stringResource(R.string.schedule_cal_legend_cancelled),
    )
    val bars = remember(days, occurrences, deadlines, prefixes) {
        barsOf(days, occurrences, deadlines, prefixes)
    }
    val scale = cellScale()
    val barHeight = BarHeight * scale
    val rowHeight = NumberHeight * scale + (barHeight + BarGap) * MAX_LANES + MoreHeight * scale
    val hidden = IntArray(7)
    bars.filter { it.lane >= MAX_LANES }.forEach { bar ->
        for (col in bar.first..bar.last) hidden[col]++
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(rowHeight)) {
        val cell = maxWidth / 7
        Row(Modifier.fillMaxSize()) {
            days.forEachIndexed { col, day ->
                DayCell(
                    day = day,
                    inMonth = YearMonth.from(day) == month,
                    isToday = day == today,
                    isSelected = day == selected,
                    holiday = holidays.firstOrNull { it.contains(day) },
                    more = hidden[col],
                    summary = summaryOf(day, occurrences, deadlines),
                    onClick = { onPick(day) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        bars.filter { it.lane < MAX_LANES }.forEach { bar ->
            val (fill, content) = barColors(bar.kind)
            val left = if (bar.fromPrev) 0.dp else 2.dp
            val right = if (bar.toNext) 0.dp else 2.dp
            Box(
                Modifier
                    .offset(
                        x = cell * bar.first + left,
                        y = NumberHeight * scale + (barHeight + BarGap) * bar.lane,
                    )
                    .width(cell * (bar.last - bar.first + 1) - left - right)
                    .height(barHeight)
                    .background(fill, barShape(bar))
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    bar.title,
                    modifier = Modifier.padding(horizontal = 4.dp),
                    style = cellStyle(FontWeight.SemiBold),
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (bar.kind == BarKind.Cancelled) {
                        TextDecoration.LineThrough
                    } else {
                        null
                    },
                )
            }
        }
    }
}

private fun barShape(bar: Bar): Shape = RoundedCornerShape(
    topStart = if (bar.fromPrev) 0.dp else 4.dp,
    bottomStart = if (bar.fromPrev) 0.dp else 4.dp,
    topEnd = if (bar.toNext) 0.dp else 4.dp,
    bottomEnd = if (bar.toNext) 0.dp else 4.dp,
)

@Composable
private fun DayCell(
    day: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    holiday: ActivityHoliday?,
    more: Int,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val line = gridColor()
    val dayText = day.parenthesizedText(day)
    // 칸의 읽는 이름: `오늘, 11월 18일 (수), 일정 1개, 바뀐 일정 1개, 과제 마감 1개`(색으로만 가르지 않고 종류별 개수를 읽는다)
    val spoken = listOfNotNull(
        if (isToday) stringResource(R.string.schedule_cal_today) else null,
        dayText,
        if (holiday != null) stringResource(R.string.schedule_cal_holiday) else null,
        summary.ifEmpty { null },
    ).joinToString(", ")
    val scale = cellScale()
    Box(
        modifier
            .fillMaxHeight()
            .background(
                when {
                    isSelected -> colors.primaryContainer
                    holiday != null -> trackFill()
                    else -> Color.Transparent
                },
            )
            .clickable(role = Role.Button, onClick = onClick)
            // 칸 구분선: 오른쪽과 아래만 그어 이웃 칸과 겹쳐 굵어지지 않게 한다(바깥 테두리가 위와 왼쪽을 맡는다)
            .drawBehind {
                val stroke = 0.5.dp.toPx()
                drawLine(line, Offset(size.width, 0f), Offset(size.width, size.height), stroke)
                drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), stroke)
            }
            .semantics {
                contentDescription = spoken
                this.selected = isSelected
            },
    ) {
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 3.dp).size(NumberCircle * scale)
                .background(if (isToday) TealFill else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                day.dayOfMonth.toString(),
                style = cellStyle(FontWeight.Medium),
                // 앞뒤 달 숫자도 투명도를 빼고 보조색(4.5:1 이상)으로 둔다
                color = when {
                    isToday -> OnTealFill
                    inMonth -> colors.onSurface
                    else -> colors.onSurfaceVariant
                },
            )
        }
        if (more > 0) {
            Text(
                stringResource(R.string.schedule_cal_more, more),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp),
                style = cellStyle(FontWeight.SemiBold),
                color = colors.onSurfaceVariant,
            )
        }
    }
}

// 그날 보이는 일정 · 마감을 읽는 글(화면 읽기용): `일정 2개, 바뀐 일정 1개, 보강 1개, 취소된 일정 1개, 과제 마감 1개`. 종류별 개수라 색을 못 봐도 안다
@Composable
private fun summaryOf(
    day: LocalDate,
    occurrences: List<ExpandedOccurrence>,
    deadlines: List<ScheduleDeadline>,
): String {
    val here = occurrences.filter { it.covers(day) }
    val cancelled = here.count { it.cancelled }
    val makeup = here.count { !it.cancelled && it.makeup }
    val changed = here.count { !it.cancelled && !it.makeup && it.changed }
    val plain = here.size - cancelled - makeup - changed
    val deadline = deadlines.count { it.date == day }
    return listOfNotNull(
        if (plain > 0) stringResource(R.string.schedule_cal_spoken_schedule, plain) else null,
        if (changed > 0) stringResource(R.string.schedule_cal_spoken_changed, changed) else null,
        if (makeup > 0) stringResource(R.string.schedule_cal_spoken_makeup, makeup) else null,
        if (cancelled >
            0
        ) {
            stringResource(R.string.schedule_cal_spoken_cancelled, cancelled)
        } else {
            null
        },
        if (deadline > 0) stringResource(R.string.schedule_cal_spoken_deadline, deadline) else null,
    ).joinToString(", ")
}

/** 막대 글 맨 앞에 붙는 종류 이름: 색만으로 바뀜 · 보강 · 취소를 가르지 않는다 */
private data class BarPrefixes(
    val due: String,
    val changed: String,
    val makeup: String,
    val cancelled: String,
)

// 한 주의 막대: 일정(여러 날이면 이어지는 막대, 주를 넘으면 다음 주에서 이어짐)과 과제 마감. 긴 것부터 줄(lane)을 채운다
private fun barsOf(
    days: List<LocalDate>,
    occurrences: List<ExpandedOccurrence>,
    deadlines: List<ScheduleDeadline>,
    prefixes: BarPrefixes,
): List<Bar> {
    val first = days.first()
    val lastDay = days.last()
    val bars = mutableListOf<Bar>()
    occurrences.forEach { occurrence ->
        if (occurrence.lastDate.isBefore(first) || occurrence.date.isAfter(lastDay)) return@forEach
        val from = if (occurrence.date.isBefore(first)) first else occurrence.date
        val to = if (occurrence.lastDate.isAfter(lastDay)) lastDay else occurrence.lastDate
        val kind = when {
            occurrence.cancelled -> BarKind.Cancelled
            occurrence.changed || occurrence.makeup -> BarKind.Changed
            else -> BarKind.Schedule
        }
        val prefix = when {
            occurrence.cancelled -> "${prefixes.cancelled} "
            occurrence.makeup -> "${prefixes.makeup} "
            occurrence.changed -> "${prefixes.changed} "
            else -> ""
        }
        bars += Bar(
            kind,
            prefix + occurrence.title,
            days.indexOf(from),
            days.indexOf(to),
            fromPrev = occurrence.date.isBefore(first),
            toNext = occurrence.lastDate.isAfter(lastDay),
            day = days.subList(days.indexOf(from), days.indexOf(to) + 1),
        )
    }
    deadlines.filter { it.date in days }.forEach { deadline ->
        val col = days.indexOf(deadline.date)
        bars += Bar(
            BarKind.Deadline,
            "${prefixes.due} ${deadline.title}",
            col,
            col,
            fromPrev = false,
            toNext = false,
            day = listOf(deadline.date),
        )
    }
    val sorted = bars.sortedWith(compareBy({ it.first }, { -(it.last - it.first) }))
    val laneEnds = mutableListOf<Int>()
    sorted.forEach { bar ->
        val lane = laneEnds.indexOfFirst { it < bar.first }
        if (lane >= 0) {
            laneEnds[lane] = bar.last
            bar.lane = lane
        } else {
            laneEnds += bar.last
            bar.lane = laneEnds.lastIndex
        }
    }
    return sorted
}

// 범례: 색 막대 견본(일정 · 바뀜 · 보강 · 취소 · 과제 마감)과 쉬는 날 칸 견본
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    FlowRow(
        Modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LegendItem(stringResource(R.string.schedule_cal_legend_schedule), BarKind.Schedule)
        LegendItem(stringResource(R.string.schedule_cal_legend_changed), BarKind.Changed)
        LegendItem(stringResource(R.string.schedule_cal_legend_cancelled), BarKind.Cancelled)
        LegendItem(stringResource(R.string.schedule_cal_legend_deadline), BarKind.Deadline)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                Modifier.size(width = 18.dp, height = 12.dp)
                    .background(trackFill())
                    .border(BorderStroke(0.5.dp, gridColor())),
            )
            LegendText(stringResource(R.string.schedule_cal_holiday))
        }
    }
}

@Composable
private fun LegendItem(label: String, kind: BarKind) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier.size(
                width = 18.dp,
                height = 8.dp,
            ).background(barColors(kind).first, RoundedCornerShape(2.dp)),
        )
        LegendText(label)
    }
}

@Composable
private fun LegendText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// 고른 날의 목록: 쉬는 날 줄 → 일정 줄(시각 · 제목 · 장소 · 취소 · 보강 · 바뀜 배지) → 과제 마감 줄. 없으면 안내 한 줄
@Composable
private fun DayList(
    day: LocalDate,
    today: LocalDate,
    occurrences: List<ExpandedOccurrence>,
    holidays: List<ActivityHoliday>,
    deadlines: List<ScheduleDeadline>,
    varies: Boolean,
    activityPlace: ActivityPlace?,
    onOpen: (ExpandedOccurrence) -> Unit,
) {
    val items = occurrences.filter { it.covers(day) }
    val holiday = holidays.firstOrNull { it.contains(day) }
    val due = deadlines.filter { it.date == day }
    Column(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.schedule_cal_day_title, day.parenthesizedText(today)),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        if (items.isEmpty() && holiday == null && due.isEmpty()) {
            Text(
                stringResource(R.string.schedule_cal_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (holiday != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DearbyBadge(
                    stringResource(R.string.schedule_cal_holiday),
                    kind = DearbyBadgeKind.Outline,
                )
                Text(
                    ActivityLabels.nonEmpty(holiday.name)
                        ?: stringResource(R.string.schedule_cal_holiday_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items.forEach { OccurrenceLine(it, varies, activityPlace) { onOpen(it) } }
        due.forEach { deadline ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.schedule_cal_due_time, deadline.time ?: "23:59"),
                    modifier = Modifier.width(92.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.schedule_cal_due_title, deadline.title),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun OccurrenceLine(
    occurrence: ExpandedOccurrence,
    varies: Boolean,
    activityPlace: ActivityPlace?,
    onOpen: () -> Unit,
) {
    val openLabel = stringResource(R.string.schedule_place_open_sheet)
    Row(
        Modifier.fillMaxWidth().then(
            // 취소한 회차는 열 장소가 없어 눌리지 않는다
            if (occurrence.cancelled) {
                Modifier
            } else {
                Modifier.clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen)
            },
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            timeText(occurrence),
            modifier = Modifier.width(92.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f)) {
            Text(
                occurrence.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (occurrence.cancelled) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textDecoration = if (occurrence.cancelled) TextDecoration.LineThrough else null,
            )
            val where = listOfNotNull(
                if (varies) {
                    // 일정마다 장소가 다르면 활동 장소를 물려받은 줄에도 그 장소 이름을 보인다
                    SchedulePlaces.shortName(SchedulePlaces.resolve(occurrence, activityPlace))
                } else {
                    ActivityLabels.placeLine(occurrence.place)
                },
                if (occurrence.onlineUrl !=
                    null
                ) {
                    stringResource(R.string.schedule_cal_online)
                } else {
                    null
                },
            ).joinToString(" · ")
            if (where.isNotEmpty()) {
                Text(
                    where,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        when {
            occurrence.cancelled ->
                DearbyBadge(
                    stringResource(R.string.schedule_cal_legend_cancelled),
                    kind = DearbyBadgeKind.Destructive,
                )

            occurrence.makeup -> DearbyBadge(stringResource(R.string.schedule_cal_makeup))

            occurrence.changed ->
                DearbyBadge(
                    stringResource(R.string.schedule_cal_changed),
                    kind = DearbyBadgeKind.Mint,
                )
        }
    }
}

// 회차의 시각 글: `19:00 ~ 21:00`, 여러 날이면 끝 날짜도, 시각이 없으면 `하루 종일`
@Composable
private fun timeText(occurrence: ExpandedOccurrence): String {
    val from = occurrence.from
    val to = occurrence.to
    val start = from.time?.clockText()
    val end = to?.time?.clockText()
    return when {
        start == null && to == null -> stringResource(R.string.schedule_cal_all_day)

        to != null && to.date != from.date -> listOfNotNull(
            start ?: stringResource(R.string.schedule_cal_all_day),
            "~ ${to.date.parenthesizedText(from.date)}",
            end,
        ).joinToString(" ")

        start != null && end != null -> "$start ~ $end"

        start != null -> start

        else -> stringResource(R.string.schedule_cal_all_day)
    }
}
