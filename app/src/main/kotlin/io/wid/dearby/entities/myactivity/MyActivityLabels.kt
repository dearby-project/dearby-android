package io.wid.dearby.entities.myactivity

import io.wid.dearby.core.countdownText
import io.wid.dearby.core.daysUntil
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.activity.SchedulePhase
import io.wid.dearby.entities.activity.TrackLine
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.project.period
import io.wid.dearby.shared.lib.DDAY_LIMIT_DAYS
import io.wid.dearby.shared.lib.EndOfDay
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.StartOfDay
import io.wid.dearby.shared.lib.ddayWithWhat
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.lib.weekdayText
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** 썸네일 아래 상태 줄: 글리프를 고르는 [status]와 이름 */
data class StatusLine(val status: MyActivityStatus, val text: String)

/**
 * 달력 줄: 굵은 [label]과 [value]([label]이 없으면 값 하나, 앞으로 올 일정은 `D-3 · 발표`). [value]는 앞으로 올 일정이면 청록 굵은 글자([emphasized]), 끝난 활동이면 보조 글자다.
 * [spoken]은 화면 읽기용(`D-6` 대신 `6일 후`)
 */
data class NextLine(
    val label: String?,
    val value: String,
    val spoken: String,
    val emphasized: Boolean = true,
)

/** 선발 결과 묻기(시안 ㉖-b): 발표 시각이 지났는데 아직 결과를 남기지 않은 선발 단계. 통과 · 탈락 선택지 id를 함께 든다 */
data class StageQuestion(
    val scheduleId: String,
    val title: String,
    val passedOptionId: String,
    val failedOptionId: String,
)

/**
 * 내 활동 행의 글(시안 ① "행은 하나"). 모두 서울 달력 기준이고 now를 받는 순수 함수다.
 * 값은 서버가 응답을 만든 시각에 계산한 것이라 화면은 [nextLine]의 남은 시간만 다시 센다
 */
object MyActivityLabels {
    /**
     * 상태 줄. 선발 중의 이름은 승인 대기(앱 참여 신청) → 모집이 끝나기 전이면 `지원`(첫 선발 단계 전의 지원 단계는
     * 일정이 아니라 모집 기간이 말한다. 모집 예정에 담은 활동도 같다) → 현재 단계의 일정 제목 → `선발 중`. 상태를 모르거나 없으면(캘린더에만) null이라 줄을 그리지 않는다
     */
    fun status(item: MyActivity): StatusLine? {
        val status = item.status ?: return null
        val pending = item.approvalStatus == ApprovalStatus.Pending
        val rejected = item.approvalStatus == ApprovalStatus.Rejected
        // 호스트가 거절한 참여 확인 요청은 끝남(`ENDED`)으로 오지만 "거절됨" 대신 어떤 요청이었는지 알린다
        if (item.confirmationRequest && rejected) return StatusLine(status, CONFIRM_REJECTED)
        val text = when (status) {
            MyActivityStatus.Participating -> "참여 중"
            MyActivityStatus.Waiting -> "대기 중"
            MyActivityStatus.Selecting -> if (pending) "승인 대기" else selectingName(item)
            MyActivityStatus.AwaitingConfirmation -> CONFIRMING
            MyActivityStatus.Bookmarked -> "찜"
            MyActivityStatus.Ended -> if (rejected) "거절됨" else "끝남"
            MyActivityStatus.Unknown -> return null
        }
        return StatusLine(status, text)
    }

    /** 개인 기록(목록에 없는 지난 활동)의 상태 줄: 기간으로 정한 `참여 중` · `대기 중` · `끝남`. 모르면 null */
    fun personalStatus(item: PersonalActivity): StatusLine? {
        val status = item.status ?: return null
        val text = when (status) {
            MyActivityStatus.Participating -> "참여 중"
            MyActivityStatus.Waiting -> "대기 중"
            MyActivityStatus.Ended -> "끝남"
            else -> return null
        }
        return StatusLine(status, text)
    }

