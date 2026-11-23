package io.wid.dearby.entities.matchqueue

import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivityRange
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.PastActivityLabels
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
 * 날짜를 모르거나 그 시각이 이미 지났으면 null(캡슐을 그리지 않는다). 모집 마감 · 끝난 활동은 셀 날이 없어 늘 null이다
 * (개설자가 일찍 닫은 활동의 마감 날짜는 아직 오지 않았어도 센 적이 없다)
 */
fun queueDday(status: RecruitmentStatus, recruitment: ActivityRange, now: Instant): String? {
    if (status == RecruitmentStatus.Closed) return null
    val upcoming = status == RecruitmentStatus.Upcoming
    val moment = (if (upcoming) recruitment.from else recruitment.to) ?: return null
    val time = moment.time ?: if (upcoming) StartOfDay else EndOfDay
    val target = LocalDateTime.of(moment.date, time).atZone(SeoulZone).toInstant()
    if (target.isBefore(now)) return null
    return ddayWithWhat(if (upcoming) "모집 시작" else "마감", target, now)
}

/**
 * 카드의 모집 상태 글(2026-11-23 계약 "카드에 모집 상태를 보입니다"): `모집 중` · `모집 예정`, 모집이 끝났으면 지난 활동 행과 같은 규칙으로
 * 활동 기간이 끝났으면 `활동 종료`, 아니면 `모집 마감`. 모르는 상태는 null(칩을 그리지 않는다)
 */
fun queueStatusText(activity: ActivitySummary, now: Instant): String? =
    when (activity.recruitmentStatus) {
        RecruitmentStatus.Open, RecruitmentStatus.Upcoming ->
            ActivityLabels.statusBadge(activity.recruitmentStatus)

        RecruitmentStatus.Closed -> PastActivityLabels.statusLine(activity, now)?.label
            ?: "모집 마감"

        RecruitmentStatus.Unknown -> null
    }
