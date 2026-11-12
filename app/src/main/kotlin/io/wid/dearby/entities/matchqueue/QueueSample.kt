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
            fields = listOf(),
            desc = "카카오 현업 멘토와 6개월 풀스택·AI·클라우드 집중 과정, 수료 뒤 채용 연계",
            counts = listOf(1, 0, 0),
            activityIds = listOf("1288"),
        ),
        QueueProgram(
            id = "42",
            kind = "BOOTCAMP",
            title = "크래프톤 정글",
            organization = "크래프톤",
            cover = R.drawable.queue_cover_42,
            reasons = listOf(similar),
            opensAt = LocalDateTime.of(2026, 12, 28, 0, 0),
            fields = listOf(),
            desc = "크래프톤이 만든 5개월 합숙 SW 개발자 양성 과정, 대전 유성 캠퍼스",
            counts = listOf(0, 3, 0),
            activityIds = listOf(),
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
            fields = listOf("데이터·AI", "웹·앱"),
            desc = "삼성 청년 SW·AI 아카데미, 1년 무료 교육과 월 지원금, 수료 뒤 취업 지원까지",
            counts = listOf(1, 0, 16),
            activityIds = listOf("1287"),
        ),
        QueueProgram(
            id = "62",
            kind = "CONFERENCE",
            title = "삼성 AI 포럼",
            organization = "삼성전자",
            cover = R.drawable.queue_cover_62,
            reasons = listOf(followSamsung),
            fields = listOf(),
            desc = "",
            counts = listOf(0, 0, 0),
            activityIds = listOf(),
        ),
        QueueProgram(
            id = "21",
            kind = "BOOTCAMP",
            title = "현대자동차그룹 소프티어 부트캠프",
            organization = "현대자동차그룹",
            cover = R.drawable.queue_cover_21,
            reasons = listOf(similar),
            deadline = LocalDateTime.of(2026, 11, 3, 14, 0),
            fields = listOf(),
            desc = "현대자동차그룹 SW 인재 양성 부트캠프, 수료 뒤 현대차그룹 채용 전형 연계",
            counts = listOf(1, 0, 0),
            activityIds = listOf("1280"),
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
            fields = listOf(),
            desc = "SK텔레콤 AI 인재 양성 10주 집중 과정, 이론·실습과 해커톤",
            counts = listOf(1, 0, 0),
            activityIds = listOf("1290"),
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
            fields = listOf(),
            desc = "SK가 키우는 AI 전문가 2년 과정, 교육비 전액 지원",
            counts = listOf(1, 0, 0),
            activityIds = listOf("1295"),
        ),
    )

    /** 프로그램 화면 "모집 중" 행에 쓰는 예시 활동(웹 `QUEUE_ACTIVITIES`) */
    val activities: List<QueueActivity> = listOf(
        QueueActivity(
            id = "1280",
            kind = "BOOTCAMP",
            title = "현대자동차그룹 소프티어 부트캠프 9기",
            host = "현대자동차그룹 · 소프티어 부트캠프",
            cover = R.drawable.queue_cover_21,
            deadline = LocalDateTime.of(2026, 11, 3, 14, 0),
            placeShort = "서울 강남구",
        ),
        QueueActivity(
            id = "1290",
            kind = "BOOTCAMP",
            title = "FLY AI Challenger 10기",
            host = "SK텔레콤 · SKT FLY AI Challenger",
            logo = R.drawable.queue_logo_41,
            color = 0xFFEAAB4A,
            deadline = LocalDateTime.of(2026, 11, 8, 23, 59),
            placeShort = "서울 관악구",
        ),
        QueueActivity(
            id = "1287",
            kind = "BOOTCAMP",
            title = "SSAFY 17기",
            host = "삼성 · SSAFY",
            logo = R.drawable.queue_logo_13,
            cover = R.drawable.queue_cover_13,
            deadline = LocalDateTime.of(2026, 11, 9, 17, 0),
            placeShort = "캠퍼스별로 달라요",
        ),
        QueueActivity(
            id = "1288",
            kind = "BOOTCAMP",
            title = "카카오테크 부트캠프 5기",
            host = "카카오 · 카카오테크 부트캠프",
            logo = R.drawable.queue_logo_22,
            cover = R.drawable.queue_cover_22,
            deadline = LocalDateTime.of(2026, 11, 15, 23, 59),
            placeShort = "성남 분당구",
        ),
        QueueActivity(
            id = "1295",
            kind = "BOOTCAMP",
            title = "SK AIGEN 1기",
            host = "SK · AIGEN",
            logo = R.drawable.queue_logo_sk,
            color = 0xFFD0102A,
            deadline = LocalDateTime.of(2026, 11, 15, 23, 59),
        ),
    )
}