    /** 개인 기록 행의 기간 줄 값: `2024년 3월 ~ 4월`. 끝 달이 없으면 `~ 진행 중` */
    fun personalPeriod(record: PersonalRecord): String = period(record.from, record.to)

    /** 개인 기록 행을 화면 읽기로 읽는 글: 이름 → 상태 → 기간 → 수료 · 본인이 기록함 → 조직 → 종류 */
    fun personalSpoken(item: PersonalActivity): String {
        val record = item.personal
        val parts = mutableListOf(record.name)
        personalStatus(item)?.let { parts += it.text }
        parts += personalPeriod(record)
        if (record.completed) parts += COMPLETION
        parts += SELF_RECORDED
        if (record.rejected) parts += "반려됐어요"
        record.organizationLabel?.let { parts += it }
        ProgramKind.label(record.kind)?.let { parts += it }
        return parts.joinToString(", ")
    }

    private fun selectingName(item: MyActivity): String {
        val recruiting = item.activity.recruitmentStatus
        if (recruiting == RecruitmentStatus.Open || recruiting == RecruitmentStatus.Upcoming) {
            return "지원"
        }
        val stage = item.currentStageId?.let { id -> item.resolved.schedules.find { it.id == id } }
        return ActivityLabels.nonEmpty(stage?.title) ?: "선발 중"
    }

    /**
     * 달력 줄. 종류는 `next.type`이 정한다(참여 중이어도 기간 안에 남은 일정이 있으면 그 일정이고 없을 때만 `종료`).
     * 값은 분 단위로 세어 24시간을 넘으면 서울 달력의 일수 `D-6`, 이하면 `4시간 19분 후`(1시간 미만 `35분 후`).
     * 시각이 없는 마감 · 끝은 23:59, 시작 · 일정은 00:00으로 본다. 이미 시작한 일정은 `진행 중`이다
     * (서버는 일정을 끝(`to`, 없으면 `from`)의 분까지 다음 일정으로 두므로 끝이 없는 일정은 시작 분이 지나면 빠진다).
     * 모집 · 활동 시작이 0분 이하인 것은 늦게 온 응답뿐이라 줄을 그리지 않는다.
     * 마감 · 끝은 그 분까지 다음 일정이라 0분이 정상이다(`0분 후`)
     */
    fun nextLine(item: MyActivity, now: Instant): NextLine? {
        if (item.status == MyActivityStatus.Ended) return endedLine(item, seoulToday(now))
        val next = item.next ?: return null
        val ending = next.type == NextType.RecruitmentEnd || next.type == NextType.PeriodEnd
        val label = when (next.type) {
            NextType.RecruitmentStart -> "모집 시작"

            NextType.RecruitmentEnd -> "마감"

            NextType.Schedule ->
                item.resolved.schedules.find { it.id == next.scheduleId }?.title ?: "일정"

            NextType.PeriodStart -> "활동 시작"

            NextType.PeriodEnd -> "종료"

            NextType.Unknown -> return null
        }
        val time = next.at.time ?: if (ending) EndOfDay else StartOfDay
        val target = LocalDateTime.of(next.at.date, time).atZone(SeoulZone).toEpochSecond()
        val minutes = target / 60 - now.epochSecond.floorDiv(60)
        if (minutes <= 0 && !ending) {
            return if (next.type == NextType.Schedule) {
                NextLine(label, PROGRESS, "$label $PROGRESS")
            } else {
                null
            }
        }
        // 남은 시간 글자는 코어의 `countdownText`가 정한다. 그 분이 지났으면(응답이 늦은 경우) 줄을 그리지 않는다
        val left = countdownText(now.epochSecond, target) ?: return null
        // 읽는 글: 일수는 `6일 후`로, 24시간 안은 `4시간 19분 후`
        val spoken = if (minutes > 24 * 60) "${daysUntil(now.epochSecond, target)}일 후" else left
        // 보이는 글(2026-11-18 결정): `D-3 · 코딩테스트 발표`, 오늘이면 `오늘 · …`, 14일을 넘으면 `11월 30일 (월) · …`
        val badge = ddayWithWhat(label, Instant.ofEpochSecond(target), now)
        return NextLine(null, badge, "$label $spoken")
    }

