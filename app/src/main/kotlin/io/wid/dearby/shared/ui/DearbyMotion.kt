package io.wid.dearby.shared.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.NavBackStackEntry

// 전환은 기본 부품의 것을 살린다(2026-11-17 결정: Navigation Compose 기본 enter/exit, ModalBottomSheet, AnimatedVisibility ·
// animateItem, 예측형 뒤로 가기). 직접 만든 긴 전환은 두지 않는다. 기기의 "동작 줄이기"(애니메이션 배율 0)면 화면 전환을 없앤다
object DearbyMotion {
    /** 목록 행에서 상세로 이어지는 공유 요소 전환의 길이 */
    const val SHARED_MILLIS = 300

    // 화면 전환 페이드의 길이. Navigation Compose 기본(700ms)은 느려 300ms로 되돌렸다(2026-11-17 결정). 동작 줄이기면 바로 바꾼다
    private const val NAV_FADE_MILLIS = 300

    fun enter(
        reduce: Boolean,
    ): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = if (reduce) {
        { EnterTransition.None }
    } else {
        { fadeIn(animationSpec = tween(NAV_FADE_MILLIS)) }
    }

    fun exit(
        reduce: Boolean,
    ): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = if (reduce) {
        { ExitTransition.None }
    } else {
        { fadeOut(animationSpec = tween(NAV_FADE_MILLIS)) }
    }
}
