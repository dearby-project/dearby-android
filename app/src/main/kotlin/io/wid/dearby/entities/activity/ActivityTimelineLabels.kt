package io.wid.dearby.entities.activity

import io.wid.dearby.core.countdownText
import io.wid.dearby.shared.lib.EndOfDay
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.StartOfDay
import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.lib.ddayWithWhat
import io.wid.dearby.shared.lib.parenthesizedText
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/**
 * 선발 과정 카드 · 일정 카드의 글과 줄(웹 `entities/activity/lib/timeline.ts` · iOS `ActivityTimelineLabels`와 같은 판정 · 문구,
 * 웹 docs/flows/activity.md)
 */
object ActivityTimelineLabels {
    /**
     * 타임라인의 한 줄. [dim]이면 흐리게 둔다(탈락 뒤의 단계). [badge]는 제목 옆 표시(`보강`),
     * [notes]는 반복 일정 아래에 붙는 다가오는 바뀐 회차 · 취소한 회차다
     */
    data class Row(
        val id: String,
        val title: String,
        val whenText: String,
        val dday: String? = null,
        val dim: Boolean = false,
        val badge: String? = null,
        val notes: List<ScheduleChanges.Note> = emptyList(),
        /** 일정 줄이면 그 일정의 id(누르면 일정 상세 시트). 개강 · 수료 같은 줄은 null */
        val scheduleId: String? = null,
        /** 일정마다 장소가 다른 활동에서만 보이는 그 일정의 장소 이름(없거나 온라인이면 null) */
        val place: String? = null,
    )

    // 판정

    /** 지원자(지원함으로 담은 내 구분)의 선발 과정인지: 단계에 내 진행 상태가 붙어 있다 */
    fun isApplicant(selection: TimelineSelection): Boolean = selection.stages.any {
        it.status !=
            null
    }

    /** 선발을 모두 지난 확정된 참가자(모든 단계가 PASSED). 이때는 선발 과정을 보이지 않는다(계약 "선발 단계") */
    fun isConfirmed(selection: TimelineSelection): Boolean =
        selection.stages.isNotEmpty() && selection.stages.all { it.status == StageStatus.Passed }

    fun failedStage(selection: TimelineSelection): SelectionStage? =
        selection.stages.firstOrNull { it.status == StageStatus.Failed }

    fun currentStage(selection: TimelineSelection): SelectionStage? =
        selection.stages.firstOrNull { it.id == selection.currentStageId }
            ?: selection.stages.firstOrNull { it.status == StageStatus.Current }

    /** 선발 중인 지원자: 진행 상태가 있고 탈락하지도 확정되지도 않았다 */
    fun isSelecting(selection: TimelineSelection): Boolean =
        isApplicant(selection) && !isConfirmed(selection) && failedStage(selection) == null

    // 선발 과정

    /** 접힌 모습의 지금 상태 한 줄. 단계가 하나뿐이면 `승인 대기`(계약: 막대 없이) */
    fun statusText(selection: TimelineSelection): String {
        failedStage(selection)?.let { return "${it.name}에서 불합격했어요" }
        if (selection.stages.size == 1) return "승인 대기"
        val current = currentStage(selection) ?: return "선발 중이에요"
        return if (selection.awaitingResult) {
            "${current.name} 결과를 기다리고 있어요"
        } else {
            "${current.name} 단계예요"
        }
    }

    /** 다음 날짜 한 줄: `11월 19일 (목) 발표 예정` · `11월 25일 (수) 14:00 예정`. 모르면 null */
    fun nextText(selection: TimelineSelection, today: LocalDate): String? {
        val next = selection.next ?: return null
        val day = next.at.date.parenthesizedText(today)
        if (next.isAnnouncement) return "$day 발표 예정"
        return next.at.time?.let { "$day ${it.clockText()} 예정" } ?: "$day 예정"
    }

    /** 다음 날짜까지 남은 시간(`D-3` · `4시간 19분 후`). 발표는 그날이 끝날 때까지, 진행 일정은 시작까지 센다. 지났거나 모르면 null */
    fun nextDday(selection: TimelineSelection, now: Instant): String? {
        val next = selection.next ?: return null
        val time = next.at.time ?: if (next.isAnnouncement) EndOfDay else StartOfDay
        val target = next.at.date.atTime(time).atZone(SeoulZone).toInstant()
        // 그 분이 지났으면(응답이 늦은 경우) 없다
        countdownText(now.epochSecond, target.epochSecond) ?: return null
        // 늘 `D-3 · 발표`, 오늘이면 `오늘 · 발표`, 14일을 넘게 남았으면 날짜
        return ddayWithWhat(if (next.isAnnouncement) "발표" else "일정", target, now)
    }

