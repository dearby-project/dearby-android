package io.wid.dearby.shared.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import io.wid.dearby.R
import kotlin.math.roundToInt

/**
 * Live 방송 아이콘(가운데 점 + 양쪽 호 둘씩). 직접 만든 Lottie `res/raw/live.json`을 그린다(원본은 디자인 시스템 `static/lottie/live.json`,
 * 같은 내용을 iOS도 쓴다. 24 격자 · 선 1.8 · 둥근 끝, 60fps 84프레임 = 1.4초 고리).
 *
 * - 꺼짐: 0프레임(정지 아이콘)에 세우고 보조 글자색(`onSurfaceVariant`)
 * - 켜짐: 강조색(`primary`, 청록)으로 0프레임부터 고리로 돈다. 첫 프레임과 끝 프레임이 정지 아이콘이라 이음매가 없다
 * - 켜짐 → 꺼짐: 남은 고리를 두 배 빠르게 끝까지 돌려 정지 아이콘에서 멈춘다(짧은 전환)
 * - 동작 줄이기(애니메이션 배율 0, [rememberReduceMotion]): 움직이지 않고 0프레임에 세운 채 색만 바꾼다
 *
 * 색은 Lottie 자료에 검정으로 두고 런타임에 모든 모양(`**`)의 선 · 채움 색을 바꾼다. 화면 읽기에서는 숨긴다(이름은 단추가 준다)
 */
@Composable
fun DearbyLiveIcon(on: Boolean, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.live))
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(on, reduce, composition) {
        val loopMillis = composition?.duration ?: return@LaunchedEffect

        // 남은 고리를 [speed]배로 끝까지 돈다
        suspend fun finish(speed: Float) {
            val millis = ((1f - progress.value) * loopMillis / speed).roundToInt()
            progress.animateTo(1f, tween(millis, easing = LinearEasing))
            progress.snapTo(0f)
        }
        when {
            reduce -> progress.snapTo(0f)
            on -> while (true) finish(1f)
            progress.value > 0f -> finish(2f)
        }
    }
    val color = (
        if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        ).toArgb()
    val dynamicProperties = rememberLottieDynamicProperties(
        rememberLottieDynamicProperty(LottieProperty.STROKE_COLOR, color, "**"),
        rememberLottieDynamicProperty(LottieProperty.COLOR, color, "**"),
    )
    LottieAnimation(
        composition = composition,
        progress = { progress.value },
        modifier = modifier.size(size).clearAndSetSemantics { },
        dynamicProperties = dynamicProperties,
    )
}
