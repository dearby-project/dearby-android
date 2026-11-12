package io.wid.dearby.entities.matchqueue

import java.time.Duration

/**
 * 맞춤 대기열이 서버에 보낼 신호(시안 "맞춤 대기열 화면", 계약 "맞춤 대기열"). 프로그램 id 기준이다.
 * 신호를 받는 서버 API가 아직 없어 [send]는 아무것도 하지 않는다: 화면은 이것만 부르고, API가 생기면 이 함수만 채운다
 */
enum class QueueSignal {
    /** 관심 없음 */
    DISMISS,

    /** 건너뛰기: 카드를 본 지 [SKIP_EARLY_WITHIN] 안 */
    SKIP_EARLY,

    /** 건너뛰기: 그보다 오래 본 뒤 */
    COMPLETE,

    /** 팔로우(프로그램 팔로우) */
    LIKE,

    /** 카드나 ⓘ를 눌러 프로그램 화면을 봄 */
    OPEN_DETAIL,

    /** ⋯ 메뉴의 "이 분야는 덜 보기" */
    LESS_FIELD,
    ;

    companion object {
        /** 건너뛰기를 [SKIP_EARLY]로 보는 시간 */
        val SKIP_EARLY_WITHIN: Duration = Duration.ofSeconds(3)

        /** 신호를 보낸다. 지금은 보낼 곳이 없다 */
        @Suppress("UNUSED_PARAMETER")
        fun send(signal: QueueSignal, programId: String) = Unit
    }
}
