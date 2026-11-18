package io.wid.dearby.entities.matchqueue

import io.wid.dearby.entities.activity.ActivityRange
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.shared.lib.EndOfDay
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.StartOfDay
import io.wid.dearby.shared.lib.ddayWithWhat
import java.time.Instant
import java.time.LocalDateTime

/**
 * 카드 마감 캡슐의 글(2026-11-18 결정, 모든 화면 같은 규칙): `D-3 · 마감`, 오늘이면 `오늘 · 마감`, 14일을 넘으면 `12월 24일 (목) · 마감`.
 * 모집 예정이면 시작을 센다(`D-3 · 모집 시작`). 기준 시각은 마감(시각이 없으면 23:59), 시작(시각이 없으면 00:00)이다.
 * 날짜를 모르거나 그 시각이 이미 지났으면 null(캡슐을 그리지 않는다)
 */
fun queueDday(status: RecruitmentStatus, recruitment: ActivityRange, now: Instant): String? {
    val upcoming = status == RecruitmentStatus.Upcoming
    val moment = (if (upcoming) recruitment.from else recruitment.to) ?: return null
    val time = moment.time ?: if (upcoming) StartOfDay else EndOfDay
    val target = LocalDateTime.of(moment.date, time).atZone(SeoulZone).toInstant()
    if (target.isBefore(now)) return null
    return ddayWithWhat(if (upcoming) "모집 시작" else "마감", target, now)
}
