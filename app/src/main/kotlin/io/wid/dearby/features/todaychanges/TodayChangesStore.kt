package io.wid.dearby.features.todaychanges

import io.wid.dearby.entities.activity.ActivityApi
import io.wid.dearby.entities.activity.ActivityHoliday
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.myactivity.MyActivityStatus
import io.wid.dearby.entities.timetable.TimetableApi
import io.wid.dearby.entities.timetable.TimetableBlock
import io.wid.dearby.shared.lib.SeoulZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 오늘 걸친 쉬는 날 하나와 그 활동 */
data class HolidayNote(
    val activityId: String,
    val activityName: String,
    val holiday: ActivityHoliday,
)

/** 홈의 "오늘의 변경"(계약 02 "Live 카드"): 오늘 걸친 쉬는 날(시작 순)과 오늘 취소된 회차. [date]는 받은 날(서울) */
data class TodayChanges(
    val date: LocalDate? = null,
    val holidays: List<HolidayNote> = emptyList(),
    val cancelled: List<TimetableBlock> = emptyList(),
) {
    val isEmpty: Boolean get() = holidays.isEmpty() && cancelled.isEmpty()
}

/**
 * 홈의 "오늘의 변경"을 받는다(웹 `TodaySection` · `useHolidaysIn`과 같은 재료): 쉬는 날은 확정 참가 중이고 반복 일정이 있는 내 활동마다
 * `GET /v1/activities/{id}/holidays`에서 오늘에 걸친 것, 취소한 회차는 내 시간표(`GET /v1/timetables/me`)의 오늘 칸 가운데 `cancelled`인 것이다.
 * 받는 중에는 비어 있고(자리 없음), 한쪽을 못 받으면 그쪽은 보이던 것을 둔다. 로그아웃하면 [clear]로 비운다
 */
class TodayChangesStore(
    private val timetable: TimetableApi,
    private val activities: ActivityApi,
    private val mine: MyActivityApi,
    private val scope: CoroutineScope,
) {
    private val _changes = MutableStateFlow(TodayChanges())
    val changes: StateFlow<TodayChanges> = _changes.asStateFlow()

    // 로그아웃 뒤에 늦게 오는 답이 상태를 되살리지 않게 세대로 맞춘다
    private var generation = 0

    fun refresh() {
        val started = ++generation
        scope.launch {
            val today = LocalDate.now(SeoulZone)
            val cancelled = async { runCatching { cancelledOn(today) }.rethrowCancellation() }
            val holidays = async { runCatching { holidaysOn(today) }.rethrowCancellation() }
            val newCancelled = cancelled.await()
            val newHolidays = holidays.await()
            if (started != generation) return@launch
            _changes.value = _changes.value.let { old ->
                val sameDay = old.date == today
                TodayChanges(
                    today,
                    newHolidays.getOrNull() ?: old.holidays.takeIf { sameDay }.orEmpty(),
                    newCancelled.getOrNull() ?: old.cancelled.takeIf { sameDay }.orEmpty(),
                )
            }
        }
    }

    fun clear() {
        generation++
        _changes.value = TodayChanges()
    }

    private suspend fun cancelledOn(today: LocalDate): List<TimetableBlock> =
        timetable.myTimetable(today, today).blocks.filter { it.cancelled }

    private suspend fun holidaysOn(today: LocalDate): List<HolidayNote> = coroutineScope {
        mine.history().filterIsInstance<MyActivity>()
            .filter { item ->
                item.status == MyActivityStatus.Participating &&
                    item.resolved.schedules.any { it.repeat != null }
            }
            .map { item ->
                async {
                    // 한 활동을 못 받아도 나머지는 보인다
                    runCatching { activities.holidays(item.activityId) }.rethrowCancellation()
                        .getOrDefault(emptyList())
                        .filter { it.contains(today) }
                        .map { HolidayNote(item.activityId, item.activity.name, it) }
                }
            }
            .awaitAll().flatten().sortedBy { it.holiday.from }
    }

    private fun <T> Result<T>.rethrowCancellation(): Result<T> {
        exceptionOrNull()?.let { if (it is CancellationException) throw it }
        return this
    }
}
