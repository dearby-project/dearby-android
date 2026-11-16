package io.wid.dearby.shared.lib

import io.wid.dearby.core.dateText
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

// 서버가 주는 날짜 · 시각은 서울(Asia/Seoul)의 달력 날짜와 벽시계 시각이다(activity.md "날짜와 시각").
// 기기 시간대와 상관없이 같은 글자가 나오도록 오늘 · 지금은 늘 서울 기준으로 센다. 모두 now를 받는 순수 함수다

val SeoulZone: ZoneId = ZoneId.of("Asia/Seoul")

/** 지금 서울의 날짜 */
fun seoulToday(now: Instant): LocalDate = now.atZone(SeoulZone).toLocalDate()

private val Weekdays = listOf("월", "화", "수", "목", "금", "토", "일")

private fun LocalDate.weekday(): String = Weekdays[dayOfWeek.value - 1]

/** `11월 9일 (월)`. 올해([today]의 해)가 아니면 앞에 `2027년 `이 붙는다. 글자는 코어의 `dateText`가 정한다 */
fun LocalDate.parenthesizedText(today: LocalDate): String =
    dateText(toCore(), today.seoulEpochSecond()) ?: toString()

/** 요일 `월요일`(참여 이력의 날짜 글) */
fun LocalDate.weekdayText(): String = "${weekday()}요일"

/** 24시간제 `17:00` */
fun LocalTime.clockText(): String = String.format(Locale.ROOT, "%02d:%02d", hour, minute)

/** 시각이 없는 마감은 그날 23:59로 본다(서버의 모집 상태 규칙이자 시안의 표시 규칙) */
val EndOfDay: LocalTime = LocalTime.of(23, 59)

/** 시각이 없는 시작은 그날 00:00으로 본다 */
val StartOfDay: LocalTime = LocalTime.MIDNIGHT
