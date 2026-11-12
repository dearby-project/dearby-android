package io.wid.dearby.entities.matchqueue

import io.wid.dearby.R
import java.time.LocalDateTime

/**
 * 오늘의 맞춤 대기열 예시 7개(웹 `entities/activity/api/sample.ts`의 QUEUE_PROGRAMS와 같은 내용, 시안 ㉒-0).
 * 서버에 대기열 API가 생기면 이 파일을 걷는다. 지금 볼 카드가 [SEEN] 번째이고 그 앞은 본 것이다
 */
object QueueSample {
    /** 예시의 지금(시안 상태 표시줄 9:41, 서울 시각). 마감 D-day가 이 시각을 기준으로 한다 */
    val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 3, 9, 41)

    /** 시안 ①의 "3개 봤어요" */
    const val SEEN = 3

    private val similar = QueueReason("관심 표시한 프로그램과 비슷해요")
    private val followSamsung = QueueReason("삼성을 팔로우해요", follow = true)

    val programs: List<QueueProgram> = listOf(
        QueueProgram(
            id = "22",
            kind = "BOOTCAMP",
            title = "카카오테크 부트캠프",
            organization = "카카오",
            logo = R.drawable.queue_logo_22,
            cover = R.drawable.queue_cover_22,
            reasons = listOf(similar),
            deadline = LocalDateTime.of(2026, 11, 15, 23, 59),
        ),
        QueueProgram(
            id = "42",
            kind = "BOOTCAMP",
            title = "크래프톤 정글",
            organization = "크래프톤",
            cover = R.drawable.queue_cover_42,
            reasons = listOf(similar),
            opensAt = LocalDateTime.of(2026, 12, 28, 0, 0),
        ),
        QueueProgram(
            id = "13",
            kind = "BOOTCAMP",
            title = "SSAFY",
            organization = "삼성",
            logo = R.drawable.queue_logo_13,
            cover = R.drawable.queue_cover_13,
            tags = listOf(
                QueueTag("eligibility", "전공 무관"),
                QueueTag("period", "2027년 1월 · 1년"),
                QueueTag("free", "무료"),
                QueueTag("benefit", "월 지원금"),
                QueueTag("field", "데이터·AI"),
            ),
            reasons = listOf(followSamsung, similar),
            deadline = LocalDateTime.of(2026, 11, 9, 17, 0),
        ),
        QueueProgram(
            id = "62",
            kind = "CONFERENCE",
            title = "삼성 AI 포럼",
            organization = "삼성전자",
            cover = R.drawable.queue_cover_62,
            reasons = listOf(followSamsung),
        ),
        QueueProgram(
            id = "21",
            kind = "BOOTCAMP",
            title = "현대자동차그룹 소프티어 부트캠프",
            organization = "현대자동차그룹",
            cover = R.drawable.queue_cover_21,
            reasons = listOf(similar),
            deadline = LocalDateTime.of(2026, 11, 3, 14, 0),
        ),
        QueueProgram(
            id = "41",
            kind = "BOOTCAMP",
            title = "SKT FLY AI Challenger",
            organization = "SK텔레콤",
            logo = R.drawable.queue_logo_41,
            color = 0xFFEAAB4A,
            reasons = listOf(similar),
            deadline = LocalDateTime.of(2026, 11, 8, 23, 59),
        ),
        QueueProgram(
            id = "43",
            kind = "BOOTCAMP",
            title = "AIGEN",
            organization = "SK",
            logo = R.drawable.queue_logo_sk,
            color = 0xFFD0102A,
            reasons = listOf(similar),
            deadline = LocalDateTime.of(2026, 11, 15, 23, 59),
        ),
    )
}
