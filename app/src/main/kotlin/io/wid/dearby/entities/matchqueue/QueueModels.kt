package io.wid.dearby.entities.matchqueue

import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.program.Program
import kotlinx.serialization.Serializable

// 맞춤 대기열 API의 모양(서버 recommendation.md "대기열"). 카드 하나가 활동 하나다

/** 그 시리즈의 분야. "분야 덜 보기"는 여기서 고른 [id]를 `tagId`로 보낸다 */
@Serializable
data class QueueField(val id: String, val name: String)

/**
 * 대기열의 카드 한 장. [reasons]는 고른 이유 0~3개로 받은 그대로 칩에 그린다(모르는 글도 그대로).
 * [bookmarked]는 내가 찜했는지(찜과 관심 있어요는 하나다, 2026-11-17), [seen]은 이 자리에 넣은 뒤 본 것으로 세는 반응을 남겼는지다
 */
@Serializable
data class QueueItem(
    val activity: ActivitySummary,
    val program: Program,
    val fields: List<QueueField> = emptyList(),
    val reasons: List<String> = emptyList(),
    val bookmarked: Boolean = false,
    val seen: Boolean = false,
) {
    val id: String get() = activity.id
}

/** 오늘(서울) 묶음. [personalized]가 false면 마감이 가까운 순이다 */
@Serializable
data class QueueBundle(
    val date: String = "",
    val items: List<QueueItem> = emptyList(),
    val totalCount: Int = 0,
    val seen: Int = 0,
    val personalized: Boolean = true,
)
