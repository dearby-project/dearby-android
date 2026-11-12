package io.wid.dearby.entities.matchqueue

import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * 카드 마감 캡슐의 글(웹 `ddayOf`와 같은 규칙, 시안 2026-11-03): 24시간 넘게 남으면 `D-6`(서울 날짜 차),
 * 24시간 이하면 `4시간 19분 후`, 1시간 미만이면 `35분 후`, 이미 지났으면 `진행 중`
 */
fun queueDday(target: LocalDateTime, now: LocalDateTime): String {
    val left = Duration.between(now, target)
    if (left.isNegative || left.isZero) return "진행 중"
    if (left >
        Duration.ofDays(1)
    ) {
        return "D-${ChronoUnit.DAYS.between(now.toLocalDate(), target.toLocalDate())}"
    }
    val minutes = left.toMinutes()
    val hours = minutes / 60
    return if (hours > 0) "${hours}시간 ${minutes % 60}분 후" else "${minutes}분 후"
}
