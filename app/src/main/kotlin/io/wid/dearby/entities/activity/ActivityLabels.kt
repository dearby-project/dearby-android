package io.wid.dearby.entities.activity

import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.shared.lib.EndOfDay
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.StartOfDay
import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.lib.seoulToday
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** 구분 줄 하나: 묶음의 아이콘 키 · 이름 · 항목 이름들 */
data class TrackLine(val id: String, val icon: String?, val name: String, val values: String)

/** 날짜 소제목 하나와 그 아래 활동. 기준 날짜가 없는 활동은 소제목 없는 묶음([day]가 null)이다 */
data class DayGroup(
    val day: LocalDate?,
    val items: List<ActivitySummary>,
    /** 모집 예정 묶음인가(날짜가 시작 날짜다). 같은 날짜의 마감 묶음과 가른다 */
    val upcoming: Boolean = false,
)

/** 목록 행의 일정 줄: 이름(`모집 마감`), 값(시작 날짜), 남은 날([left]) */
data class RowSchedule(val label: String, val value: String? = null, val left: Countdown? = null) {
    /** 화면 읽기: `모집 시작 12월 1일 (화), 시작까지 15일` */
    val spoken: String
        get() = listOfNotNull(listOfNotNull(label, value).joinToString(" "), left?.spoken)
            .joinToString(", ")
}

/** 남은 시간 캡슐(상세 머리). [kind]가 마감인지 시작인지 */
data class Countdown(val kind: Kind, val form: Form) {
    enum class Kind { Deadline, Start }

    sealed interface Form {
        data class Days(val days: Long) : Form

        data class Hours(val hours: Long, val minutes: Long) : Form

        data class Minutes(val minutes: Long) : Form

        /** 마감 분이 됐다(서버는 마감 분을 포함해 모집 중으로 본다) */
        data object Imminent : Form

        /** 모집 예정이 이미 시작했다(응답이 늦은 경우) */
        data object Started : Form
    }

    /** 캡슐에 쓰는 글 */
    val text: String
        get() = when (form) {
            is Form.Days -> "D-${form.days}"

            is Form.Hours ->
                if (form.minutes ==
                    0L
                ) {
                    "${form.hours}시간 후"
                } else {
                    "${form.hours}시간 ${form.minutes}분 후"
                }

            is Form.Minutes -> "${form.minutes}분 후"

            Form.Imminent -> "곧 마감"

            Form.Started -> "모집 시작"
        }

    /** 화면 읽기: `D-6` 대신 `마감까지 6일` */
    val spoken: String
        get() {
            val subject = if (kind == Kind.Deadline) "마감" else "시작"
            return when (form) {
                is Form.Days -> "${subject}까지 ${form.days}일"

                is Form.Hours ->
                    if (form.minutes == 0L) {
                        "${subject}까지 ${form.hours}시간"
                    } else {
                        "${subject}까지 ${form.hours}시간 ${form.minutes}분"
                    }

                is Form.Minutes -> "${subject}까지 ${form.minutes}분"

                Form.Imminent -> "곧 마감"

                Form.Started -> "모집 시작"
            }
        }
}

/** 목록 행과 상세 머리의 글(시안 ① 행 규칙, ③ ④ 상세 머리). 모두 서울 달력 기준이고 now를 받는 순수 함수다 */
object ActivityLabels {
    const val RECRUITMENT = "모집"
    const val PLACE = "장소"

    // 목록 행

    /**
     * 날짜 소제목 아래 행의 모집 줄 값(앞의 `모집`은 따로, 웹 홈의 `feedRow`와 같다): 열린 활동은 `17:00 마감`,
     * 모집 예정은 `00:00 시작`. 날짜는 소제목에 있어 시각만 쓴다.
     * 서버는 모르는 시각을 채우지 않지만 화면은 시각 없는 마감을 23:59로, 시각 없는 시작을 00:00으로 보여 준다
     */
    fun rowRecruitment(activity: ActivitySummary): String? = when (activity.recruitmentStatus) {
        RecruitmentStatus.Upcoming -> activity.recruitment.from?.let {
            "${(it.time ?: StartOfDay).clockText()} 시작"
        }

        else -> activity.recruitment.to?.let { "${(it.time ?: EndOfDay).clockText()} 마감" }
    }