    // 끝난 활동의 달력 줄(시안 ⑧-0): 기간이 끝났으면 `활동 종료 2025년 8월 30일 (토)`, 탈락으로 남겼으면 `서류 발표 탈락`
    private fun endedLine(item: MyActivity, today: LocalDate): NextLine? {
        if (item.endReason == EndReason.Failed) {
            val failed = item.resolved.schedules.find { it.record?.kind == "FAILED" } ?: return null
            return NextLine(failed.title, "탈락", "${failed.title} 탈락", emphasized = false)
        }
        val end = item.resolved.period.to?.date?.parenthesizedText(today) ?: return null
        return NextLine("활동 종료", end, "활동 종료 $end", emphasized = false)
    }

    /** 참여 이력 맨 위 고정 헤더의 날짜: `2026년 11월 8일 (일)`. 올해여도 연도를 쓴다 */
    fun historyDate(date: LocalDate): String =
        "${date.year}년 ${date.monthValue}월 ${date.dayOfMonth}일 (${date.weekdayText().take(1)})"

    /** 날짜 소제목 오른쪽 글(시안 ⑧-0): 오늘 이후 14일까지 `D-5`(오늘은 `오늘`), 지난 날짜와 14일을 넘는 날짜는 없다. 두 번째는 읽는 글(`5일 후`, 오늘은 `오늘`) */
    fun dayCountdown(date: LocalDate, today: LocalDate): Pair<String, String>? {
        val days = ChronoUnit.DAYS.between(today, date)
        return when {
            days < 0 -> null

            days == 0L -> "오늘" to "오늘"

            // 14일을 넘으면 날짜가 소제목에 이미 있어 남은 날을 더하지 않는다
            days <= DDAY_LIMIT_DAYS -> "D-$days" to "${days}일 후"

            else -> null
        }
    }

    /**
     * 장소 줄. 아직 고르지 않아 값이 갈리는 묶음(남은 묶음, 서버 activity.md "표시 규칙")이 있으면
     * `캠퍼스별로 달라요`(여럿이면 `캠퍼스·트랙별로 달라요`), 없으면 고른 구분으로 해석한 장소의 짧은 꼴(없으면 이름, 주소)
     */
    fun placeLine(item: MyActivity): String? {
        val remaining = remainingPlaceGroups(item)
        if (remaining.isNotEmpty()) return remaining.joinToString("·") + "별로 달라요"
        return ActivityLabels.placeLine(item.resolved.place)
    }

    // 장소를 덮어쓰는 항목이 있는 묶음 가운데 고르지 않았고, 뒤 묶음에서 장소를 덮어쓴 항목을 고르지 않은 것(묶음 순서)
    private fun remainingPlaceGroups(item: MyActivity): List<String> {
        val chosen = item.trackIds.toSet()
        val remaining = mutableListOf<String>()
        var laterOverridden = false
        for (group in item.activity.trackGroups.asReversed()) {
            // 한 묶음에서 둘 이상 들어온 옛 기록은 처음 항목만 본다(서버 activity.md)
            val picked = group.tracks.firstOrNull { it.id in chosen }
            when {
                picked?.place != null -> laterOverridden = true

                picked == null && !laterOverridden && group.tracks.any { it.place != null } ->
                    remaining += group.name
            }
        }
        return remaining.asReversed()
    }

    /** 구분 줄: 아직 고르지 않은 묶음만 남긴다(고른 묶음은 해석된 장소 · 일정으로 드러난다) */
    fun trackLines(item: MyActivity): List<TrackLine> {
        val chosen = item.trackIds.toSet()
        val unchosen = item.activity.trackGroups.filter { group ->
            group.tracks.none {
                it.id in
                    chosen
            }
        }
        return ActivityLabels.rowTrackLines(item.activity.copy(trackGroups = unchosen))
    }

