package io.wid.dearby.entities.activity

import io.wid.dearby.entities.program.Program
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

// 활동 API의 모양(서버 activity.md). 날짜는 서울 달력의 `yyyy-MM-dd`, 시각은 `HH:mm`이고 시각을 모르면 null이다.
// 모양이 틀린 날짜 · 시각은 읽지 않고 실패로 본다(서버가 형식을 먼저 막으므로 오지 않는다).
// 열거 값은 서버가 늘려도 목록 전체가 깨지지 않게 모르는 값을 따로 받는다

/**
 * 날짜와 시각. 서버가 모르는 시각을 채우지 않으므로 [time]이 null일 수 있다
 * (마감을 23:59로, 시작을 00:00으로 보는 것은 화면의 표시 규칙이다)
 */
@Serializable(with = ActivityMomentSerializer::class)
data class ActivityMoment(val date: LocalDate, val time: LocalTime? = null)

@Serializable
private class MomentJson(val date: String, val time: String? = null)

private val DatePattern = Regex("""\d{4}-\d{2}-\d{2}""")
private val TimePattern = Regex("""\d{2}:\d{2}""")

internal object ActivityMomentSerializer : KSerializer<ActivityMoment> {
    override val descriptor: SerialDescriptor = MomentJson.serializer().descriptor

    override fun deserialize(decoder: Decoder): ActivityMoment {
        val raw = MomentJson.serializer().deserialize(decoder)
        // 메시지에 본문을 싣지 않는다
        val date = try {
            raw.date.takeIf(DatePattern::matches)?.let(LocalDate::parse)
        } catch (_: DateTimeException) {
            null
        }?.takeIf { it.year in 1000..9999 } ?: throw SerializationException("date")
        val time = raw.time?.let { text ->
            try {
                text.takeIf(TimePattern::matches)?.let(LocalTime::parse)
            } catch (_: DateTimeException) {
                null
            } ?: throw SerializationException("time")
        }
        return ActivityMoment(date, time)
    }

    override fun serialize(encoder: Encoder, value: ActivityMoment) {
        val time = value.time?.let { String.format(Locale.ROOT, "%02d:%02d", it.hour, it.minute) }
        MomentJson.serializer().serialize(encoder, MomentJson(value.date.toString(), time))
    }
}

/** 기간 `{from, to}`. 모르는 쪽이 null이다(마감만 공지된 모집, 시작일만 정해진 활동) */
@Serializable
data class ActivityRange(val from: ActivityMoment? = null, val to: ActivityMoment? = null) {
    val isEmpty: Boolean get() = from == null && to == null
}

/** 장소. 칸이 모두 선택이다. [short]는 목록 행의 장소 줄에 쓰는 짧은 꼴(`서울 관악구`) */
@Serializable
data class ActivityPlace(
    val name: String? = null,
    val address: String? = null,
    val short: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
)

/** 모집 상태(서버 activity.md "모집 상태"). 서버가 요청 시각의 서울 시각으로 정한다 */
@Serializable(with = RecruitmentStatusSerializer::class)
enum class RecruitmentStatus(val code: String) {
    Open("OPEN"),
    Upcoming("UPCOMING"),
    Closed("CLOSED"),

    /** 서버가 값을 늘렸을 때 */
    Unknown("UNKNOWN"),
}

internal object RecruitmentStatusSerializer : KSerializer<RecruitmentStatus> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("RecruitmentStatus", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): RecruitmentStatus {
        val text = decoder.decodeString()
        return RecruitmentStatus.entries.firstOrNull { it.code == text }
            ?: RecruitmentStatus.Unknown
    }

    override fun serialize(encoder: Encoder, value: RecruitmentStatus) =
        encoder.encodeString(value.code)
}

/** 일정의 묶음. 모르는 값은 활동 일정으로 그린다 */
@Serializable(with = SchedulePhaseSerializer::class)
enum class SchedulePhase(val code: String) {
    Selection("SELECTION"),
    Activity("ACTIVITY"),
}

internal object SchedulePhaseSerializer : KSerializer<SchedulePhase> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("SchedulePhase", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): SchedulePhase {
        val text = decoder.decodeString()
        return SchedulePhase.entries.firstOrNull { it.code == text } ?: SchedulePhase.Activity
    }

    override fun serialize(encoder: Encoder, value: SchedulePhase) =
        encoder.encodeString(value.code)
}

