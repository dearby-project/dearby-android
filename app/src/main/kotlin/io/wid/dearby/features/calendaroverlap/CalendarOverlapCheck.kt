package io.wid.dearby.features.calendaroverlap

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.ActivityHoliday
import io.wid.dearby.entities.activity.ActivityTimeline
import io.wid.dearby.entities.calendar.CalendarOverlap
import io.wid.dearby.entities.calendar.OverlapItem
import io.wid.dearby.entities.calendar.OverlapPlan
import io.wid.dearby.entities.calendar.OverlapResult
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.lib.openAppSettings
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.dearbySheetOutline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

private sealed interface OverlapUi {
    data class Done(val result: OverlapResult, val now: Instant) : OverlapUi

    /** 비교할 회차가 없다(권한을 묻지 않는다). [datesHidden]이면 트랙을 고르기 전이라 날짜가 없다 */
    data class Nothing(val datesHidden: Boolean) : OverlapUi

    data object Denied : OverlapUi

    data object Failed : OverlapUi
}

/**
 * "내 캘린더와 겹치는지 보기" 단추와 결과 시트(계약 "내 캘린더와 겹치는지 보기"). 활동 상세의 일정 카드와 활동의 시간표 화면에 둔다.
 * 누를 때 처음으로 캘린더 읽기 권한(`READ_CALENDAR`)을 묻는다. 거절하면(다시 묻지 않음 포함) 시트가 설정에서 켜는 방법을 알려 주고
 * 앱 정보 설정을 연다. 비교는 이 기기 안에서만 하고 서버로 보내거나 저장하지 않는다. 겹쳐도 지원 · 담기를 막지 않는다.
 * [timeline]은 일정 카드가 쓰는 것이라 비교 대상은 카드가 보이는 일정(공통 일정과 고른 트랙의 일정)과 같다.
 * 비교할 회차가 없으면 권한을 묻지 않고 "비교할 일정이 없어요"를 보인다. 트랙을 고르기 전이라 날짜가 없으면 "트랙을 먼저 골라 주세요"와
 * (트랙 고르기 시트를 열 수 있는 곳이면, [onChooseTrack]) `트랙 고르기`
 */
