package io.wid.dearby.entities.matchqueue

import io.wid.dearby.core.countdownText
import io.wid.dearby.shared.lib.DDAY_LIMIT_DAYS
import io.wid.dearby.shared.lib.SeoulZone
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * 카드 마감 캡슐의 글. 남은 시간 글자는 코어의 `countdownText`가 정한다: 24시간 넘게 남으면 `D-6`(서울 날짜 차),
 * 24시간 이하면 `4시간 19분 후`, 1시간 미만이면 `35분 후`. 이미 지났으면 `진행 중`이다. 두 시각은 서울 벽시계다
 */
fun queueDday(target: LocalDateTime, now: LocalDateTime): String {
    val remaining = countdownText(
        now.atZone(SeoulZone).toEpochSecond(),
        target.atZone(SeoulZone).toEpochSecond(),
    ) ?: return "진행 중"
    // 14일을 넘게 남았으면 D-n 대신 날짜(2026-11-17 결정)
    val days = ChronoUnit.DAYS.between(now.toLocalDate(), target.toLocalDate())
    return if (remaining.startsWith("D-") && days > DDAY_LIMIT_DAYS) {
        "${target.monthValue}월 ${target.dayOfMonth}일"
    } else {
        remaining
    }
}
