package io.wid.dearby.entities.timetable

import io.wid.dearby.entities.activity.ActivityDateSerializer
import io.wid.dearby.entities.activity.ActivityMoment
import io.wid.dearby.entities.activity.ActivityPlace
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime

// 시간표(서버 timetable.md). 항목의 시각은 "며칠째의 몇 시"(`{day, time}`)이고 `startAt` · `endAt`이 날짜로 옮긴 값이다

/** 전체 시간의 시작 날짜에서 [day]일째의 [time](`HH:mm`) */
@Serializable
data class DayTime(val day: Int = 0, val time: String) {
    val clock: LocalTime? get() = runCatching { LocalTime.parse(time) }.getOrNull()

    /** 0일째 00:00부터 센 분 */
    val minutes: Int get() = day * MINUTES_PER_DAY + (clock?.let { it.hour * 60 + it.minute } ?: 0)
}

@Serializable
data class Speaker(
    val name: String,
    val affiliation: String? = null,
    val bio: String? = null,
    val imageUrl: String? = null,
)

@Serializable
data class ItemPart(
    val title: String,
    val description: String? = null,
    val speakers: List<Speaker> = emptyList(),
)

/** 시간표 항목 하나. [kind]는 `ITEM` · `BREAK`(쉬는 시간: 제목과 시각만) */
@Serializable
data class TimetableItem(
    val id: String,
    val kind: String = "ITEM",
    val title: String,
    val description: String? = null,
    val start: DayTime,
    val end: DayTime,
    val startAt: ActivityMoment? = null,
    val endAt: ActivityMoment? = null,
    val place: ActivityPlace? = null,
    val online: Boolean = false,
    val onlineUrl: String? = null,
    val trackIds: List<String> = emptyList(),
    /** 골라 담는 항목인지 */
    val pickable: Boolean = false,
    val picked: Boolean = false,
    val tags: List<String> = emptyList(),
    /** 공통 항목에서 트랙 이름 자리에 보일 글(`KEYNOTE`) */
    val label: String? = null,
    val audience: String? = null,
    val speakers: List<Speaker> = emptyList(),
    val parts: List<ItemPart> = emptyList(),
    val sourceUrl: String? = null,
) {
    val isBreak: Boolean get() = kind == "BREAK"
}

/** 전체 시간 하나(활동 기간이나 일정 하나)와 그 항목들 */
@Serializable
data class TimetableSection(
    val scheduleId: String? = null,
    val title: String? = null,
    val from: ActivityMoment? = null,
    val to: ActivityMoment? = null,
    val items: List<TimetableItem> = emptyList(),
)

/** "전체" 보기(`GET /v1/activities/{id}/timetable`). [view]는 호스트가 고른 기본 보기(`GRID` · `LIST`) */
@Serializable
data class Timetable(
    val activityId: String,
    val view: String = "LIST",
    val tags: List<String> = emptyList(),
    /** 보는 사람이 확정된 참가자인지. true면 "내 일정"이 있고 담을 수 있다 */
    val participant: Boolean = false,
    val pickedCount: Int = 0,
    val sections: List<TimetableSection> = emptyList(),
)

/**
 * 내 일정의 한 줄. [type]이 `ITEM`이면 [item]이 있고, `CHOICE`면 고를 것이 남은 시간대라 [count]만 있다
 * (고르는 화면이 아닌 곳에는 고를 항목의 제목을 싣지 않는다, 계약)
 */
@Serializable
data class TimetableEntry(
    val type: String,
    val start: DayTime? = null,
    val end: DayTime? = null,
    val startAt: ActivityMoment? = null,
    val endAt: ActivityMoment? = null,
    val item: TimetableItem? = null,
    val overlapping: Boolean? = null,
    val count: Int? = null,
) {
    val isChoice: Boolean get() = type == "CHOICE"
}

/** 칸이 시작하는 날의 쉬는 날(반복이 아닌 일정 · 활동 기간의 칸만) */
@Serializable
data class BlockHoliday(
    @Serializable(with = ActivityDateSerializer::class) val from: LocalDate,
    @Serializable(with = ActivityDateSerializer::class) val to: LocalDate? = null,
    val name: String? = null,
)

