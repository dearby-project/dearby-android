package io.wid.dearby.shared.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut

// 전환은 모두 0.3초 안(시스템 기본 전환은 그대로). 화면 전환은 Material 3의 fade through:
// 나가는 쪽이 90ms에 사라지고 들어오는 쪽이 90ms 뒤부터 210ms 동안 나타난다(합 300ms)
object DearbyMotion {
    /** 목록 행에서 상세로 이어지는 공유 요소 전환의 길이 */
    const val SHARED_MILLIS = 300

    fun fadeThroughIn(): EnterTransition = fadeIn(tween(durationMillis = 210, delayMillis = 90))

    fun fadeThroughOut(): ExitTransition = fadeOut(tween(durationMillis = 90))
}
