package io.wid.dearby.app

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import io.wid.dearby.shared.ui.isDearbyDark

// androidx.activity가 enableEdgeToEdge 기본값으로 쓰는 내비게이션 막대 가림막(버튼 내비게이션일 때만 보인다)
private val LightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

/**
 * 상태 표시줄 · 내비게이션 막대의 아이콘 밝기를 앱의 화면 모드에 맞춘다. MainActivity가 처음 한 번 정한 값은 시스템 설정만 따르므로
 * 앱이 시스템과 다른 모드(설정 › 화면 모드)로 바뀌면 다시 정한다
 */
@Composable
fun SystemBarsEffect() {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val dark = isDearbyDark()
    DisposableEffect(activity, dark) {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
            navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { dark },
        )
        onDispose {}
    }
}
