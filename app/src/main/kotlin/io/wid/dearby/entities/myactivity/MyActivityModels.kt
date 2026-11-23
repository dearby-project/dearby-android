package io.wid.dearby.entities.myactivity

import io.wid.dearby.entities.activity.ActivityMoment
import io.wid.dearby.entities.activity.ActivityPlace
import io.wid.dearby.entities.activity.ActivityRange
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.SchedulePhase
import io.wid.dearby.entities.activity.ScheduleRepeat
import io.wid.dearby.entities.activity.ScheduleStatusOption
import io.wid.dearby.shared.lib.SeoulZone
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.DateTimeException
import java.time.LocalDate

// 내 활동 API의 모양(서버 participation.md "내 활동(응답 하나)"). 상태 · 다음 일정 · 날짜는 저장한 값이 아니라
// 응답을 만든 시각의 계산 결과다. 열거 값은 서버가 늘려도 목록 전체가 깨지지 않게 모르는 값을 따로 받는다

/** 담은 방식. 내 활동 목록에는 지원함 · 찜만 오고, 캘린더에만 넣은 활동은 한 건 조회에만 나온다 */
@Serializable(with = SaveTypeSerializer::class)
enum class SaveType(val code: String) {
    Applied("APPLIED"),
    Bookmarked("BOOKMARKED"),
    CalendarOnly("CALENDAR_ONLY"),
    Unknown("UNKNOWN"),
}

/** 화면 상태. 캘린더에만 넣은 활동은 null이고, 모르는 값이면 [Unknown]이라 행은 상태 글리프 없이 그린다 */
@Serializable(with = MyActivityStatusSerializer::class)
enum class MyActivityStatus(val code: String) {
    Participating("PARTICIPATING"),
    Waiting("WAITING"),
    Selecting("SELECTING"),

    /** 호스트가 연 활동에 "참여했어요"로 낸 참여 확인 요청이 대기 중(서버 #296). 선발 단계에 서지 않는다 */
    AwaitingConfirmation("AWAITING_CONFIRMATION"),
    Bookmarked("BOOKMARKED"),
    Ended("ENDED"),
    Unknown("UNKNOWN"),
}

/** 선발 진행. 지원함으로 담은 활동에만 있다 */
@Serializable(with = SelectionStatusSerializer::class)
enum class SelectionStatus(val code: String) {
    Failed("FAILED"),
    Remaining("REMAINING"),
    Done("DONE"),
    Unknown("UNKNOWN"),
}

/** 끝난 까닭([MyActivityStatus.Ended]일 때만). 둘 다면 [Failed]다 */
@Serializable(with = EndReasonSerializer::class)
enum class EndReason(val code: String) {
    Failed("FAILED"),
    PeriodOver("PERIOD_OVER"),
    Unknown("UNKNOWN"),
}

/** 앱 안에서 참여를 받는 활동의 신청 상태. 없으면(null) 본인 기록이다 */
@Serializable(with = ApprovalStatusSerializer::class)
enum class ApprovalStatus(val code: String) {
    Pending("PENDING"),
    Approved("APPROVED"),
    Rejected("REJECTED"),
    Unknown("UNKNOWN"),
}

/** 다음 일정의 종류 */
@Serializable(with = NextTypeSerializer::class)
enum class NextType(val code: String) {
    RecruitmentStart("RECRUITMENT_START"),
    RecruitmentEnd("RECRUITMENT_END"),
    Schedule("SCHEDULE"),
    PeriodStart("PERIOD_START"),
    PeriodEnd("PERIOD_END"),
    Unknown("UNKNOWN"),
}

/**
 * 지나지 않은 것 가운데 가장 이른 일정. [at]은 그 일정의 시작(마감 · 끝은 그 날짜와 시각)이고 시각을 모르면 null이다.
 * [scheduleId]는 [NextType.Schedule]일 때만 있고 [MyActivityResolved.schedules]의 한 줄을 가리킨다
 */
@Serializable
data class NextSchedule(val type: NextType, val scheduleId: String? = null, val at: ActivityMoment)

/** 그 일정에 내가 남긴 결과. [kind]는 `PASSED` · `FAILED` · `OTHER`, [label]은 그 선택지의 지금 이름이다 */
@Serializable
data class ScheduleRecord(
    val statusOptionId: String,
    val kind: String,
    val label: String,
    val recordedAt: String? = null,
)

/** 고른 구분으로 해석한 일정 한 줄. 공개 상세의 일정에 내가 남긴 [record]가 붙는다(지원함일 때만) */
@Serializable
data class MyActivitySchedule(
    val id: String,
    val phase: SchedulePhase,
    val title: String,
    val from: ActivityMoment? = null,
    val to: ActivityMoment? = null,
    val dateLabel: String? = null,
    val statusOptions: List<ScheduleStatusOption> = emptyList(),
    val record: ScheduleRecord? = null,
    /** 반복 일정이면 그 규칙(쉬는 날이 회차를 바꾸는 활동인지 가린다) */
    val repeat: ScheduleRepeat? = null,
)

