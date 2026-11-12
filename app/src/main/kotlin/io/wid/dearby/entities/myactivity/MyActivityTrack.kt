package io.wid.dearby.entities.myactivity

import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.activity.SchedulePhase
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.StartOfDay
import java.time.Instant
import java.time.LocalDateTime

/** 진행 트랙 칸의 상태: 지난 칸(청록 채움) · 지금 칸(청록 테두리) · 남은 칸(비활성 회색) */
enum class TrackState(val spoken: String) {
    Past("지남"),
    Current("현재"),
    Upcoming("남음"),
}

data class TrackCell(val name: String, val state: TrackState)

/** 보이는 칸([cells], 많아야 [MyActivityTrack.WINDOW])과 창 뒤에 남은 칸 수([more], 막대 끝 `+N`) */
data class ProgressTrack(val cells: List<TrackCell>, val more: Int) {
    /** 행 읽기 글 끝에 붙는 글: `진행 지원 현재, 면접 남음 외 2단계` */
    val spoken: String
        get() = "진행 " + cells.joinToString(", ") { "${it.name} ${it.state.spoken}" } +
            if (more > 0) " 외 ${more}단계" else ""
}

/**
 * 내 활동 행의 진행 트랙(시안 ① ⑧-0 ㉗-a, iOS와 같은 규칙). 칸은 첫 칸(`지원`, 행사 프로그램은 `등록`) + 선발 일정 +
 * 활동 일정이고, 상태는 서버가 계산한 상태와 사용자가 남긴 단계 결과로 정해진다. 이 앱이 단계를 통과 · 탈락으로 표시하지 않는다
 */
object MyActivityTrack {
    const val WINDOW = 4

    /** 트랙이 없는 행이면 null: 선발 중 · 대기 중 · 참여 중이고 앱 참여 신청이 아닌 행만 있다 */
    fun of(item: MyActivity, now: Instant): ProgressTrack? {
        val status = item.status
        val inProgress = status == MyActivityStatus.Selecting ||
            status == MyActivityStatus.Waiting ||
            status == MyActivityStatus.Participating
        if (!inProgress || item.approvalStatus != null) return null

        val selection = item.resolved.schedules.filter { it.phase == SchedulePhase.Selection }
        val activity = item.resolved.schedules.filter { it.phase == SchedulePhase.Activity }
        val schedules = selection + activity
        val first = if (item.activity.program.mode == "EVENT") "등록" else "지원"
        val names = listOf(first) + schedules.map { it.title }
        // 첫 칸 + 선발 칸은 0..lastSelection, 활동 칸은 그 뒤다
        val lastSelection = selection.size

        // pastEnd 앞의 칸은 지난 칸, current는 지금 칸(없을 수 있다), 나머지는 남은 칸
        val pastEnd: Int
        val current: Int?
        when (status) {
            MyActivityStatus.Selecting -> {
                val recruiting = item.activity.recruitmentStatus
                val stage = schedules.indexOfFirst { it.id == item.currentStageId }
                if (recruiting == RecruitmentStatus.Open ||
                    recruiting == RecruitmentStatus.Upcoming
                ) {
                    pastEnd = 0
                    current = 0
                } else if (stage >= 0) {
                    pastEnd = stage + 1
                    current = stage + 1
                } else {
                    pastEnd = 1
                    current = null
                }
            }

            MyActivityStatus.Waiting -> {
                pastEnd = lastSelection + 1
                current = null
            }

            else -> {
                if (activity.isEmpty()) {
                    pastEnd = names.size
                    current = null
                } else {
                    val started = activity.indexOfLast { it.startedBy(now) }
                    current = lastSelection + 1 + maxOf(started, 0)
                    pastEnd = current
                }
            }
        }

        val cells = names.mapIndexed { i, name ->
            TrackCell(
                name,
                when {
                    i < pastEnd -> TrackState.Past
                    i == current -> TrackState.Current
                    else -> TrackState.Upcoming
                },
            )
        }
        // 보이는 창: 기준 칸(지금 칸, 없으면 첫 남은 칸, 없으면 마지막)이 창의 끝 쪽에 오게 한다
        val reference = current ?: pastEnd.coerceAtMost(cells.lastIndex)
        val start = maxOf(0, reference - (WINDOW - 1))
        val end = minOf(cells.size, start + WINDOW)
        return ProgressTrack(cells.subList(start, end), cells.size - end)
    }

    // 활동 일정이 시작했는가: 시작 날짜와 시각(없으면 00:00, 서울)이 지금 이전이다. 글자 날짜뿐이면 시작하지 않은 것으로 본다
    private fun MyActivitySchedule.startedBy(now: Instant): Boolean {
        val moment = from ?: return false
        val at = LocalDateTime.of(moment.date, moment.time ?: StartOfDay).atZone(SeoulZone)
        return !at.toInstant().isAfter(now)
    }
}
