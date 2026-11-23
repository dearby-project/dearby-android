package io.wid.dearby.entities.myactivity

import java.time.Instant
import java.time.LocalDate

/** 줄마다의 다음 날짜가 같은 줄의 묶음. [date]가 null이면 다음 날짜가 없는 줄의 묶음("날짜 없음")이다 */
data class MyActivityDay<T : MyActivityItem>(val date: LocalDate?, val items: List<T>)

/**
 * 줄마다의 다음 날짜(줄 오른쪽 `D-n · 무엇`을 센 그 날, [MyActivityLabels.nextLine]의 `day`)로 묶는다(계약 02 "내 활동 줄의 날짜 묶음").
 * 가까운 날짜부터 쌓고, 다음 날짜가 없는 줄(끝난 활동 · 개인 기록 포함)은 맨 아래 한 묶음이다. 같은 날 안은 받은 순서 그대로다
 */
fun <T : MyActivityItem> List<T>.groupedByNextDay(now: Instant): List<MyActivityDay<T>> {
    val byDay = groupBy { item ->
        (item as? MyActivity)?.let { MyActivityLabels.nextLine(it, now)?.day }
    }
    val dated = byDay.entries.filter { it.key != null }.sortedBy { it.key }
        .map { MyActivityDay(it.key, it.value) }
    return dated + listOfNotNull(byDay[null]?.let { MyActivityDay(null, it) })
}
