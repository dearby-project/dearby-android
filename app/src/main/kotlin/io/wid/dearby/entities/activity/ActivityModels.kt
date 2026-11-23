package io.wid.dearby.entities.activity

import io.wid.dearby.core.ClockTime
import io.wid.dearby.core.Moment
import io.wid.dearby.entities.program.Program
import io.wid.dearby.shared.lib.toCore
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.util.Locale
import io.wid.dearby.core.RecruitmentStatus as CoreStatus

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

// `yyyy-MM-dd`(연도 네 자리). 메시지에 본문을 싣지 않는다
private fun parseDate(text: String): LocalDate = try {
    text.takeIf(DatePattern::matches)?.let(LocalDate::parse)
} catch (_: DateTimeException) {
    null
}?.takeIf { it.year in 1000..9999 } ?: throw SerializationException("date")

/** 날짜만 있는 칸(반복의 `until` · `skipDates`) */
internal object ActivityDateSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("ActivityDate", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): LocalDate = parseDate(decoder.decodeString())

    override fun serialize(encoder: Encoder, value: LocalDate) =
        encoder.encodeString(value.toString())
}

/** UTC ISO 8601 시각(`2026-11-11T13:06:26.569873Z`) */
internal object ActivityInstantSerializer : KSerializer<Instant> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("ActivityInstant", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Instant = try {
        OffsetDateTime.parse(decoder.decodeString()).toInstant()
    } catch (_: DateTimeException) {
        throw SerializationException("instant")
    }

    override fun serialize(encoder: Encoder, value: Instant) =
        encoder.encodeString(value.toString())
}

/** 대문자 이름 그대로 오는 열거 값. 모르는 값은 [fallback]으로 읽는다 */
internal open class CodeSerializer<T : Enum<T>>(
    name: String,
    private val entries: List<T>,
    private val code: (T) -> String,
    private val fallback: T,
) : KSerializer<T> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor(name, PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): T {
        val text = decoder.decodeString()
        return entries.firstOrNull { code(it) == text } ?: fallback
    }

    override fun serialize(encoder: Encoder, value: T) = encoder.encodeString(code(value))
}

internal object ActivityMomentSerializer : KSerializer<ActivityMoment> {
    override val descriptor: SerialDescriptor = MomentJson.serializer().descriptor