    /** 화면 읽기의 진행 막대 한 줄: `3단계 중 2단계, 코딩테스트, 결과 대기` */
    fun progressLabel(selection: TimelineSelection): String {
        val stages = selection.stages
        val failed = failedStage(selection)
        val stage = failed ?: currentStage(selection)
        val index = stage?.let { stages.indexOf(it) } ?: -1
        if (stage == null || index < 0) return "선발 ${stages.size}단계"
        val head = "${stages.size}단계 중 ${index + 1}단계, ${stage.name}"
        if (failed != null) return "$head, 불합격"
        return "$head, ${if (selection.awaitingResult) "결과 대기" else "진행 중"}"
    }

    /** 단계의 날짜 글: 진행 일시 · 기간, 뒤에 `11월 19일 (목) 발표`. 날짜를 가렸거나 모르면 빈 글 */
    fun stageWhen(stage: SelectionStage, today: LocalDate): String {
        val announced = stage.announcement?.let { spanText(it, today) }
        return join(stage.steps.map { spanText(it, today) } + announced?.let { "$it 발표" })
    }

    /** 날짜 목록의 단계 줄: 지난 단계 `합격`, 탈락한 단계 `불합격`, 지금 단계는 결과를 기다리면 그 말과 남은 날. 탈락 뒤의 단계는 흐리게 */
    fun stageRows(selection: TimelineSelection, today: LocalDate, now: Instant): List<Row> {
        val failed = failedStage(selection) != null
        return selection.stages.map { stage ->
            val current = stage.status == StageStatus.Current
            val note = when {
                stage.status == StageStatus.Passed -> "합격"
                stage.status == StageStatus.Failed -> "불합격"
                current && selection.awaitingResult -> "결과를 기다리고 있어요"
                else -> null
            }
            Row(
                id = stage.id,
                title = stage.name,
                whenText = join(listOf(stageWhen(stage, today), note)),
                dday = if (current) nextDday(selection, now) else null,
                dim = failed && stage.status == StageStatus.Upcoming,
            )
        }
    }

    /** 날짜 목록 맨 앞의 모집 줄. 방문자는 남은 날 배지, 지원자는 ` · 지원했어요`(배지 없음) */
    fun recruitmentRow(
        activity: Activity,
        applicant: Boolean,
        today: LocalDate,
        now: Instant,
    ): Row? {
        val (title, text) = ActivityLabels.recruitmentPoint(activity.recruitment, today)
            ?: return null
        return Row(
            id = "recruitment",
            title = title,
            whenText = if (applicant) "$text · 지원했어요" else text,
            dday = if (applicant) {
                null
            } else {
                ActivityLabels.recruitmentDday(
                    activity.recruitmentStatus,
                    activity.recruitment,
                    now,
                )
            },
        )
    }

    // 일정 카드

    /**
     * 일정 카드의 "활동" 줄: 개강 → 활동 일정(반복이면 `매주 월·화·수 10:00 ~ 18:00`, 하나뿐이면 이름이 `정규 일정`) → 쉬는 날 → 수료.
     * 반복 일정 아래에는 다가오는 바뀐 회차 · 취소한 회차를, 보강 일정에는 `보강`을 붙인다. 쉬는 날은 반복 일정이 있을 때만
     * 아직 지나지 않은 것을 `쉬는 날` 줄로 둔다(계약 "쉬는 날과 보강")
     */
    fun activityRows(
        period: ActivityRange?,
        schedules: List<ActivitySchedule>,
        today: LocalDate,
        holidays: List<ActivityHoliday> = emptyList(),
        activityPlace: ActivityPlace? = null,
    ): List<Row> {
        val regularCount = schedules.count { it.repeat != null }
        // 일정마다 장소가 다른 활동에서만 줄에 장소를 보인다(모두 같은 장소면 지금처럼)
        val varies = SchedulePlaces.varies(SchedulePlaces.groups(schedules, activityPlace, today))
        return buildList {
            period?.from?.let { add(Row("start", "개강", it.date.parenthesizedText(today))) }
            schedules.forEach { schedule ->
                if (schedule.repeat != null) {
                    add(
                        Row(
                            schedule.id,
                            if (regularCount == 1) "정규 일정" else schedule.title,
                            join(
                                listOf(
                                    repeatText(schedule),
                                    if (varies) null else ActivityLabels.placeLine(schedule.place),
                                    if (SchedulePlaces.isOnline(schedule)) "온라인" else null,
                                ),
                            ),
                            notes = ScheduleChanges.upcomingNotes(schedule, today),
                            scheduleId = schedule.id,
                            place = if (varies) {
                                SchedulePlaces.shortName(
                                    SchedulePlaces.resolve(schedule, activityPlace),
                                )
                            } else {
                                null
                            },
                        ),
                    )
                } else {
                    add(
                        Row(
                            schedule.id,
                            schedule.title,
                            join(
                                listOf(
                                    ActivityLabels.scheduleWhen(schedule, today),
                                    if (varies) {
                                        null
                                    } else {
                                        schedule.place?.let {
                                            ActivityLabels.nonEmpty(it.short)
                                                ?: ActivityLabels.nonEmpty(it.name)
                                                ?: ActivityLabels.nonEmpty(it.address)
                                        }
                                    },
                                    if (SchedulePlaces.isOnline(schedule)) "온라인" else null,
                                ),
                            ),
                            badge = if (schedule.makeup) ScheduleChanges.MAKEUP else null,
                            scheduleId = schedule.id,
                            place = if (varies) {
                                SchedulePlaces.shortName(
                                    SchedulePlaces.resolve(schedule, activityPlace),
                                )
                            } else {
                                null
                            },
                        ),
                    )
                }
            }
            ScheduleChanges.upcomingHolidays(holidays, schedules, today).forEach {
                add(
                    Row(
                        "holiday-${it.id}",
                        ScheduleChanges.HOLIDAY,
                        ScheduleChanges.holidayText(it, today),
                    ),
                )
            }
            period?.to?.let { add(Row("end", "수료", it.date.parenthesizedText(today))) }
        }
    }