/** 선발 단계에서 사용자가 남길 수 있는 결과 선택지(홈과 상세는 그리지 않는다). [kind]는 `PASSED` · `FAILED` · `OTHER` */
@Serializable
data class ScheduleStatusOption(val id: String, val kind: String, val label: String)

/**
 * 일정 한 줄. 날짜가 정해지지 않았으면 [from]이 null이고 [dateLabel](`12월 중`)이 날짜 자리의 글이다.
 * [replaces] · [replacesScheduleId]는 구분 항목의 일정(기본 일정을 대신하는 일정)에만 있다
 */
@Serializable
data class ActivitySchedule(
    val id: String,
    val phase: SchedulePhase,
    val title: String,
    val from: ActivityMoment? = null,
    val to: ActivityMoment? = null,
    val dateLabel: String? = null,
    val statusOptions: List<ScheduleStatusOption> = emptyList(),
    val replaces: Int? = null,
    val replacesScheduleId: String? = null,
)

// 구분(캠퍼스 · 트랙)

/**
 * 구분 묶음. 목록([ActivityTrackSummary])과 상세([ActivityTrack])가 항목의 모양만 다르다.
 * [label]은 분류(`TRACK` · `FIELD` · `JOB_FAMILY` · `REGION` · `CUSTOM`)이고 화면 글은 [name]이다.
 * [icon]이 없거나 모르는 값이면 `FORK`로 그린다
 */
@Serializable
data class ActivityTrackGroup<T>(
    val id: String,
    val label: String,
    val name: String,
    val icon: String? = null,
    val tracks: List<T>,
)

/** 목록 행의 구분 항목: 이름과 그 항목이 덮어쓴 장소(덮어쓰지 않으면 null)만 */
@Serializable
data class ActivityTrackSummary(val id: String, val name: String, val place: ActivityPlace? = null)

/** 덮어쓰기: null이면 덮어쓰지 않는다(기본값을 따른다). 일정은 비어 있으면 대신하거나 더하는 일정이 없다 */
@Serializable
data class ActivityTrackOverrides(
    val place: ActivityPlace? = null,
    val eligibility: List<String>? = null,
    val fee: String? = null,
    val benefits: List<String>? = null,
    val period: ActivityRange? = null,
    val schedules: List<ActivitySchedule> = emptyList(),
)

/** 상세의 구분 항목: 기본값을 덮어쓰는 값을 그대로 가진다. 고르기와 해석은 활동 상세의 구분 이슈가 한다 */
@Serializable
data class ActivityTrack(
    val id: String,
    val name: String,
    val overrides: ActivityTrackOverrides = ActivityTrackOverrides(),
)

// 활동

/**
 * 공개 목록의 활동 한 줄(`GET /v1/activities`의 `items`): 행에 보이는 만큼만 온다.
 * 일정 · 자격 · 참여비 · 혜택 · 링크는 없다(상세에서 받는다)
 */
@Serializable
data class ActivitySummary(
    val id: String,
    val programId: String,
    val name: String,
    val recruitment: ActivityRange = ActivityRange(),
    val period: ActivityRange = ActivityRange(),
    val place: ActivityPlace? = null,
    val trackGroups: List<ActivityTrackGroup<ActivityTrackSummary>> = emptyList(),
    val recruitmentStatus: RecruitmentStatus,
    val program: Program,
)

/** 활동 한 건(`GET /v1/activities/{id}`). 관리 화면용 `trackConflicts`는 읽지 않는다 */
@Serializable
data class Activity(
    val id: String,
    val programId: String,
    val name: String,
    val recruitment: ActivityRange = ActivityRange(),
    val period: ActivityRange = ActivityRange(),
    val place: ActivityPlace? = null,
    /** 신청 링크(`https`) */
    val applyUrl: String? = null,
    /** 공식 안내(`https`) */
    val officialUrl: String? = null,
    val eligibility: List<String> = emptyList(),
    val fee: String? = null,
    val benefits: List<String> = emptyList(),
    val schedules: List<ActivitySchedule> = emptyList(),
    val trackGroups: List<ActivityTrackGroup<ActivityTrack>> = emptyList(),
    val recruitmentStatus: RecruitmentStatus,
    val program: Program,
)

/** `GET /v1/activities`의 한 쪽. [totalCount]는 쪽과 관계없는 조건에 맞는 활동 수다 */
@Serializable
data class ActivityPage(val items: List<ActivitySummary>, val totalCount: Int)
