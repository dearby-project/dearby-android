package io.wid.dearby.views.timetable

import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.SchedulePlaces
import io.wid.dearby.entities.timetable.TimetableItem

/** 시간표 칸 · 줄의 글 */
internal object TimetableLabels {
    /** 트랙 자리: 붙은 트랙 이름들, 공통 항목이면 표시 이름(`KEYNOTE`)이나 [common] */
    fun trackLine(item: TimetableItem, columns: List<TrackColumn>, common: String): String? {
        if (item.isBreak) return null
        val names = columns.filter { it.id in item.trackIds }.map { it.name }
        if (names.isNotEmpty()) return names.joinToString(" · ")
        return ActivityLabels.nonEmpty(item.label) ?: if (item.trackIds.isEmpty()) common else null
    }

    /** 장소 · 발표자 줄(격자는 트랙을 열이 말하므로 [includeTrack]을 끈다) */
    fun subLine(
        item: TimetableItem,
        columns: List<TrackColumn>,
        includeTrack: Boolean,
        common: String = "",
    ): String? = listOfNotNull(
        if (includeTrack) trackLine(item, columns, common) else ActivityLabels.nonEmpty(item.label),
        SchedulePlaces.shortName(item.place),
        item.speakers.takeIf { it.isNotEmpty() }?.joinToString(", ") { it.name },
    ).joinToString(" · ").ifEmpty { null }

    /** 알약 글: 트랙(또는 공통 이름) · 장소 */
    fun pillText(item: TimetableItem, columns: List<TrackColumn>, common: String): String? =
        listOfNotNull(
            trackLine(item, columns, common),
            SchedulePlaces.shortName(item.place),
        ).joinToString(" · ").ifEmpty { null }

    /** 발표자 줄: 이름 · 소속 */
    fun speakerLine(item: TimetableItem): String? = item.speakers.joinToString(", ") {
        listOfNotNull(it.name, ActivityLabels.nonEmpty(it.affiliation)).joinToString(" · ")
    }.ifEmpty { null }
}
