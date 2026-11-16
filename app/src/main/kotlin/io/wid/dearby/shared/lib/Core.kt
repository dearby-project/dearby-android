package io.wid.dearby.shared.lib

import io.wid.dearby.core.CalendarDate
import java.time.LocalDate

// 공용 코어(vendor/dearby-core, 패키지 io.wid.dearby.core)에 값을 넘길 때의 변환. 코어는 서울 달력의 날짜와
// 1970-01-01T00:00:00Z부터의 초를 받는다(밀리초가 아니다). 화면 글자는 코어가 정하고 앱은 받은 그대로 놓는다(README "공용 코어")

/** 코어의 날짜(서울 달력) */
fun LocalDate.toCore(): CalendarDate = CalendarDate(year, monthValue, dayOfMonth)

/** 그 서울 날짜가 시작하는 순간(코어의 `now` 자리에 "오늘"을 넘길 때 쓴다) */
fun LocalDate.seoulEpochSecond(): Long = atStartOfDay(SeoulZone).toEpochSecond()
