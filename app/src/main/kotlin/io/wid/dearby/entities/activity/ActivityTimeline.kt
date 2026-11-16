package io.wid.dearby.entities.activity

import kotlinx.serialization.Serializable

// 활동의 타임라인(서버 participation.md "선발 단계 묶기" · "선발 과정 selection" · "활동의 타임라인"). 웹 · iOS와 같은 모양

/** 단계 안의 일정 하나(진행 일시 · 발표). 날짜를 가렸으면(datesHidden) [from] · [to] · [dateLabel]이 모두 null이다 */
@Serializable
data class StageStep(
    val scheduleId: String,
    val title: String = "",
    val from: ActivityMoment? = null,
    val to: ActivityMoment? = null,
    val dateLabel: String? = null,
)

/** 내 진행 상태. 모르는 값은 [Unknown](남은 단계처럼 그린다) */
@Serializable(with = StageStatusSerializer::class)
enum class StageStatus(val code: String) {
    Passed("PASSED"),
    Current("CURRENT"),
    Upcoming("UPCOMING"),
    Failed("FAILED"),
    Unknown("UNKNOWN"),
}

/** 선발 단계 하나: 진행 일정들([steps])과 발표([announcement]). [status]는 지원함으로 담은 내 구분일 때만 있다 */
@Serializable
data class SelectionStage(
    val id: String,
    val name: String,
    val steps: List<StageStep> = emptyList(),
    val announcement: StageStep? = null,
    val status: StageStatus? = null,
)

/** 지금 단계에서 다음에 올 날짜: 지나지 않은 첫 진행 일정(`STEP`), 없으면 발표(`ANNOUNCEMENT`) */
@Serializable
data class SelectionNext(
    val kind: String,
    val scheduleId: String? = null,
    val at: ActivityMoment,
) {
    val isAnnouncement: Boolean get() = kind == "ANNOUNCEMENT"
}

@Serializable
data class TimelineSelection(
    val stages: List<SelectionStage> = emptyList(),
    val currentStageId: String? = null,
    /** 지금 단계의 진행 일정이 모두 지나 발표만 남았는지 */
    val awaitingResult: Boolean = false,
    val next: SelectionNext? = null,
)

@Serializable
data class TrackChoiceTrack(val id: String, val name: String)

/** 일정이 갈려 골라야 하는 구분과 그 항목 */
@Serializable
data class TrackChoiceGroup(
    val id: String,
    val label: String = "",
    val name: String,
    val icon: String? = null,
    val tracks: List<TrackChoiceTrack> = emptyList(),
)

@Serializable
data class TrackChoice(
    /** 이 활동의 일정이 구분에 따라 갈리는지 */
    val required: Boolean = false,
    val groups: List<TrackChoiceGroup> = emptyList(),
    /** 이번 응답을 계산한 항목(묶음 순서) */
    val trackIds: List<String> = emptyList(),
    /** 내 참가 기록이 고른 구분. 담지 않았거나 토큰이 없으면 null */
    val myTrackIds: List<String>? = null,
    /** 이번 응답이 내 구분으로 계산한 것인지 */
    val mine: Boolean = false,
)

/** 활동 상세의 선발 과정 카드와 일정 카드의 재료(`GET /v1/activities/{id}/timeline?trackIds=`) */
@Serializable
data class ActivityTimeline(
    val activityId: String,
    val trackChoice: TrackChoice = TrackChoice(),
    /** 갈리는 구분을 다 고르지 않아 날짜를 주지 않았다(단계 이름만 온다) */
    val datesHidden: Boolean = false,
    val selection: TimelineSelection = TimelineSelection(),
    /** 고른 구분으로 해석한 활동 기간(개강 · 수료). 날짜를 가렸으면 null */
    val period: ActivityRange? = null,
    /** 고른 구분으로 해석한 활동 일정(phase ACTIVITY). 날짜를 가렸으면 빈 목록 */
    val schedules: List<ActivitySchedule> = emptyList(),
)

// 서버가 상태를 늘려도 읽히게 모르는 값은 Unknown으로 받는다
internal object StageStatusSerializer : CodeSerializer<StageStatus>(
    "StageStatus",
    StageStatus.entries,
    StageStatus::code,
    StageStatus.Unknown,
)
