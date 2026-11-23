package io.wid.dearby.entities.activity

import io.wid.dearby.shared.lib.webUrlOrNull
import java.time.LocalDate

// 일정(회차)마다 다른 장소(계약 02 "장소와 온라인", 서버 캘린더 내보내기 `CalendarEntries.kt`와 같은 물려받기 규칙).
// 서버는 물려받기를 해 주지 않아서 클라이언트가 한다:
//   회차 장소 = 회차 장소 ?: 일정 장소 ?: (회차 · 일정에 접속 링크가 없을 때만) 활동 장소

/** 일정 상세 시트에 보일 일정 하나 · 회차 하나 */
data class ScheduleSheetTarget(
    val title: String,
    /** 날짜 · 시각 글(반복 일정이면 반복 규칙 글) */
    val whenText: String?,
    /** 그 일정의 장소. 온라인이거나 장소가 없으면 null */
    val place: ActivityPlace?,
    val online: Boolean,
    /** 일정 카드가 이미 보여 주는 접속 링크(그 조건 그대로) */
    val linkUrl: String? = null,
)

/** 장소 목록의 한 장소: 같은 장소의 일정 수와 그 장소에서 열리는 일정 줄 */
data class PlaceGroup(
    val key: String,
    val place: ActivityPlace,
    val count: Int,
    val entries: List<PlaceEntry>,
)

/** 장소 시트의 일정 줄: 제목과 날짜 · 시각 글 */
data class PlaceEntry(val title: String, val whenText: String?)

object SchedulePlaces {
    /** 일정 줄에 보이는 장소 이름: 이름, 없으면 짧은 꼴, 없으면 주소 */
    fun shortName(place: ActivityPlace?): String? = ActivityLabels.nonEmpty(place?.name)
        ?: ActivityLabels.nonEmpty(place?.short)
        ?: ActivityLabels.nonEmpty(place?.address)

    /** 같은 장소를 묶는 열쇠: 이름 + 주소(공백을 다듬어). 둘 다 없으면 장소가 아니다 */
    fun key(place: ActivityPlace?): String? {
        val name = ActivityLabels.nonEmpty(place?.name)
        val address = ActivityLabels.nonEmpty(place?.address)
        if (name == null && address == null) {
            // 이름 · 주소가 없고 짧은 꼴만 있어도 줄에는 보이므로 그것으로 묶는다
            return ActivityLabels.nonEmpty(place?.short)?.let { "||$it" }
        }
        return "${name.orEmpty()}|${address.orEmpty()}"
    }

    /** 장소가 비어 있지 않은지 */
    private fun filled(place: ActivityPlace?): ActivityPlace? = place?.takeIf { key(it) != null }

    /** 일정이 온라인인지(접속 링크가 있는지) */
    fun isOnline(onlineUrl: String?): Boolean = ActivityLabels.nonEmpty(onlineUrl) != null

    /** 온라인인지: 서버가 알린 [online]이거나 링크가 있을 때(링크를 볼 수 없는 사람에게는 링크만 null이다) */
    fun isOnline(online: Boolean, onlineUrl: String?): Boolean = online || isOnline(onlineUrl)

    /** 일정이 온라인인지 */
    fun isOnline(schedule: ActivitySchedule): Boolean =
        isOnline(schedule.online, schedule.onlineUrl)

    /**
     * 회차 · 일정의 장소. [own]이 회차에서 바꾼 장소, [schedulePlace]가 일정의 장소다.
     * 둘 다 없고 온라인이 아니면 [activityPlace](고른 구분으로 해석한 활동 장소)를 쓴다
     */
    fun resolve(
        own: ActivityPlace?,
        schedulePlace: ActivityPlace?,
        online: Boolean,
        activityPlace: ActivityPlace?,
    ): ActivityPlace? = filled(own) ?: filled(schedulePlace)
        ?: if (online) null else filled(activityPlace)

    /** 일정(반복이면 일정 자체)의 장소 */
    fun resolve(schedule: ActivitySchedule, activityPlace: ActivityPlace?): ActivityPlace? =
        resolve(null, schedule.place, isOnline(schedule.online, schedule.onlineUrl), activityPlace)

    /** 펼친 회차의 장소(펼친 회차의 [ExpandedOccurrence.place]는 이미 회차 → 일정 순이다) */
    fun resolve(occurrence: ExpandedOccurrence, activityPlace: ActivityPlace?): ActivityPlace? =
        resolve(occurrence.place, null, occurrence.online, activityPlace)