    /** 반복 일정 한 줄(디자인 시스템 `formatRepeat`와 같은 글자): `매주 월·화·수·목·금 10:00 ~ 18:00` · `2주마다` · `매월 셋째 주 토요일` */
    fun repeatText(schedule: ActivitySchedule): String? {
        val rule = schedule.repeat ?: return null
        val from = schedule.from ?: return null
        val (unit, every) = when (rule.frequency) {
            RepeatFrequency.Daily -> "일" to "매일"
            RepeatFrequency.Weekly -> "주" to "매주"
            RepeatFrequency.Monthly -> "개월" to "매월"
            RepeatFrequency.Yearly -> "년" to "매년"
            RepeatFrequency.Unknown -> return null
        }
        val parts = mutableListOf(if (rule.interval == 1) every else "${rule.interval}${unit}마다")
        if (rule.frequency == RepeatFrequency.Weekly && rule.weekdays.isNotEmpty()) {
            parts += WeekOrder.filter { it in rule.weekdays }.joinToString("·") { it.short() }
        }
        if (rule.frequency == RepeatFrequency.Yearly &&
            (rule.month != null || rule.monthly != null)
        ) {
            parts += "${rule.month ?: from.date.monthValue}월"
            parts += monthlyText(rule.monthly) ?: "${from.date.dayOfMonth}일"
        } else if (rule.frequency == RepeatFrequency.Monthly) {
            monthlyText(rule.monthly)?.let { parts += it }
        }
        var text = parts.joinToString(" ")
        from.time?.let { start ->
            text += schedule.to?.time?.let { " ${start.clockText()} ~ ${it.clockText()}" }
                ?: " ${start.clockText()}"
        }
        return text
    }

    /** 고른 항목의 이름을 묶음 순서대로 이은 글: `서울 · AI 과정`. 고른 것이 없으면 빈 글 */
    fun chosenTrackText(choice: TrackChoice): String = choice.groups
        .flatMap { group -> group.tracks.filter { it.id in choice.trackIds } }
        .joinToString(" · ") { it.name }

    // 공통

    /** 일정 한 줄의 날짜 글(웹 `spanText`): 글자 날짜는 그대로, 하루 안의 시간 범위는 `14:00 ~ 16:00`. 모르면 null */
    fun spanText(step: StageStep, today: LocalDate): String? {
        ActivityLabels.nonEmpty(step.dateLabel)?.let { return it }
        val from = step.from ?: return null
        return ActivityLabels.rangeText(from, step.to, today)
    }

    /** 조각을 가운뎃점으로 잇는다. 빈 조각은 빼고 같은 낱말은 한 번만 */
    fun join(parts: List<String?>): String =
        parts.filterNotNull().filter { it.isNotEmpty() }.distinct().joinToString(" · ")

    // 일요일부터(웹 formatRepeat와 같은 차례)
    private val WeekOrder = listOf(
        DayOfWeek.SUNDAY,
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
        DayOfWeek.SATURDAY,
    )

    private fun DayOfWeek.short(): String = when (this) {
        DayOfWeek.SUNDAY -> "일"
        DayOfWeek.MONDAY -> "월"
        DayOfWeek.TUESDAY -> "화"
        DayOfWeek.WEDNESDAY -> "수"
        DayOfWeek.THURSDAY -> "목"
        DayOfWeek.FRIDAY -> "금"
        DayOfWeek.SATURDAY -> "토"
    }

    private fun monthlyText(monthly: RepeatMonthly?): String? {
        monthly ?: return null
        monthly.day?.let { return "${it}일" }
        val nth = monthly.nth ?: return null
        val weekday = monthly.weekday ?: return null
        val name = when (nth) {
            1 -> "첫째 주"
            2 -> "둘째 주"
            3 -> "셋째 주"
            4 -> "넷째 주"
            else -> "마지막 주"
        }
        return "$name ${weekday.short()}요일"
    }
}