    override fun deserialize(decoder: Decoder): ActivityMoment {
        val raw = MomentJson.serializer().deserialize(decoder)
        val date = parseDate(raw.date)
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

/** 코어에 넘기는 날짜와 시각. 모르는 시각은 채우지 않는다(코어가 마감은 23:59, 시작은 00:00으로 본다) */
fun ActivityMoment.toCore(): Moment = Moment(
    date.toCore(),
    time?.let {
        ClockTime(it.hour, it.minute)
    },
)

/** 코어의 모집 구분. 서버가 늘린 모르는 값은 null이다(줄을 만들지 않는다) */
fun RecruitmentStatus.toCore(): CoreStatus? = when (this) {
    RecruitmentStatus.Open -> CoreStatus.OPEN
    RecruitmentStatus.Upcoming -> CoreStatus.UPCOMING
    RecruitmentStatus.Closed -> CoreStatus.CLOSED
    RecruitmentStatus.Unknown -> null
}

/** 기간 `{from, to}`. 모르는 쪽이 null이다(마감만 공지된 모집, 시작일만 정해진 활동) */
@Serializable
data class ActivityRange(val from: ActivityMoment? = null, val to: ActivityMoment? = null)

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

internal object RecruitmentStatusSerializer : CodeSerializer<RecruitmentStatus>(
    "RecruitmentStatus",
    RecruitmentStatus.entries,
    RecruitmentStatus::code,
    RecruitmentStatus.Unknown,
)

/** 일정의 묶음. 모르는 값은 활동 일정으로 그린다 */
@Serializable(with = SchedulePhaseSerializer::class)
enum class SchedulePhase(val code: String) {
    Selection("SELECTION"),
    Activity("ACTIVITY"),
}

internal object SchedulePhaseSerializer : CodeSerializer<SchedulePhase>(
    "SchedulePhase",
    SchedulePhase.entries,
    SchedulePhase::code,
    SchedulePhase.Activity,
)

/** 선발 단계에서 사용자가 남길 수 있는 결과 선택지(홈과 상세는 그리지 않는다). [kind]는 `PASSED` · `FAILED` · `OTHER` */
@Serializable
data class ScheduleStatusOption(val id: String, val kind: String, val label: String)

/** 반복의 빈도. 모르는 값은 [Unknown]이고 그 일정은 반복을 펼치지 않는다 */
@Serializable(with = RepeatFrequencySerializer::class)
enum class RepeatFrequency(val code: String) {
    Daily("DAILY"),
    Weekly("WEEKLY"),
    Monthly("MONTHLY"),
    Yearly("YEARLY"),

    /** 서버가 값을 늘렸을 때 */
    Unknown("UNKNOWN"),
}

internal object RepeatFrequencySerializer : CodeSerializer<RepeatFrequency>(
    "RepeatFrequency",
    RepeatFrequency.entries,
    RepeatFrequency::code,
    RepeatFrequency.Unknown,
)

// 요일은 `MONDAY`~`SUNDAY` 일곱 개로 정해져 있어 늘지 않는다. 모양이 틀리면 날짜처럼 실패로 본다
internal object WeekdaySerializer : KSerializer<DayOfWeek> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("Weekday", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): DayOfWeek {
        val text = decoder.decodeString()
        return DayOfWeek.entries.firstOrNull { it.name == text }
            ?: throw SerializationException("weekday")
    }

    override fun serialize(encoder: Encoder, value: DayOfWeek) = encoder.encodeString(value.name)
}

/** 매월 · 매년의 날: [day](그달의 15일)나 [nth] · [weekday](셋째 주 토요일, 마지막 주는 -1) 가운데 한쪽만 값이 있다 */
@Serializable
data class RepeatMonthly(
    val day: Int? = null,
    val nth: Int? = null,
    @Serializable(with = WeekdaySerializer::class) val weekday: DayOfWeek? = null,
)

/**
 * 반복 규칙(서버 activity.md "반복"). 시작 날짜가 첫 회차이고 비운 칸은 시작 날짜를 따른다.
 * [until]과 [count]가 둘 다 없으면 끝이 없다. 가까운 회차는 일정의 `occurrences`가 펼쳐 준다
 */
@Serializable
data class ScheduleRepeat(
    val frequency: RepeatFrequency,
    val interval: Int = 1,
    val weekdays: List<
        @Serializable(with = WeekdaySerializer::class)
        DayOfWeek,
        > = emptyList(),
    val monthly: RepeatMonthly? = null,
    val month: Int? = null,
    @Serializable(with = ActivityDateSerializer::class) val until: LocalDate? = null,
    val count: Int? = null,
    val skipDates: List<
        @Serializable(with = ActivityDateSerializer::class)
        LocalDate,
        > =
        emptyList(),
)

/**
 * 펼친 회차 하나. [to]는 일정에 끝이 있을 때만 있다. "이 일정만"으로 고친 회차는 [changed]가 true이고 바꾼 시각이 [from] · [to]에,
 * 바꾼 제목 · 장소 · 접속 링크가 [title] · [place] · [onlineUrl]에 있다(바꾸지 않은 칸은 null이라 일정의 값을 쓴다).
 * 취소한 회차와 쉬는 날의 회차는 목록에 없다(서버 activity.md "쉬는 날과 회차 예외")
 */
@Serializable
data class ScheduleOccurrence(
    val from: ActivityMoment,
    val to: ActivityMoment? = null,
    val changed: Boolean = false,
    val title: String? = null,
    val place: ActivityPlace? = null,
    /** 이 회차만 접속 링크를 바꿨는지. 링크를 볼 수 없는 사람에게는 [onlineUrl]이 null이어도 true일 수 있다 */
    val online: Boolean = false,
    val onlineUrl: String? = null,
)

/**
 * 반복 일정의 회차 하나를 "이 일정만" 고치거나 취소한 것. [date]는 그 회차의 원래 시작 날짜다(날짜는 옮기지 않는다).
 * 취소면 다른 칸이 모두 null이고, 고친 회차는 바꾼 칸만 값이 있다. 시각은 `HH:mm`
 */
@Serializable
data class OccurrenceException(
    @Serializable(with = ActivityDateSerializer::class) val date: LocalDate,
    val cancelled: Boolean = false,
    val title: String? = null,
    val fromTime: String? = null,
    val toTime: String? = null,
    val place: ActivityPlace? = null,
    /** 이 회차의 접속 링크를 바꿨는지. 링크를 볼 수 없는 사람에게는 [onlineUrl]이 null이어도 true일 수 있다 */
    val online: Boolean = false,
    val onlineUrl: String? = null,
) {
    val fromClock: LocalTime? get() = fromTime?.let(::clockOrNull)
    val toClock: LocalTime? get() = toTime?.let(::clockOrNull)
}

private fun clockOrNull(text: String): LocalTime? = try {
    text.takeIf(TimePattern::matches)?.let(LocalTime::parse)
} catch (_: DateTimeException) {
    null
}

/**
 * 일정 한 줄. 날짜가 정해지지 않았으면 [from]이 null이고 [dateLabel](`12월 중`)이 날짜 자리의 글이다.
 * [place] · [onlineUrl]이 둘 다 없으면 활동의 장소를 쓴다(서버가 채우지 않는다).
 * [repeat]는 반복하는 활동 일정에만 있고, [occurrences]는 반복 일정이면 오늘부터 가까운 회차(92일 안, 100개까지), 아니면 null이다.
 * [replaces] · [replacesScheduleId]는 구분 항목의 일정(기본 일정을 대신하는 일정)에만 있다.
 * [makeup]은 반복이 아닌 일정에 붙는 "보강" 표시, [exceptions]는 반복 일정의 회차 예외(날짜 순, 없으면 빈 목록)다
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
    val place: ActivityPlace? = null,
    /** 온라인 일정인지. 링크를 볼 수 없는 사람(확정 전 · 호스트 아님 · 비공개)에게는 [onlineUrl]이 null이어도 true다 */
    val online: Boolean = false,
    /** 온라인 모임 주소(`https`). 볼 수 없는 사람에게는 null */
    val onlineUrl: String? = null,
    val repeat: ScheduleRepeat? = null,
    val occurrences: List<ScheduleOccurrence>? = null,
    val replaces: Int? = null,
    val replacesScheduleId: String? = null,
    val makeup: Boolean = false,
    val exceptions: List<OccurrenceException> = emptyList(),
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
    /** 참가자의 항목을 정하는 방식: `PICK`(골라 담기) · `APPLY`(지원할 때 고름) · `ASSIGN`(호스트가 배정). 빼면 `APPLY` */
    val mode: String = TRACK_MODE_APPLY,
    /** 다른 트랙의 일정 가리기(V71): 켜면 확정된 참가자에게는 공통과 자기 트랙의 것만 온다. 목록 요약에는 없다 */
    val hideOtherTracks: Boolean = false,
)

