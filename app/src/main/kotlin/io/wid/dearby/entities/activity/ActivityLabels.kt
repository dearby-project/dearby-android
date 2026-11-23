package io.wid.dearby.entities.activity

import io.wid.dearby.core.ScheduleLine
import io.wid.dearby.core.discoverLine
import io.wid.dearby.core.feedLine
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.shared.lib.EndOfDay
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.StartOfDay
import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.lib.ddayWithWhat
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.lib.toCore
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale

/** 구분 줄 하나: 묶음의 아이콘 키 · 이름 · 항목 이름들 */
data class TrackLine(val id: String, val icon: String?, val name: String, val values: String)

/** 날짜 소제목 하나와 그 아래 활동. 기준 날짜가 없는 활동은 소제목 없는 묶음([day]가 null)이다 */
data class DayGroup(
    val day: LocalDate?,
    val items: List<ActivitySummary>,
    /** 모집 예정 묶음인가(날짜가 시작 날짜다). 같은 날짜의 마감 묶음과 가른다 */
    val upcoming: Boolean = false,
)

/** 목록 행과 상세 머리의 글(시안 ① 행 규칙, ③ ④ 상세 머리). 모두 서울 달력 기준이고 now를 받는 순수 함수다 */
object ActivityLabels {
    const val RECRUITMENT = "모집"
    const val PLACE = "장소"

    // 목록 행

    /**
     * 행의 일정 줄. 글자는 코어가 정한다(`label` · `value` · `remaining` · `spoken`을 받은 그대로 놓는다):
     * 날짜 소제목 아래(홈 · 전체 목록 · 프로그램 화면)는 `feedLine`(`모집` · `23:59 마감`), 소제목이 없는 목록(발견 · 검색 결과,
     * [discover])은 `discoverLine`(`모집 마감` · `D-8`, `모집 시작` · `12월 1일 (화)` · `D-15`). 모집이 끝난 활동은
     * `활동 종료`나 `모집 마감`이다. 줄을 두지 않을 때와 모르는 모집 상태는 null
     */
    fun rowLine(activity: ActivitySummary, now: Instant, discover: Boolean): ScheduleLine? {
        val status = activity.recruitmentStatus.toCore() ?: return null
        val from = activity.recruitment.from?.toCore()
        val to = activity.recruitment.to?.toCore()
        val periodEnd = activity.period.to?.date?.toCore()
        return if (discover) {
            discoverLine(status, from, to, periodEnd, now.epochSecond)
        } else {
            feedLine(status, from, to, periodEnd, now.epochSecond)
        }
    }

    /**
     * 행의 장소 줄. 장소를 덮어쓰는 구분 항목이 있으면 `캠퍼스별로 달라요`(묶음이 여럿이면 `캠퍼스·트랙별로 달라요`),
     * 없으면 활동의 짧은 장소(없으면 장소 이름, 주소)
     */
    fun rowPlace(activity: ActivitySummary): String? {
        val varying = ActivityChoices.groupsChangingPlace(activity)
        if (varying.isNotEmpty()) return varying.joinToString("·") + "별로 달라요"
        return placeLine(activity.place)
    }

    /** 내 주변 · 조직 주변 목록의 거리 글자: `1.2km`(서버가 소수 첫째 자리로 준다) */
    fun distance(km: Double): String = String.format(Locale.ROOT, "%.1fkm", km)

    /** 장소 한 줄: 짧은 꼴, 없으면 이름, 없으면 주소 */
    fun placeLine(place: ActivityPlace?): String? =
        nonEmpty(place?.short) ?: nonEmpty(place?.name) ?: nonEmpty(place?.address)

    /** 행의 구분 줄: 묶음마다 한 줄(이름 굵게 + 항목 이름). 항목이 없는 묶음은 줄을 만들지 않는다 */
    fun rowTrackLines(activity: ActivitySummary): List<TrackLine> =
        activity.trackGroups.filter { it.tracks.isNotEmpty() }.map { group ->
            TrackLine(
                group.id,
                group.icon,
                group.name,
                group.tracks.joinToString(" · ") {
                    it.name
                },
            )
        }

    /** 행 하나를 화면 읽기로 읽는 글: 제목 → 모집 → 장소 → 구분 → 조직 · 프로그램 → 종류 */
    fun rowSpoken(activity: ActivitySummary, now: Instant, discover: Boolean): String {
        val parts = mutableListOf(activity.name)
        rowLine(activity, now, discover)?.let { parts += it.spoken }
        rowPlace(activity)?.let { parts += "$PLACE $it" }
        activity.distanceKm?.let { parts += "거리 ${distance(it)}" }
        rowTrackLines(activity).forEach { parts += "${it.name} ${it.values}" }
        parts += hostLine(activity.program)
        ProgramKind.label(activity.program.kind)?.let { parts += it }
        return parts.joinToString(", ")
    }