    /** 수료 줄의 값: `11월 17일 (화)`, 본인 기록이면 ` · 본인이 기록함`(iOS와 같다). 수료가 아니면 null */
    fun completionValue(item: MyActivity, today: LocalDate): String? {
        val completion = item.completion ?: return null
        val date = completion.date?.parenthesizedText(today) ?: return null
        return if (completion.selfRecorded) "$date · $SELF_RECORDED" else date
    }

    /** 행 하나를 화면 읽기로 읽는 글: 제목 → 상태 → 다음 일정 → 장소 → 구분 → 조직 · 프로그램 → 종류 → 진행 트랙 */
    fun rowSpoken(item: MyActivity, now: Instant): String {
        val parts = mutableListOf(item.activity.name)
        status(item)?.let { parts += it.text }
        nextLine(item, now)?.let { parts += it.spoken }
        placeLine(item)?.let { parts += "${ActivityLabels.PLACE} $it" }
        completionValue(item, seoulToday(now))?.let { parts += "$COMPLETION $it" }
        trackLines(item).forEach { parts += "${it.name} ${it.values}" }
        parts += ActivityLabels.hostLine(item.activity.program)
        ProgramKind.label(item.activity.program.kind)?.let { parts += it }
        MyActivityTrack.of(item, now)?.let { parts += it.spoken }
        return parts.joinToString(", ")
    }

    /**
     * 행 아래 선발 결과 질문. 선발 중이고 승인 대기가 아닌 활동의 지금 선발 단계가 발표 시각(날짜만 있으면 그날 18:00)을 지났고
     * 내 결과가 없고 `PASSED` · `FAILED` 선택지가 모두 있을 때만 있다(그 밖의 상태 `OTHER`는 상세에서 고른다)
     */
    fun stageQuestion(item: MyActivity, now: Instant): StageQuestion? {
        if (item.status != MyActivityStatus.Selecting ||
            item.approvalStatus == ApprovalStatus.Pending ||
            item.approvalStatus == ApprovalStatus.Rejected
        ) {
            return null
        }
        val stage = item.currentStageId?.let { id -> item.resolved.schedules.find { it.id == id } }
            ?: return null
        if (stage.phase != SchedulePhase.Selection || stage.record != null) return null
        val passed = stage.statusOptions.firstOrNull { it.kind == "PASSED" } ?: return null
        val failed = stage.statusOptions.firstOrNull { it.kind == "FAILED" } ?: return null
        val at = stage.from ?: return null
        val announced = LocalDateTime.of(
            at.date,
            at.time ?: ANNOUNCE_TIME,
        ).atZone(SeoulZone).toInstant()
        if (now.isBefore(announced)) return null
        return StageQuestion(stage.id, stage.title, passed.id, failed.id)
    }

    private val ANNOUNCE_TIME: java.time.LocalTime = java.time.LocalTime.of(18, 0)

    /** 참가 중 활동의 과제 줄 값: `3주차 4개 중 1개를 냈어요`(챕터가 없으면 `4개 중 …`) */
    fun taskValue(tasks: ActivityTasks): String {
        val head = tasks.chapter?.let { "$it " }.orEmpty()
        return "$head${tasks.total}개 중 ${tasks.submitted}개를 냈어요"
    }

    private const val PROGRESS = "진행 중"
    const val COMPLETION = "수료"
    const val RECORD = "기록"
    const val SELF_RECORDED = "본인이 기록함"

    // 상태 줄은 64dp 열이라 짧게 쓴다(지난 활동 추가 화면에는 "확인 기다리는 중"으로 풀어 쓴다)
    const val CONFIRMING = "확인 중"
    const val CONFIRM_REJECTED = "확인 거절됨"
}
