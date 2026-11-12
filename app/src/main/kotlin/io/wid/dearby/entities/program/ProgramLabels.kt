package io.wid.dearby.entities.program

import io.wid.dearby.shared.ui.DearbyCount
import java.time.DateTimeException
import java.time.LocalDate

/** 프로그램 · 조직 화면의 글(시안 ⑤ ⑥ ⑦). 모두 now를 받는 순수 함수다 */
object ProgramLabels {
    /** 프로그램 화면의 개수 줄: `1 모집 중 · 0 모집 예정 · 0 지난 활동`. 개수를 모르면 줄이 없다 */
    fun programCounts(counts: ActivityCounts?): List<DearbyCount> = counts?.let {
        listOf(
            DearbyCount(it.open, "모집 중"),
            DearbyCount(it.upcoming, "모집 예정"),
            DearbyCount(it.closed, "지난 활동"),
        )
    }.orEmpty()

    /** 조직 화면의 개수 줄: `3 프로그램 · 0 모집 중 · 5 지난 활동`(프로그램 목록 응답의 totalCount · activityCounts.open · closed) */
    fun organizationCounts(totalCount: Int, counts: ActivityCounts): List<DearbyCount> = listOf(
        DearbyCount(totalCount, "프로그램"),
        DearbyCount(counts.open, "모집 중"),
        DearbyCount(counts.closed, "지난 활동"),
    )

    /** 조직 화면 프로그램 행의 줄(이름 `최근 활동`, 값 `2026년 10월`) */
    data class LatestActivity(val label: String, val value: String)

    /**
     * 서버의 `latestActivityDate`는 앞으로의 날짜일 수도 있어서(program.md "활동 개수") 오늘 뒤의 날짜에는 `최근 활동`이라 쓰지 않고
     * `활동 예정`이라 쓴다(없던 일을 지난 일처럼 말하지 않으려고). 날짜가 없거나 모양이 틀리면 null
     */
    fun latestActivity(program: Program, today: LocalDate): LatestActivity? {
        val day = program.latestActivityDate?.let { text ->
            try {
                LocalDate.parse(text)
            } catch (_: DateTimeException) {
                null
            }
        } ?: return null
        return LatestActivity(
            label = if (day > today) "활동 예정" else "최근 활동",
            value = "${day.year}년 ${day.monthValue}월",
        )
    }

    /** 행 하나를 화면 읽기로 읽는 글: 이름 → 최근 활동 → 모집 중 n → 조직 → 종류 */
    fun rowSpoken(program: Program, today: LocalDate): String {
        val parts = mutableListOf(program.name)
        latestActivity(program, today)?.let { parts += "${it.label} ${it.value}" }
        program.activityCounts?.open?.takeIf { it > 0 }?.let { parts += "모집 중 ${it}개" }
        program.hostName?.let { parts += it }
        ProgramKind.label(program.kind)?.let { parts += it }
        return parts.joinToString(", ")
    }
}