/** 지원자가 지원하면서 트랙 하나를 고르는 구분(activity.md "구분의 방식") */
const val TRACK_MODE_APPLY = "APPLY"

/** 목록 행의 구분 항목: 이름과 그 항목이 덮어쓴 장소(덮어쓰지 않으면 null)만 */
@Serializable
data class ActivityTrackSummary(val id: String, val name: String, val place: ActivityPlace? = null)

/** 덮어쓰기: null이면 덮어쓰지 않는다(기본값을 따른다). 일정은 비어 있으면 대신하거나 더하는 일정이 없다 */
@Serializable
data class ActivityTrackOverrides(
    val place: ActivityPlace? = null,
    /** 필수 조건 */
    val eligibility: List<String>? = null,
    /** 우대 조건. 필수 조건과 따로 덮어쓴다 */
    val preferredEligibility: List<String>? = null,
    val fee: String? = null,
    val benefits: List<String>? = null,
    val period: ActivityRange? = null,
    val schedules: List<ActivitySchedule> = emptyList(),
)

/** 상세의 구분 항목: 기본값을 덮어쓰는 값을 그대로 가진다. 고른 항목으로 정하는 값은 화면이 해석한다 */
@Serializable
data class ActivityTrack(
    val id: String,
    val name: String,
    val overrides: ActivityTrackOverrides = ActivityTrackOverrides(),
    /** 트랙별 정원(V71, "지원할 때 고름" 구분의 항목만). 없으면 null. 확정된 수는 공개 응답에 없다 */
    val capacity: Int? = null,
    /** 정원이 찼는지(활동 한 건에만, 서버 #277). 찼으면 신청할 때 고를 수 없다(그래도 서버가 409 `TRACK_FULL`로 지킨다) */
    val full: Boolean? = null,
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
    /**
     * 발견 목록(`GET /v1/discover/activities`)의 줄에만 온다: 내가 이 활동에 "열리면 알림"을 걸었는지.
     * 토큰 없이 불렀거나 다른 목록이면 null이다
     */
    val recruitmentAlert: Boolean? = null,
    /** 위치로 거른 목록(`near` · `nearOrganizationId`)의 줄에만 온다: 기준점에서 가장 가까운 위치까지의 거리(km, 소수 첫째 자리) */
    val distanceKm: Double? = null,
)

