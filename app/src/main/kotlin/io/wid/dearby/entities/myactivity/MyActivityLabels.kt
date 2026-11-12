package io.wid.dearby.entities.myactivity

import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.activity.TrackLine
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.shared.lib.EndOfDay
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.StartOfDay
import io.wid.dearby.shared.lib.seoulToday
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** 썸네일 아래 상태 줄: 글리프를 고르는 [status]와 이름 */
data class StatusLine(val status: MyActivityStatus, val text: String)

/** 달력 줄: 굵은 [label]과 청록 [value]. [spoken]은 화면 읽기용(`D-6` 대신 `6일 후`) */
data class NextLine(val label: String, val value: String, val spoken: String)

/**
 * 내 활동 행의 글(시안 ① "행은 하나"). 모두 서울 달력 기준이고 now를 받는 순수 함수다.
 * 값은 서버가 응답을 만든 시각에 계산한 것이라 화면은 [nextLine]의 남은 시간만 다시 센다
 */
object MyActivityLabels {
    /**
     * 상태 줄. 선발 중의 이름은 승인 대기(앱 참여 신청) → 모집 중이면 `지원`(첫 선발 단계 전의 지원 단계는 일정이 아니라
     * 모집 기간이 말한다) → 현재 단계의 일정 제목 → `선발 중`. 상태를 모르거나 없으면(캘린더에만) null이라 줄을 그리지 않는다
     */
    fun status(item: MyActivity): StatusLine? {
        val status = item.status ?: return null
        val rejected = item.approvalStatus == ApprovalStatus.Rejected
        val pending = item.approvalStatus == ApprovalStatus.Pending
        val text = when (status) {
            MyActivityStatus.Participating -> "참여 중"
            MyActivityStatus.Waiting -> "대기 중"
            MyActivityStatus.Selecting -> if (pending) "승인 대기" else selectingName(item)
            MyActivityStatus.Bookmarked -> "찜"
            MyActivityStatus.Ended -> if (rejected) "거절됨" else "끝남"
            MyActivityStatus.Unknown -> return null
        }
        return StatusLine(status, text)
    }

    private fun selectingName(item: MyActivity): String {
        if (item.activity.recruitmentStatus == RecruitmentStatus.Open) return "지원"
        val stage = item.currentStageId?.let { id -> item.resolved.schedules.find { it.id == id } }
        return ActivityLabels.nonEmpty(stage?.title) ?: "선발 중"
    }

    /**
     * 달력 줄. 종류는 `next.type`이 정한다(참여 중이어도 기간 안에 남은 일정이 있으면 그 일정이고 없을 때만 `종료`).
     * 값은 분 단위로 세어 24시간을 넘으면 서울 달력의 일수 `D-6`, 이하면 `4시간 19분 후`(1시간 미만 `35분 후`).
     * 시각이 없는 마감 · 끝은 23:59, 시작 · 일정은 00:00으로 본다. 이미 시작한 일정은 `진행 중`이다
     * (서버는 시각 있는 끝이 없는 일정을 시작 분에 지난 것으로 보므로 종일 일정이나 끝이 있는 일정에서만 보인다).
     * 시작 종류가 0분 이하인 것은 늦게 온 응답뿐이고, 마감 · 끝은 그 분까지 다음 일정이라 0분이 정상이며 `임박`이다
     */
    fun nextLine(item: MyActivity, now: Instant): NextLine? {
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
        val target = LocalDateTime.of(next.at.date, time).atZone(SeoulZone).toEpochSecond() / 60
        val minutes = target - now.epochSecond.floorDiv(60)
        if (minutes <= 0) {
            return when (next.type) {
                NextType.RecruitmentStart -> NextLine("모집", PROGRESS, "모집 $PROGRESS")
                NextType.PeriodStart -> NextLine("활동", PROGRESS, "활동 $PROGRESS")
                NextType.Schedule -> NextLine(label, PROGRESS, "$label $PROGRESS")
                else -> NextLine(label, IMMINENT, "$label $IMMINENT")
            }
        }
        val (value, spoken) = remaining(minutes, next.at.date, seoulToday(now))
        return NextLine(label, value, "$label $spoken")
    }

    // 값과 읽는 글
    private fun remaining(minutes: Long, date: LocalDate, today: LocalDate): Pair<String, String> =
        when {
            minutes < 60 -> "${minutes}분 후".let { it to it }

            minutes <= 24 * 60 ->
                (
                    if (minutes % 60 ==
                        0L
                    ) {
                        "${minutes / 60}시간 후"
                    } else {
                        "${minutes / 60}시간 ${minutes % 60}분 후"
                    }
                    )
                    .let { it to it }

            else -> ChronoUnit.DAYS.between(today, date).coerceAtLeast(1)
                .let { "D-$it" to "${it}일 후" }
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
            val picked = group.tracks.filter { it.id in chosen }
            when {
                picked.any { it.place != null } -> laterOverridden = true

                picked.isEmpty() && !laterOverridden && group.tracks.any { it.place != null } ->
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

    /** 행 하나를 화면 읽기로 읽는 글: 제목 → 상태 → 다음 일정 → 장소 → 구분 → 조직 · 프로그램 → 종류 */
    fun rowSpoken(item: MyActivity, now: Instant): String {
        val parts = mutableListOf(item.activity.name)
        status(item)?.let { parts += it.text }
        nextLine(item, now)?.let { parts += it.spoken }
        placeLine(item)?.let { parts += "${ActivityLabels.PLACE} $it" }
        trackLines(item).forEach { parts += "${it.name} ${it.values}" }
        parts += ActivityLabels.hostLine(item.activity.program)
        ProgramKind.label(item.activity.program.kind)?.let { parts += it }
        return parts.joinToString(", ")
    }

    private const val PROGRESS = "진행 중"
    private const val IMMINENT = "임박"
}