    /**
     * 일정들의 실제 장소를 같은 장소끼리 묶는다(온라인만인 일정은 뺀다). 일정 수는 일정 단위로 세고(반복 일정은 1개),
     * 장소가 바뀐 회차는 그 회차의 장소 쪽에 1을 더한다. 일정 수 많은 순, 같으면 처음 나온 순
     */
    fun groups(
        schedules: List<ActivitySchedule>,
        activityPlace: ActivityPlace?,
        today: LocalDate,
    ): List<PlaceGroup> {
        class Acc(val place: ActivityPlace) {
            var count = 0
            val entries = mutableListOf<PlaceEntry>()
        }

        val byKey = linkedMapOf<String, Acc>()
        fun add(place: ActivityPlace?, entry: PlaceEntry) {
            val key = key(place) ?: return
            val acc = byKey.getOrPut(key) { Acc(place!!) }
            acc.count++
            acc.entries += entry
        }
        schedules.forEach { schedule ->
            val own = resolve(schedule, activityPlace)
            add(own, PlaceEntry(schedule.title, whenText(schedule, today)))
            if (schedule.repeat == null) return@forEach
            schedule.exceptions.filter { !it.cancelled }.forEach { exception ->
                val changed = filled(exception.place) ?: return@forEach
                if (key(changed) == key(own)) return@forEach
                add(
                    changed,
                    PlaceEntry(
                        ActivityLabels.nonEmpty(exception.title) ?: schedule.title,
                        exceptionWhen(schedule, exception, today),
                    ),
                )
            }
        }
        return byKey.entries.withIndex()
            .sortedWith(compareBy({ -it.value.value.count }, { it.index }))
            .map { (_, entry) ->
                PlaceGroup(entry.key, entry.value.place, entry.value.count, entry.value.entries)
            }
    }

    /** 일정마다 장소가 다른 활동인지: 실제 장소가 둘 이상 */
    fun varies(groups: List<PlaceGroup>): Boolean = groups.size >= 2

    /** 일정 상세 시트의 대상(일정 하나) */
    fun target(
        schedule: ActivitySchedule,
        activityPlace: ActivityPlace?,
        today: LocalDate,
    ): ScheduleSheetTarget = ScheduleSheetTarget(
        title = schedule.title,
        whenText = whenText(schedule, today),
        place = resolve(schedule, activityPlace),
        online = isOnline(schedule.online, schedule.onlineUrl),
        linkUrl = webUrlOrNull(schedule.onlineUrl),
    )

    /** 일정 상세 시트의 대상(펼친 회차 하나). 일정 카드가 보여 주는 접속 링크는 일정 것이라 회차가 바꾸지 않았을 때만 보인다 */
    fun target(
        occurrence: ExpandedOccurrence,
        schedule: ActivitySchedule?,
        activityPlace: ActivityPlace?,
        today: LocalDate,
    ): ScheduleSheetTarget = ScheduleSheetTarget(
        title = occurrence.title,
        whenText = ActivityLabels.rangeText(occurrence.from, occurrence.to, today),
        place = resolve(occurrence, activityPlace),
        online = occurrence.online,
        linkUrl = if (schedule != null && occurrence.onlineUrl == schedule.onlineUrl) {
            webUrlOrNull(occurrence.onlineUrl)
        } else {
            null
        },
    )

    private fun whenText(schedule: ActivitySchedule, today: LocalDate): String? =
        if (schedule.repeat != null) {
            ActivityTimelineLabels.repeatText(schedule)
        } else {
            ActivityLabels.scheduleWhen(schedule, today)
        }

    // 바뀐 회차 줄의 날짜 글: `12월 24일 (목) 19:00 ~ 21:00`(바꾼 시각이 없으면 일정의 시각)
    private fun exceptionWhen(
        schedule: ActivitySchedule,
        exception: OccurrenceException,
        today: LocalDate,
    ): String? {
        val start = exception.fromClock ?: schedule.from?.time
        val end = exception.toClock ?: schedule.to?.time
        val length = schedule.from?.date?.let { from ->
            schedule.to?.date?.let { java.time.temporal.ChronoUnit.DAYS.between(from, it) }
        } ?: 0L
        return ActivityLabels.rangeText(
            ActivityMoment(exception.date, start),
            schedule.to?.let { ActivityMoment(exception.date.plusDays(length), end) },
            today,
        )
    }
}