@Composable
fun CalendarOverlapButton(
    activity: Activity,
    timeline: ActivityTimeline,
    holidays: List<ActivityHoliday>,
    modifier: Modifier = Modifier,
    onChooseTrack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val memory = remember { CalendarPermissionMemory(context) }
    var ui by remember { mutableStateOf<OverlapUi?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun run(plan: OverlapPlan, now: Instant) {
        busy = true
        scope.launch {
            ui = try {
                OverlapUi.Done(DeviceCalendar.compare(context, plan), now)
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                // 권한을 그 사이 거둔 경우
                OverlapUi.Denied
            } catch (_: Exception) {
                OverlapUi.Failed
            } finally {
                busy = false
            }
        }
    }

    // 권한을 묻는 동안 쓸 계획(누른 시각의 것)
    var pending by remember { mutableStateOf<Pair<OverlapPlan, Instant>?>(null) }
    val request = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        memory.markAsked()
        val asked = pending
        pending = null
        if (granted && asked != null) run(asked.first, asked.second) else ui = OverlapUi.Denied
    }
    DearbyOutlineButton(
        onClick = {
            val now = Instant.now()
            val plan = CalendarOverlap.plan(activity, timeline, holidays, now)
            val allowed =
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
                    PackageManager.PERMISSION_GRANTED
            when {
                plan.spans.isEmpty() -> ui = OverlapUi.Nothing(plan.datesHidden)

                allowed -> run(plan, now)

                else -> {
                    pending = plan to now
                    request.launch(Manifest.permission.READ_CALENDAR)
                }
            }
        },
        enabled = !busy,
        modifier = modifier.fillMaxWidth(),
    ) {
        Icon(
            Icons.Outlined.EventAvailable,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            stringResource(R.string.calendar_overlap_button),
            modifier = Modifier.padding(start = 8.dp),
        )
    }
    ui?.let { current ->
        OverlapSheet(
            current,
            onDismiss = { ui = null },
            onChooseTrack = onChooseTrack?.let { choose ->
                {
                    ui = null
                    choose()
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverlapSheet(ui: OverlapUi, onDismiss: () -> Unit, onChooseTrack: (() -> Unit)?) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = dearbySheetOutline(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = DearbySpacing.gutter)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.calendar_overlap_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            when (ui) {
                is OverlapUi.Done -> ResultBody(ui)

                is OverlapUi.Nothing -> NothingBody(ui.datesHidden, onChooseTrack)

                OverlapUi.Denied -> DeniedBody()

                OverlapUi.Failed -> Text(
                    stringResource(R.string.calendar_overlap_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                stringResource(R.string.calendar_overlap_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            )
        }
    }
}

// 권한을 거절했다: 설정에서 켜는 방법과 앱 정보 설정으로 가는 단추
@Composable
private fun DeniedBody() {
    val context = LocalContext.current
    Text(
        stringResource(R.string.calendar_overlap_denied_title),
        style = MaterialTheme.typography.titleLarge,
    )
    Text(
        stringResource(R.string.calendar_overlap_denied_message),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    DearbyButton(
        onClick = { context.openAppSettings() },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) { Text(stringResource(R.string.calendar_overlap_open_settings)) }
}

// 비교할 일정이 없다. 트랙을 고르기 전이라면 고르기를 안내한다
@Composable
private fun NothingBody(datesHidden: Boolean, onChooseTrack: (() -> Unit)?) {
    val title = if (datesHidden) {
        R.string.calendar_overlap_choose_track
    } else {
        R.string.calendar_overlap_nothing
    }
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleLarge,
    )
    if (datesHidden && onChooseTrack != null) {
        DearbyButton(
            onClick = onChooseTrack,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) { Text(stringResource(R.string.timeline_choose)) }
    }
}

@Composable
private fun ResultBody(ui: OverlapUi.Done) {
    val result = ui.result
    val today = seoulToday(ui.now)
    if (result.overlapped == 0) {
        Text(
            stringResource(R.string.calendar_overlap_none),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            stringResource(R.string.calendar_overlap_compared, result.compared),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Text(
        stringResource(R.string.calendar_overlap_summary, result.compared, result.overlapped),
        style = MaterialTheme.typography.titleLarge,
    )
    // 겹치는 날마다: 그날 겹친 활동 일정, 겹친 내 일정(제목 · 시간)
    result.days.forEach { day ->
        DearbyGroupHeader(day.date.parenthesizedText(today))
        DearbyGroup {
            val rows = day.occurrences.map { it to R.string.calendar_overlap_kind_activity } +
                day.events.map { it to R.string.calendar_overlap_kind_mine }
            rows.forEachIndexed { index, (item, kind) ->
                if (index > 0) DearbyGroupDivider()
                ItemRow(item, kind, day.date, today)
            }
        }
    }
}

@Composable
private fun ItemRow(item: OverlapItem, kind: Int, day: LocalDate, today: LocalDate) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .padding(start = DearbySpacing.rowInset, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            item.title.ifEmpty { stringResource(R.string.calendar_overlap_untitled) },
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            stringResource(
                R.string.calendar_overlap_row_meta,
                timeText(item, day, today),
                stringResource(kind),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// 서울 시각. 그날 안이면 `18:00 – 20:00`(길이 없으면 시작만, 하루 종일이면 `종일`), 다른 날에 걸치면 그 쪽에 날짜를 붙인다
@Composable
private fun timeText(item: OverlapItem, day: LocalDate, today: LocalDate): String {
    val start = Instant.ofEpochMilli(item.span.start).atZone(SeoulZone)
    val end = Instant.ofEpochMilli(item.span.end).atZone(SeoulZone)
    val midnight = LocalTime.MIDNIGHT
    if (item.span.end > item.span.start && start.toLocalTime() == midnight &&
        end.toLocalTime() == midnight
    ) {
        val last = end.toLocalDate().minusDays(1)
        val allDay = stringResource(R.string.calendar_overlap_all_day)
        return if (last == start.toLocalDate()) {
            allDay
        } else {
            "${start.toLocalDate().parenthesizedText(
                today,
            )} – ${last.parenthesizedText(today)} $allDay"
        }
    }
    val from = if (start.toLocalDate() == day) {
        start.toLocalTime().clockText()
    } else {
        "${start.toLocalDate().parenthesizedText(today)} ${start.toLocalTime().clockText()}"
    }
    return when {
        item.span.end <= item.span.start -> from

        end.toLocalDate() == start.toLocalDate() -> "$from – ${end.toLocalTime().clockText()}"

        else -> "$from – ${end.toLocalDate().parenthesizedText(
            today,
        )} ${end.toLocalTime().clockText()}"
    }
}
