package io.wid.dearby.shared.lib

import java.time.Instant
import java.time.temporal.ChronoUnit

/** 남은 날이 이 값보다 많으면 D-n 대신 날짜를 쓴다(2026-11-17 결정, UI/UX 평가 반영) */
const val DDAY_LIMIT_DAYS = 14L

/**
 * 배지의 남은 시간 글: 늘 "D-n · 무엇"이고, 14일을 넘게 남았으면 D-n 대신 날짜 `12월 24일 · 입과식`이다.
 * [remaining]은 코어 `countdownText`의 글(`D-3` · `4시간 19분 후`), [target]은 그 시각이다. 24시간 이하의 글(`4시간 19분 후`)도 그대로 쓴다
 */
fun ddayWithWhat(remaining: String, what: String, target: Instant, now: Instant): String {
    val days = ChronoUnit.DAYS.between(
        now.atZone(SeoulZone).toLocalDate(),
        target.atZone(SeoulZone).toLocalDate(),
    )
    if (remaining.startsWith("D-") && days > DDAY_LIMIT_DAYS) {
        val date = target.atZone(SeoulZone).toLocalDate()
        return "${date.monthValue}월 ${date.dayOfMonth}일 · $what"
    }
    return "$remaining · $what"
}

/**
 * [ddayWithWhat]와 같은데 목표 시각 대신 남은 날 글(`D-23`)만 안다. 날짜는 오늘(서울)에 n일을 더해 구한다(D-n은 서울 날짜 차이다)
 */
fun ddayWithWhat(remaining: String, what: String, now: Instant): String {
    val days = remaining.removePrefix("D-").toLongOrNull()
    if (remaining.startsWith("D-") && days != null && days > DDAY_LIMIT_DAYS) {
        val date = now.atZone(SeoulZone).toLocalDate().plusDays(days)
        return "${date.monthValue}월 ${date.dayOfMonth}일 · $what"
    }
    return "$remaining · $what"
}
