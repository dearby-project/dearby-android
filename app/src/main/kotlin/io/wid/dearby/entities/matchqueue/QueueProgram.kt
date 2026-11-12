package io.wid.dearby.entities.matchqueue

import androidx.annotation.DrawableRes
import java.time.LocalDateTime

/** 카드 위 태그 칩 하나(시안 ㉒). [icon]은 칩 앞 그림의 이름이고 없으면 글만 그린다 */
data class QueueTag(val icon: String?, val text: String)

/** 이 프로그램이 대기열에 오른 까닭 한 줄(서버가 줄 값). [follow]는 팔로우 근거(반짝이), 아니면 비슷한 프로그램(하트) */
data class QueueReason(val text: String, val follow: Boolean = false)

/**
 * 맞춤 대기열의 프로그램 한 장. 서버에 대기열 API가 없어 [QueueSample]의 예시로만 움직인다.
 * 커버가 없으면 [color] 바탕 위쪽에 [logo]를 둔다. 모집 중이면 [deadline], 모집 예정이면 [opensAt]을 쓴다(서울 시각)
 */
data class QueueProgram(
    val id: String,
    /** 서버 program.md의 종류 코드(`BOOTCAMP` 등) */
    val kind: String,
    val title: String,
    val organization: String,
    @DrawableRes val logo: Int? = null,
    @DrawableRes val cover: Int? = null,
    val color: Long? = null,
    val tags: List<QueueTag> = emptyList(),
    val reasons: List<QueueReason> = emptyList(),
    val deadline: LocalDateTime? = null,
    val opensAt: LocalDateTime? = null,
    /** 프로그램 화면의 분야 칩 */
    val fields: List<String> = emptyList(),
    val desc: String = "",
    /** 모집 중 · 모집 예정 · 지난 활동 개수 */
    val counts: List<Int> = listOf(0, 0, 0),
    /** 이 프로그램의 모집 중 예시 활동 id([QueueSample.activities]에서 찾는다) */
    val activityIds: List<String> = emptyList(),
)

/** 프로그램 화면 "모집 중"에 싣는 예시 활동 한 줄. 서버에 없는 활동이라 눌러도 열리지 않고 표시만 한다 */
data class QueueActivity(
    val id: String,
    val kind: String,
    val title: String,
    val host: String,
    @DrawableRes val logo: Int? = null,
    @DrawableRes val cover: Int? = null,
    val color: Long? = null,
    val deadline: LocalDateTime,
    val placeShort: String? = null,
)