    /** `조직 · 프로그램`. 주최 이름이 없으면 프로그램 이름만 */
    fun hostLine(program: Program): String =
        program.hostName?.let { "$it · ${program.name}" } ?: program.name

    // 날짜 소제목으로 묶기

    /**
     * 서버 순서를 지키며 같은 날짜끼리 한 묶음으로 모은다: 열린 활동은 마감 날짜, 모집 예정은 시작 날짜.
     * 쪽 사이에 활동이 옮겨 같은 날짜가 떨어져 와도 한 묶음이 되도록 이어 받은 전체 목록으로 묶는다
     */
    fun groupByDay(items: List<ActivitySummary>, status: RecruitmentStatus?): List<DayGroup> {
        // 모집 중과 모집 예정을 이은 목록([status]가 null)은 줄의 상태를 따르고, 같은 날짜라도 마감과 시작은 따로 묶는다
        val groups = LinkedHashMap<Pair<Boolean, LocalDate?>, MutableList<ActivitySummary>>()
        for (item in items) {
            val upcoming = (status ?: item.recruitmentStatus) == RecruitmentStatus.Upcoming
            val moment = if (upcoming) item.recruitment.from else item.recruitment.to
            groups.getOrPut(upcoming to moment?.date) { mutableListOf() } += item
        }
        return groups.map { (key, list) -> DayGroup(key.second, list, key.first) }
    }

    // 상세 머리

    /**
     * 모집 줄의 값(앞의 `모집`은 따로): 마감만 알면 `11월 9일 (월) 17:00 마감`, 시작만 알면 `… 00:00 시작`,
     * 양쪽을 알면 `10월 14일 (수) ~ 11월 8일 (일) 23:59`. 시각이 없는 마감은 23:59, 시작은 00:00으로 채워 보인다
     */
    fun recruitmentText(recruitment: ActivityRange, today: LocalDate): String? {
        val from = recruitment.from
        val to = recruitment.to
        return when {
            from == null && to == null -> null

            to == null -> "${from!!.date.parenthesizedText(
                today,
            )} ${(from.time ?: StartOfDay).clockText()} 시작"

