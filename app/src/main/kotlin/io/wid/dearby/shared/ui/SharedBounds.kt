package io.wid.dearby.shared.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

/** 목록 행에서 상세로 이어지는 공유 요소 전환의 범위. 이동 그래프를 감싼 `SharedTransitionLayout`이 채운다(없으면 전환 없이 그린다) */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** 지금 그리는 이동 화면의 전환 범위(`composable`의 `AnimatedContentScope`). 공유 요소를 쓰는 화면이 채운다 */
val LocalSharedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * 같은 [key]를 가진 두 화면의 요소를 이어 주는 공유 요소 전환(시안 ③ "홈의 썸네일이 커버로 커지고 글 줄은 제자리에서 자람").
 * 이동 그래프의 화면 안에서만 쓴다. 길이는 [DearbyMotion.SHARED_MILLIS]로 0.3초 안이다
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.dearbySharedBounds(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalSharedVisibilityScope.current ?: return this
    return with(shared) {
        sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibility,
            boundsTransform = { _, _ -> tween(DearbyMotion.SHARED_MILLIS) },
        )
    }
}

/** 이동 그래프를 감싸 목록 행에서 상세로 이어지는 공유 요소 전환을 켠다 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun DearbySharedTransitions(content: @Composable () -> Unit) {
    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this, content = content)
    }
}