/** 고른 구분으로 해석한 값(서버 activity.md "해석 규칙"). 고르지 않았으면 활동의 기본값 그대로다 */
@Serializable
data class MyActivityResolved(
    val place: ActivityPlace? = null,
    val eligibility: List<String> = emptyList(),
    val preferredEligibility: List<String> = emptyList(),
    val fee: String? = null,
    val benefits: List<String> = emptyList(),
    val period: ActivityRange = ActivityRange(),
    val schedules: List<MyActivitySchedule> = emptyList(),
)

/**
 * 내 활동 목록의 한 줄. 활동을 담은 기록([MyActivity])이거나, 목록에 없는 지난 활동을 본인이 적은 개인 기록([PersonalActivity],
 * 서버 participation.md "등록 요청과 개인 기록", `kind: PERSONAL`)이다. 개인 기록은 `activityId` · `activity`가 null이라 같은 모양으로
 * 읽을 수 없어 `kind`로 갈라 읽는다(모르는 값은 활동으로 읽는다)
 */
@Serializable(with = MyActivityItemSerializer::class)
sealed interface MyActivityItem {
    /** 참여 이력의 날짜(서울). 개인 기록은 시작 달 1일이다 */
    val date: LocalDate

    /** 목록의 열쇠: 활동 id나 개인 기록(요청) id */
    val rowKey: String
}

internal object MyActivityItemSerializer :
    JsonContentPolymorphicSerializer<MyActivityItem>(MyActivityItem::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<MyActivityItem> =
        if (element.jsonObject["kind"]?.jsonPrimitive?.content == PERSONAL_KIND) {
            PersonalActivity.serializer()
        } else {
            MyActivity.serializer()
        }
}

const val PERSONAL_KIND = "PERSONAL"

/** 개인 기록이 고른 조직(조직이 지워졌으면 서버가 null로 보내고 이름만 남는다) */
@Serializable
data class PersonalOrganization(val id: String, val name: String)

/**
 * 개인 기록의 값(서버 participation.md "내 활동"의 `personal`). [id]는 등록 요청의 id(고치기 · 지우기), [from] · [to]는 `yyyy-MM`이고
 * [to]가 없으면 아직 하는 중이다. [requestStatus]는 `PENDING`(운영자가 보기 전) · `REJECTED`(반려, 까닭은 [reason])다
 */
@Serializable
data class PersonalRecord(
    val id: String,
    val name: String,
    val organization: PersonalOrganization? = null,
    val organizationName: String? = null,
    val kind: String,
    val from: String,
    val to: String? = null,
    val url: String? = null,
    val completed: Boolean = false,
    val requestStatus: String? = null,
    val reason: String? = null,
) {
    /** 보여 줄 조직 이름: 고른 조직의 지금 이름, 없으면 적은 글 */
    val organizationLabel: String? get() = organization?.name ?: organizationName

    val rejected: Boolean get() = requestStatus == "REJECTED"
}

/** 개인 기록 한 줄. 화면은 활동 대신 [personal]의 이름 · 조직 · 종류 · 기간으로 행을 그린다 */
@Serializable
data class PersonalActivity(
    val personal: PersonalRecord,
    @Serializable(with = IsoDateSerializer::class) override val date: LocalDate,
    val status: MyActivityStatus? = null,
    val savedAt: String? = null,
    val completion: Completion? = null,
) : MyActivityItem {
    override val rowKey: String get() = personal.id
}

/**
 * 내 활동 한 건. 행은 이것 하나로 그린다(종류 · 썸네일 · 조직은 [activity], 상태는 [status], 달력 줄은 [next],
 * 장소 줄은 [resolved]). [savedAt]은 offset이 붙은 ISO 8601 시각 그대로이고, [date]는 참여 이력의 날짜다
 */
@Serializable
data class MyActivity(
    val activityId: String,
    val saveType: SaveType,
    val trackIds: List<String> = emptyList(),
    val savedAt: String? = null,
    val status: MyActivityStatus? = null,
    val selectionStatus: SelectionStatus? = null,
    val endReason: EndReason? = null,
    val currentStageId: String? = null,
    val next: NextSchedule? = null,
    @Serializable(with = IsoDateSerializer::class) override val date: LocalDate,
    val resolved: MyActivityResolved = MyActivityResolved(),
    val approvalStatus: ApprovalStatus? = null,
    val activity: ActivitySummary,
    /** 수료(participation.md "수료"). 참가자가 아니거나 수료가 아니면 null */
    val completion: Completion? = null,
    /** 팀으로 낸 신청이면 그 팀(서버 team.md "팀으로 지원하기"). 개인 신청 · 활동 안에서 든 팀은 null */
    val teamId: String? = null,
    /**
     * 호스트가 연 활동에 "참여했어요"로 낸 참여 확인 요청인지(participation.md "참여했어요"). 상태는 [approvalStatus]이고
     * `PENDING`이면 "확인 기다리는 중"이다
     */
    val confirmationRequest: Boolean = false,
    val requestedCompletion: Boolean = false,
    /** 수집한 활동에 "참여했어요"를 누른 때(본인 기록의 참가 확정). 없으면 null */
    val attendedAt: String? = null,
    /** 앱 참여 신청이 아닌 본인 기록인지(화면의 "본인이 기록함") */
    val selfRecorded: Boolean = false,
) : MyActivityItem {
    override val rowKey: String get() = activityId
}

