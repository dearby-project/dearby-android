package io.wid.dearby.entities.matchqueue

import java.time.Duration

/**
 * 맞춤 대기열이 서버에 남기는 반응(서버 recommendation.md "신호"). 활동 id(카드의 대표 활동)로 보낸다.
 * 직접 누르는 것은 [BOOKMARK](찜) · [DISMISS] · [LESS_FIELD] · [HIDE_PROGRAM] · [INELIGIBLE], 화면이 저절로 남기는 것은
 * [COMPLETE] · [SKIP_EARLY] · [OPEN_DETAIL]이다
 */
enum class QueueSignal(val code: String) {
    /** 찜(`PUT /v1/bookmarks/{activityId}`, 다시 누르면 `DELETE`). 신호 API로 보내지 않는다 */
    BOOKMARK("BOOKMARK"),

    /** 관심 없어요: 서버가 그 시리즈 전체를 다시 안 보이게 한다(2026-11-23, 결과는 [HIDE_PROGRAM]과 같다) */
    DISMISS("DISMISS"),

    /** 분야 덜 보기(+ 그 카드 `fields`의 id) */
    LESS_FIELD("LESS_FIELD"),

    /** 이 시리즈 숨기기: 그 시리즈 전체가 빠진다 */
    HIDE_PROGRAM("HIDE_PROGRAM"),

    /** 지원 자격이 안 돼요: 그 대표 활동만 빠지고, 시리즈에 다른 후보가 있으면 서버가 다음 대표로 카드를 남긴다 */
    INELIGIBLE("INELIGIBLE"),

    /** 넘김: 카드를 본 지 [SKIP_EARLY_WITHIN] 뒤 */
    COMPLETE("COMPLETE"),

    /** 넘김: 카드를 본 지 [SKIP_EARLY_WITHIN] 안 */
    SKIP_EARLY("SKIP_EARLY"),

    /** 카드나 ⓘ를 눌러 시리즈 화면을 봄(본 수에 세지 않는다) */
    OPEN_DETAIL("OPEN_DETAIL"),
    ;

    /**
     * 카드를 묶음에서 빼는 반응(서버가 다음에 읽을 때 거른다). [INELIGIBLE]은 시리즈에 다른 후보가 없을 때([QueueItem.activityCount]가 1 이하)만 뺀다.
     * 후보가 더 있으면 카드가 다음 대표로 남으니 묶음을 다시 받아 바꾼다([MatchQueueStore.react])
     */
    fun removesCard(item: QueueItem): Boolean = when (this) {
        DISMISS, HIDE_PROGRAM, LESS_FIELD -> true
        INELIGIBLE -> item.activityCount <= 1
        else -> false
    }

    /** 그 시리즈 전체를 빼는 반응(카드 하나가 시리즈 하나라 같은 시리즈의 다른 카드도 함께 빠진다) */
    val removesProgram: Boolean get() = this == DISMISS || this == HIDE_PROGRAM

    /** 본 것으로 세는 반응(서버와 같다. [OPEN_DETAIL]은 세지 않는다) */
    val counts: Boolean get() = this != OPEN_DETAIL

    companion object {
        /** 넘김을 [SKIP_EARLY]로 보는 시간 */
        val SKIP_EARLY_WITHIN: Duration = Duration.ofSeconds(3)
    }
}
