package io.wid.dearby.features.cardexchange

import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

/**
 * [active]인 동안 이 화면의 밝기를 끝까지 올린다(계약 "QR 화면이 떠 있는 동안 화면 밝기를 올립니다"). 창의 밝기만 바꾸므로
 * 권한이 필요 없고 시스템 밝기 설정은 그대로다. 꺼지거나 화면에서 사라지면 올리기 전 값으로 되돌린다.
 * [window]를 주면 그 창(대화상자)의 밝기를 올린다
 */
@Composable
fun KeepScreenBright(active: Boolean, window: Window? = null) {
    val target = window ?: LocalActivity.current?.window
    DisposableEffect(active, target) {
        if (!active || target == null) return@DisposableEffect onDispose {}
        val before = target.attributes.screenBrightness
        target.attributes = target.attributes.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        }
        onDispose {
            target.attributes = target.attributes.apply { screenBrightness = before }
        }
    }
}