            from == null -> "${to.date.parenthesizedText(
                today,
            )} ${(to.time ?: EndOfDay).clockText()} 마감"

            else -> "${from.date.parenthesizedText(today)} ~ ${to.date.parenthesizedText(today)} " +
                (to.time ?: EndOfDay).clockText()
        }
    }

    /** 활동 기간 줄의 값. 끝만 알면 `종료`, 시작만 알면 `시작` */
    fun headPeriod(period: ActivityRange, today: LocalDate): String? {
        val from = period.from
        val to = period.to
        return when {
            from == null && to == null -> null
            to == null -> "${momentText(from!!, today)} 시작"
            from == null -> "${momentText(to, today)} 종료"
            else -> rangeText(from, to, today)
        }
    }

    /** `11월 9일 (월) 17:00`. 시각을 모르면 날짜만 */
    fun momentText(moment: ActivityMoment, today: LocalDate): String {
        val date = moment.date.parenthesizedText(today)
        return moment.time?.let { "$date ${it.clockText()}" } ?: date
    }

    /** `A ~ B`. 같은 날이고 시각이 둘 다 있으면 `11월 9일 (월) 14:00 ~ 16:00`, 같은 날 시각이 없으면 날짜 하나 */
    fun rangeText(from: ActivityMoment, to: ActivityMoment?, today: LocalDate): String {
        if (to == null) return momentText(from, today)
        if (from.date == to.date) {
            val date = from.date.parenthesizedText(today)
            val start = from.time
            val end = to.time
            return when {
                start == null && end == null -> date
                start != null && end != null -> "$date ${start.clockText()} ~ ${end.clockText()}"
                start != null -> "$date ${start.clockText()}"
                else -> "$date ~ ${end!!.clockText()}"
            }
        }
        return "${momentText(from, today)} ~ ${momentText(to, today)}"
    }

    /** 일정 한 줄의 날짜 자리 글: 글자 날짜(`12월 중`)가 있으면 그것, 없으면 날짜와 시각. 둘 다 없으면 null */
    fun scheduleWhen(schedule: ActivitySchedule, today: LocalDate): String? {
        nonEmpty(schedule.dateLabel)?.let { return it }
        val from = schedule.from ?: return null
        return rangeText(from, schedule.to, today)
    }

    /** 모집 기간 점의 제목과 글. 양쪽을 알면 `모집`, 마감만 알면 `모집 마감`, 시작만 알면 `모집 시작` */
    fun recruitmentPoint(recruitment: ActivityRange, today: LocalDate): Pair<String, String>? {
        val text = recruitmentText(recruitment, today) ?: return null
        val title = when {
            recruitment.from != null && recruitment.to == null -> "모집 시작"
            recruitment.from == null && recruitment.to != null -> "모집 마감"
            else -> "모집"
        }
        return title to text
    }

    // 남은 시간

    /**
     * 상세 머리 캡슐의 줄(코어 `discoverLine`): 캡슐에는 `remaining`(`D-6` · `4시간 19분 후` · 마감 분의 `0분 후`)을,
     * 화면 읽기에는 `spoken`을 쓴다. 기준 분은 열린 활동이 마감(시각이 없으면 23:59), 모집 예정이 시작(시각이 없으면 00:00)이다.
     * 그 분이 지났거나(응답이 늦은 경우) 모집이 끝났으면 `remaining`이 없어 캡슐을 그리지 않는다
     */
    fun headLine(
        status: RecruitmentStatus,
        recruitment: ActivityRange,
        now: Instant,
    ): ScheduleLine? {
        if (status != RecruitmentStatus.Open && status != RecruitmentStatus.Upcoming) return null
        return discoverLine(
            status.toCore() ?: return null,
            recruitment.from?.toCore(),
            recruitment.to?.toCore(),
            null,
            now.epochSecond,
        )
    }

    /** 모집 줄의 "무엇": 모집 예정이면 `모집 시작`, 아니면 `마감` */
    private fun recruitmentWhat(status: RecruitmentStatus) =
        if (status == RecruitmentStatus.Upcoming) "모집 시작" else "마감"

    /** 남은 날을 세는 기준 시각: 모집 예정은 시작(시각이 없으면 00:00), 그 밖에는 마감(시각이 없으면 23:59). 모르면 null */
    private fun recruitmentTarget(status: RecruitmentStatus, recruitment: ActivityRange): Instant? {
        val moment = if (status == RecruitmentStatus.Upcoming) recruitment.from else recruitment.to
        moment ?: return null
        val time = moment.time ?: if (status == RecruitmentStatus.Upcoming) StartOfDay else EndOfDay
        return LocalDateTime.of(moment.date, time).atZone(SeoulZone).toInstant()
    }

    /**
     * 모집의 남은 날 배지 글(2026-11-18 결정): `D-3 · 마감` · `D-3 · 모집 시작`, 오늘이면 `오늘 · 마감`, 14일을 넘으면 `12월 24일 (목) · 마감`.
     * 그 분이 지났거나(응답이 늦은 경우) 모집이 끝났으면 null
     */
    fun recruitmentDday(
        status: RecruitmentStatus,
        recruitment: ActivityRange,
        now: Instant,
    ): String? {
        if (headLine(status, recruitment, now)?.remaining == null) return null
        val target = recruitmentTarget(status, recruitment) ?: return null
        return ddayWithWhat(recruitmentWhat(status), target, now)
    }

    /** 행의 일정 줄을 그리는 값: [badge]는 맨 앞의 청록 굵은 남은 날 글(없으면 null), 이어서 굵은 [label]과 값 */
    data class RowSchedule(val badge: String?, val label: String?, val value: String)

    /**
     * 행의 일정 줄(`D-3 · 모집 시작  11월 20일 (금)`). 남은 날이 있으면 늘 `D-n · 무엇`이 앞에 오고(오늘 · 14일 초과 규칙 포함),
     * 날짜가 이미 배지에 들어간 경우(14일 초과)는 값을 겹쳐 쓰지 않는다. 글은 [rowLine]의 것에서 가져온다
     */
    fun rowSchedule(activity: ActivitySummary, now: Instant, discover: Boolean): RowSchedule? {
        val line = rowLine(activity, now, discover) ?: return null
        val remaining = line.remaining
        val status = activity.recruitmentStatus
        val target = recruitmentTarget(status, activity.recruitment)
        if (remaining == null || target == null) {
            return RowSchedule(null, line.label, line.value.orEmpty())
        }
        val badge = ddayWithWhat(recruitmentWhat(status), target, now)
        val dated = !badge.startsWith("D-") && !badge.startsWith("오늘")
        return RowSchedule(badge, null, if (dated) "" else line.value.orEmpty())
    }

    /** 상태 배지 글. 모집이 끝났거나 모르는 값이면 null(머리의 `모집 … 마감` 줄이 말해 준다) */
    fun statusBadge(status: RecruitmentStatus): String? = when (status) {
        RecruitmentStatus.Open -> "모집 중"
        RecruitmentStatus.Upcoming -> "모집 예정"
        else -> null
    }

    fun nonEmpty(text: String?): String? = text?.trim()?.takeIf { it.isNotEmpty() }
}
