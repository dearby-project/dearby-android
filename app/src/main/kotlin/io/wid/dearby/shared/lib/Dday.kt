package io.wid.dearby.shared.lib

import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 남은 날이 이 값보다 많으면 D-n 대신 날짜를 쓴다(2026-11-17 결정, UI/UX 평가 반영) */
const val DDAY_LIMIT_DAYS = 14L

/**
 * 남은 날 글 하나(2026-11-18 결정, 웹 · iOS · Android 같은 규칙). 서울 달력의 날 수로 센다:
 * 0일(오늘)은 `오늘`, 1~14일은 `D-3`, 14일을 넘게 남았으면 날짜 `12월 24일 (목)`(올해가 아니면 앞에 연도).
 * 24시간 안으로 남은 시각 글(`4시간 19분 후`)은 쓰지 않는다. 이미 지난 날은 부르는 쪽이 거른다
 */
fun ddayText(target: LocalDate, today: LocalDate): String {
    val days = ChronoUnit.DAYS.between(today, target)
    return when {
        days <= 0 -> "오늘"
        days <= DDAY_LIMIT_DAYS -> "D-$days"
        else -> target.parenthesizedText(today)
    }
}

/** 배지의 남은 날 글: 늘 `D-3 · 무엇`, 오늘이면 `오늘 · 무엇`, 14일을 넘으면 `12월 24일 (목) · 무엇` */
fun ddayWithWhat(what: String, target: LocalDate, today: LocalDate): String =
    "${ddayText(target, today)} · $what"

/** [ddayWithWhat]의 시각 판: 두 시각을 서울 날짜로 바꿔 센다 */
fun ddayWithWhat(what: String, target: Instant, now: Instant): String =
    ddayWithWhat(what, seoulToday(target), seoulToday(now))

/** 날짜 소제목 옆 글처럼 "무엇"이 없는 자리: 14일을 넘으면 날짜가 이미 옆에 있으니 null */
fun ddayShort(target: LocalDate, today: LocalDate): String? {
    val days = ChronoUnit.DAYS.between(today, target)
    return when {
        days < 0 || days > DDAY_LIMIT_DAYS -> null
        else -> ddayText(target, today)
    }
}
