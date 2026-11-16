package io.wid.dearby.entities.matchqueue

import io.wid.dearby.core.countdownText
import io.wid.dearby.shared.lib.SeoulZone
import java.time.LocalDateTime

/**
 * 카드 마감 캡슐의 글. 남은 시간 글자는 코어의 `countdownText`가 정한다: 24시간 넘게 남으면 `D-6`(서울 날짜 차),
 * 24시간 이하면 `4시간 19분 후`, 1시간 미만이면 `35분 후`. 이미 지났으면 `진행 중`이다. 두 시각은 서울 벽시계다
 */
fun queueDday(target: LocalDateTime, now: LocalDateTime): String = countdownText(
    now.atZone(SeoulZone).toEpochSecond(),
    target.atZone(SeoulZone).toEpochSecond(),
) ?: "진행 중"
