package io.wid.dearby.entities.myactivity

import java.time.LocalDate

/** 참여 이력의 날짜 하나와 그 날의 기록(서버 순서). 개인 기록도 날짜(시작 달 1일)에 섞여 든다 */
data class MyActivityDay(val date: LocalDate, val items: List<MyActivityItem>)

/** 서버의 `date`(참여 이력의 날짜)로 묶는다. 과거가 위, 같은 날은 서버 순서를 지킨다 */
fun List<MyActivityItem>.groupedByDate(): List<MyActivityDay> =
    sortedBy { it.date }.groupBy { it.date }.map { (date, items) -> MyActivityDay(date, items) }