/** 수료 표시: 호스트가 표시했거나(`HOST`) 수집한 활동에서 본인이 남겼다(`SELF`, 화면은 "본인이 기록함") */
@Serializable
data class Completion(val completedAt: String, val recordedBy: String = "HOST") {
    val selfRecorded: Boolean get() = recordedBy == "SELF"

    /** 수료한 날(서울). 모양이 틀리면 null */
    val date: LocalDate?
        get() = runCatching {
            java.time.OffsetDateTime.parse(completedAt).atZoneSameInstant(SeoulZone).toLocalDate()
        }.getOrNull()
}

/** `GET /v1/my-activities`의 한 쪽. [totalCount]는 쪽과 관계없는 조건에 맞는 수다 */
@Serializable
data class MyActivityPage(val items: List<MyActivityItem>, val totalCount: Int) {
    /** 담은 활동만(개인 기록은 뺀다): 홈의 묶음처럼 활동으로만 그리는 곳이 쓴다 */
    val activities: List<MyActivity> get() = items.filterIsInstance<MyActivity>()
}

/**
 * `GET /v1/profiles/me/activities`: 프로필 활동 탭의 두 섹션(시안 ㉗-a). 둘 다 참가자인 활동만이다.
 * [participating]은 참여 중 · 대기 중(다음 일정이 가까운 순), [past]는 활동 기간이 끝난 것(끝난 날이 최근인 순)
 */
@Serializable
data class ProfileActivities(
    val participating: List<MyActivityItem> = emptyList(),
    val past: List<MyActivityItem> = emptyList(),
) {
    /** 활동으로 담은 것만(개인 기록은 뺀다): 만난 곳 후보처럼 활동이 있어야 하는 곳이 쓴다 */
    val participatingActivities: List<MyActivity>
        get() = participating.filterIsInstance<MyActivity>()

    val pastActivities: List<MyActivity> get() = past.filterIsInstance<MyActivity>()
}

// 열거 직렬화: 서버의 대문자 이름을 읽고, 모르는 값은 Unknown으로 받는다

internal abstract class CodedEnumSerializer<T : Enum<T>>(
    name: String,
    private val entries: List<T>,
    private val unknown: T,
    private val code: (T) -> String,
) : KSerializer<T> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor(name, PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): T {
        val text = decoder.decodeString()
        return entries.firstOrNull { code(it) == text } ?: unknown
    }

    override fun serialize(encoder: Encoder, value: T) = encoder.encodeString(code(value))
}

internal object SaveTypeSerializer : CodedEnumSerializer<SaveType>(
    "SaveType",
    SaveType.entries,
    SaveType.Unknown,
    SaveType::code,
)

internal object MyActivityStatusSerializer : CodedEnumSerializer<MyActivityStatus>(
    "MyActivityStatus",
    MyActivityStatus.entries,
    MyActivityStatus.Unknown,
    MyActivityStatus::code,
)

internal object SelectionStatusSerializer : CodedEnumSerializer<SelectionStatus>(
    "SelectionStatus",
    SelectionStatus.entries,
    SelectionStatus.Unknown,
    SelectionStatus::code,
)

internal object EndReasonSerializer : CodedEnumSerializer<EndReason>(
    "EndReason",
    EndReason.entries,
    EndReason.Unknown,
    EndReason::code,
)

internal object ApprovalStatusSerializer : CodedEnumSerializer<ApprovalStatus>(
    "ApprovalStatus",
    ApprovalStatus.entries,
    ApprovalStatus.Unknown,
    ApprovalStatus::code,
)

internal object NextTypeSerializer : CodedEnumSerializer<NextType>(
    "NextType",
    NextType.entries,
    NextType.Unknown,
    NextType::code,
)

/** 서울 달력의 `yyyy-MM-dd`. 모양이 틀린 날짜는 읽지 않고 실패로 본다(본문을 메시지에 싣지 않는다) */
internal object IsoDateSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("IsoDate", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): LocalDate {
        val text = decoder.decodeString()
        // 연도는 네 자리만 받는다(활동 일정의 날짜와 같은 규칙)
        return try {
            LocalDate.parse(text).takeIf { it.year in 1000..9999 }
        } catch (_: DateTimeException) {
            null
        } ?: throw SerializationException("date")
    }

    override fun serialize(encoder: Encoder, value: LocalDate) =
        encoder.encodeString(value.toString())
}