/** 발견 목록의 한 쪽. [nextCursor]는 다음 쪽을 읽는 값(뜻을 읽지 않고 그대로 돌려보낸다), 마지막 쪽이면 null이다 */
@Serializable
data class DiscoverPage(
    val items: List<ActivitySummary>,
    val nextCursor: String? = null,
    val totalCount: Int = 0,
)

/**
 * 분야(`GET /v1/fields?recruiting=true`): 그 분야로 거른 발견 목록이 비지 않는 분야만 온다(지난 시리즈만 있는 분야 포함).
 * [programCount]는 그 목록의 줄 수(지난 시리즈 포함), [recruitingProgramCount]는 그 가운데 모집 중 · 예정인 수다(서버가 안 주면 null)
 */
@Serializable
data class Field(
    val id: String,
    val name: String,
    val programCount: Int = 0,
    val recruitingProgramCount: Int? = null,
)

@Serializable
data class FieldList(val items: List<Field> = emptyList())

/** 참여 방식(서버 activity.md "참여 방식"). 모르는 값은 [Unknown]이고 화면은 [External]처럼 다룬다 */
@Serializable(with = JoinModeSerializer::class)
enum class JoinMode(val code: String) {
    /** 바깥 신청 링크(`applyUrl`)로 지원한다 */
    External("EXTERNAL"),

    /** 앱에서 바로 참여한다 */
    Instant("INSTANT"),

    /** 앱에서 신청하고 개설자가 승인 · 거절한다 */
    Approval("APPROVAL"),

    /** 서버가 값을 늘렸을 때 */
    Unknown("UNKNOWN"),
}

internal object JoinModeSerializer : CodeSerializer<JoinMode>(
    "JoinMode",
    JoinMode.entries,
    JoinMode::code,
    JoinMode.Unknown,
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
    /** 자격의 필수 조건 */
    val eligibility: List<String> = emptyList(),
    /** 자격의 우대 조건 */
    val preferredEligibility: List<String> = emptyList(),
    val fee: String? = null,
    val benefits: List<String> = emptyList(),
    val schedules: List<ActivitySchedule> = emptyList(),
    /** 접속 링크를 모두에게 공개하는 활동인지(화면에는 쓰지 않는다) */
    val onlineLinksPublic: Boolean = false,
    val trackGroups: List<ActivityTrackGroup<ActivityTrack>> = emptyList(),
    val recruitmentStatus: RecruitmentStatus,
    val program: Program,
    val joinMode: JoinMode = JoinMode.External,
    /** 정원(앱 참여에만). 없으면 제한 없음 */
    val capacity: Int? = null,
    /** 최소 인원(앱 참여에만) */
    val minParticipants: Int? = null,
    /** 개설자가 모집을 닫은 시각. 닫았으면 [recruitmentStatus]가 `CLOSED`다 */
    @Serializable(with = ActivityInstantSerializer::class) val closedAt: Instant? = null,
    /** 이 활동이 고른 관련 활동(activity.md "관련 활동"). 없거나 열리지 않으면 null */
    val related: RelatedActivity? = null,
)

/**
 * 관련 활동: [kind]가 `ACTIVITY`면 회차 하나, `SERIES`면 시리즈 전체이고 [activity]는 그 시리즈의 지금 회차(없으면 null).
 * [sameHost]가 false면 다른 호스트(회원)가 연 연결이다
 */
@Serializable
data class RelatedActivity(
    val kind: String,
    val series: Program? = null,
    val activity: ActivitySummary? = null,
    val sameHost: Boolean = true,
) {
    val isSeries: Boolean get() = kind == "SERIES"
}

/** 이 활동(이나 시리즈)을 관련 활동으로 고른 활동 하나 */
@Serializable
data class RelatingActivity(
    val activity: ActivitySummary,
    val kind: String = "ACTIVITY",
    val sameHost: Boolean = true,
)

@Serializable
data class RelatingActivities(
    val items: List<RelatingActivity> = emptyList(),
    val totalCount: Int = 0,
)

/** `GET /v1/activities`의 한 쪽. [totalCount]는 쪽과 관계없는 조건에 맞는 활동 수다 */
@Serializable
data class ActivityPage(val items: List<ActivitySummary>, val totalCount: Int)