/**
 * 전체 시간 한 칸(내 일정 · 내 시간표 · 오늘 카드가 같은 모양). 회차 예외(서버 timetable.md "회차 예외"): [changed]면 "이 일정만"
 * 고친 회차이고 바꾼 값은 이미 [title] · [from] · [to] · [place] · [onlineUrl]에 들어 있다([changedFields]가 바꾼 칸 이름).
 * [cancelled]면 취소한 회차(내 시간표에만 온다, 시각 · 제목은 일정 그대로), [makeup]이면 보강 일정, [holiday]는 칸이 시작하는 날의
 * 쉬는 날이다
 */
@Serializable
data class TimetableBlock(
    val activityId: String,
    val activityName: String? = null,
    val scheduleId: String? = null,
    val title: String? = null,
    val from: ActivityMoment? = null,
    val to: ActivityMoment? = null,
    val place: ActivityPlace? = null,
    val onlineUrl: String? = null,
    val overlapping: Boolean = false,
    val entries: List<TimetableEntry> = emptyList(),
    val changed: Boolean = false,
    val changedFields: List<String> = emptyList(),
    val cancelled: Boolean = false,
    val makeup: Boolean = false,
    val holiday: BlockHoliday? = null,
)

@Serializable
data class MySchedule(
    val activityId: String,
    val pickedCount: Int = 0,
    val blocks: List<TimetableBlock> = emptyList(),
)

@Serializable
data class MyTimetable(
    val from: String? = null,
    val to: String? = null,
    val blocks: List<TimetableBlock> = emptyList(),
)

/** 홈의 "오늘" 카드 하나. [state]는 `BEFORE` · `LIVE` · `ENDED` */
@Serializable
data class TodayCard(
    val block: TimetableBlock,
    val state: String,
    val current: TimetableEntry? = null,
    val next: TimetableEntry? = null,
) {
    val live: Boolean get() = state == "LIVE"
}

@Serializable
data class TodayCards(val date: String? = null, val cards: List<TodayCard> = emptyList())

@Serializable
data class PickResult(
    val itemId: String,
    val picked: Boolean = true,
    /** 겹치는 공통 · 내 트랙 항목(대신 뺀 것은 들지 않는다) */
    val overlapItemIds: List<String> = emptyList(),
    /** 같은 전체 시간에서 시간이 겹쳐 서버가 대신 뺀, 내가 담았던 골라 담기 항목 */
    val replacedItemIds: List<String> = emptyList(),
)

/** 시간표 조회 · 담기(서버 timetable.md). 조회는 로그인 없이도 되고, 토큰이 있으면 내 담기와 참가 여부가 붙는다 */
class TimetableApi(private val api: ApiClient) {
    suspend fun timetable(activityId: String): Timetable {
        require(isUuid(activityId))
        return api.get("/v1/activities/$activityId/timetable")
    }

    /** 내 일정. 확정된 참가자가 아니면(409 `NOT_PARTICIPANT`) null */
    suspend fun mine(activityId: String): MySchedule? {
        require(isUuid(activityId))
        return try {
            api.get("/v1/activities/$activityId/timetable/mine")
        } catch (e: ApiException) {
            if (e.status == 409) null else throw e
        }
    }

    /**
     * 골라 담는 항목을 담는다. 같은 전체 시간에서 시간이 겹치는 담은 항목은 서버가 한 번에 빼고([PickResult.replacedItemIds]),
     * [PickResult.overlapItemIds]가 있으면 공통 · 내 트랙 항목과 겹친다
     */
    suspend fun pick(itemId: String): PickResult {
        require(isUuid(itemId))
        return api.put("/v1/timetable-picks/$itemId")
    }

    /** 뺀다. [restore]가 있으면 "되돌리기": 그 항목을 빼고 [restore]의 항목을 같은 요청에서 다시 담는다 */
    suspend fun unpick(itemId: String, restore: List<String> = emptyList()) {
        require(isUuid(itemId))
        require(restore.all(::isUuid))
        val query = if (restore.isEmpty()) {
            emptyMap()
        } else {
            mapOf("restore" to restore.joinToString(","))
        }
        api.delete("/v1/timetable-picks/$itemId", query = query)
    }

    /** [from]부터 [to]까지(그날 포함, 31일까지) 확정된 참가자인 모든 활동의 칸 */
    suspend fun myTimetable(from: LocalDate, to: LocalDate): MyTimetable = api.get(
        "/v1/timetables/me",
        mapOf("from" to from.toString(), "to" to to.toString()),
    )

    suspend fun today(): TodayCards = api.get("/v1/timetables/me/today")
}

const val MINUTES_PER_DAY = 24 * 60
