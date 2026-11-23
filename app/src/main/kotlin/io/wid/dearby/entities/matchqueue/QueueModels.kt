package io.wid.dearby.entities.matchqueue

import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.program.Program
import kotlinx.serialization.Serializable

// 맞춤 대기열 API의 모양(서버 recommendation.md "대기열"). 카드 하나가 시리즈(프로그램) 하나다(2026-11-23)

private const val LABEL_SEPARATORS = "·-–—:,"

/** 그 시리즈의 분야. "분야 덜 보기"는 여기서 고른 [id]를 `tagId`로 보낸다 */
@Serializable
data class QueueField(val id: String, val name: String)

/**
 * 대기열의 카드 한 장. [reasons]는 고른 이유 0~3개로 받은 그대로 칩에 그린다(모르는 글도 그대로).
 * [bookmarked]는 내가 찜했는지(찜과 관심 있어요는 하나다, 2026-11-17), [seen]은 이 자리에 넣은 뒤 본 것으로 세는 반응을 남겼는지다.
 * 카드 하나는 시리즈 하나다(2026-11-23): [program]이 카드의 시리즈, [activity]는 그 시리즈의 대표 활동(모집 중 → 모집 예정 → 가장 최근 기수),
 * [activityCount]는 그 시리즈의 후보 활동 수(1 이상, 서버가 안 주면 1)다. [bookmarked] · [recruitmentAlert]는 대표 활동, [programFollowed] · [seen]은 시리즈 기준이다.
 * 대기열은 모든 공개 활동(모집 중 · 모집 예정 · 모집 마감 · 끝남)에서 고른다(2026-11-23): [recruitmentAlert]는 모집 예정 카드의
 * "열리면 알림"을 걸었는지, [programFollowed]는 모집 마감 · 끝난 카드의 시리즈를 팔로우했는지다(서버가 아직 안 주면 false)
 */
@Serializable
data class QueueItem(
    val activity: ActivitySummary,
    val program: Program,
    val fields: List<QueueField> = emptyList(),
    val reasons: List<String> = emptyList(),
    val bookmarked: Boolean = false,
    val seen: Boolean = false,
    val recruitmentAlert: Boolean = false,
    val programFollowed: Boolean = false,
    val activityCount: Int = 1,
) {
    /** 카드의 id는 대표 활동의 id다(찜 · 열리면 알림 · 반응 신호가 모두 이 id로 간다) */
    val id: String get() = activity.id

    /**
     * 대표 활동을 시리즈 이름 아래에 한 줄로 부르는 이름: 대표 이름이 시리즈 이름으로 시작하고 그 뒤가 남으면 그 뒤
     * (`백엔드 부트캠프 11기` → `11기`), 남는 게 없거나 다르게 시작하면 활동 이름 그대로
     */
    val activityLabel: String
        get() {
            val name = activity.name
            val rest = if (name.startsWith(program.name)) {
                name.removePrefix(program.name).trim { it.isWhitespace() || it in LABEL_SEPARATORS }
            } else {
                ""
            }
            return rest.ifEmpty { name }
        }
}

/** 오늘(서울) 묶음. [personalized]가 false면 모집 상태 순이다(모집 중 → 모집 예정 → 모집 마감 · 끝남) */
@Serializable
data class QueueBundle(
    val date: String = "",
    val items: List<QueueItem> = emptyList(),
    val totalCount: Int = 0,
    val seen: Int = 0,
    val personalized: Boolean = true,
)