    /**
     * 날짜 소제목이 없는 목록(발견 · 검색 결과)의 일정 줄(웹 `discoverRow`와 같은 규칙): 모집 중은 `모집 마감` + `D-8`(마감이 없으면 `모집 중`만),
     * 모집 예정은 `모집 시작` + `D-15`(시작을 모르면 `모집 예정`만). 24시간 넘게 남으면 서울 날짜 차의 `D-6`,
     * 24시간 이하면 `4시간 19분 후`, 1시간 미만이면 `35분 후`이고 이미 지났으면 남은 날을 쓰지 않는다.
     * 시각이 없는 마감은 23:59, 시작은 00:00으로 본다. 모집 예정 줄에는 시작 날짜(`12월 1일 (화)`)를 함께 쓴다.
     * 모집이 끝난 활동은 null이다
     */
    fun rowSchedule(activity: ActivitySummary, now: Instant): RowSchedule? {
        val status = activity.recruitmentStatus
        val left = countdown(status, activity.recruitment, now)?.takeIf {
            it.form != Countdown.Form.Imminent && it.form != Countdown.Form.Started
        }
        return when (status) {
            RecruitmentStatus.Upcoming -> activity.recruitment.from?.let { from ->
                RowSchedule(
                    "모집 시작",
                    from.date.parenthesizedText(seoulToday(now)),
                    left,
                )
            } ?: RowSchedule("모집 예정")

            RecruitmentStatus.Open ->
                if (activity.recruitment.to != null) {
                    RowSchedule("모집 마감", null, left)
                } else {
                    RowSchedule("모집 중")
                }

            else -> null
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
    fun rowSpoken(activity: ActivitySummary, now: Instant, withDate: Boolean): String {
        val parts = mutableListOf(activity.name)
        if (withDate) {
            rowSchedule(activity, now)?.let { parts += it.spoken }
        } else {
            rowRecruitment(activity)?.let { parts += "$RECRUITMENT $it" }
        }
        rowPlace(activity)?.let { parts += "$PLACE $it" }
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
     * 상세 머리 캡슐. 기준 분은 열린 활동이 마감(시각이 없으면 23:59), 모집 예정이 시작(시각이 없으면 00:00)이다.
     * 서버는 마감 분을 포함해 모집 중으로 보므로(17:00 마감은 17:00:59까지) 같은 분이면 `곧 마감`이다.
     * 24시간 이하는 `4시간 19분 후`(1시간 미만 `35분 후`), 넘으면 서울 달력의 일수 차 `D-6`.
     * 모집 예정이 이미 시작했으면(응답이 늦은 경우) `모집 시작`. 모집이 끝났으면 null
     */
    fun countdown(status: RecruitmentStatus, recruitment: ActivityRange, now: Instant): Countdown? {
        val open = status == RecruitmentStatus.Open
        val moment = when (status) {
            RecruitmentStatus.Open -> recruitment.to
            RecruitmentStatus.Upcoming -> recruitment.from
            else -> return null
        } ?: return null
        val time = moment.time ?: if (open) EndOfDay else StartOfDay
        val target = LocalDateTime.of(
            moment.date,
            time,
        ).atZone(SeoulZone).toEpochSecond().floorDiv(60)
        val minutes = target - now.epochSecond.floorDiv(60)
        val kind = if (open) Countdown.Kind.Deadline else Countdown.Kind.Start
        val form = when {
            minutes <= 0 -> if (open) Countdown.Form.Imminent else Countdown.Form.Started

            minutes < 60 -> Countdown.Form.Minutes(minutes)

            minutes <= 24 * 60 -> Countdown.Form.Hours(minutes / 60, minutes % 60)

            else -> Countdown.Form.Days(
                ChronoUnit.DAYS.between(seoulToday(now), moment.date).coerceAtLeast(1),
            )
        }
        return Countdown(kind, form)
    }

    /** 상태 배지 글. 모집이 끝났거나 모르는 값이면 null(머리의 `모집 … 마감` 줄이 말해 준다) */
    fun statusBadge(status: RecruitmentStatus): String? = when (status) {
        RecruitmentStatus.Open -> "모집 중"
        RecruitmentStatus.Upcoming -> "모집 예정"
        else -> null
    }

    fun nonEmpty(text: String?): String? = text?.trim()?.takeIf { it.isNotEmpty() }
}
