package io.wid.dearby.shared.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// 웹 `shadow-control`(0 2px 14px rgba(20,32,31,.08))에 가깝게 맞춘 값. Android 그림자는 높이로만 정해져 같은 값이 될 수 없다.
// 그림자색은 Android 9(API 28)부터 먹으므로 그 아래에서는 기본 검정 그림자가 진해지지 않게 높이를 낮춘다
private val ControlShadow = Color(0xFF14201F).copy(alpha = 0.45f)
private val ControlElevation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) 6.dp else 2.dp

/** 떠 있는 카드 · 컨트롤의 그림자(웹 `shadow-control`). 다크는 그림자가 없다([dearbyHairline]만 두른다) */
fun Modifier.dearbyControlShadow(dark: Boolean, shape: Shape): Modifier = if (dark) {
    this
} else {
    shadow(
        ControlElevation,
        shape,
        clip = false,
        ambientColor = ControlShadow,
        spotColor = ControlShadow,
    )
}

/** 떠 있는 카드 · 컨트롤에 두르는 0.5dp 선: 라이트는 검정 3%(그림자의 둘째 층), 다크는 흰색 6%(그림자 대신) */
@Composable
fun dearbyHairline(): BorderStroke =
    BorderStroke(0.5.dp, if (isDearbyDark()) DarkHairline else LightHairline)

/**
 * 섹션 카드(웹 Card): 모서리 16, 면은 바탕색. 라이트는 그림자로, 다크는 0.5dp 흰색 6% 선으로 경계를 낸다.
 * 청록 덧칠(tonal elevation)이 없는 순수한 바탕색이다
 */
@Composable
fun DearbyCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Surface(
        modifier = modifier.dearbyControlShadow(isDearbyDark(), shape),
        shape = shape,
        color = MaterialTheme.colorScheme.background,
        border = dearbyHairline(),
    ) {
        Column(content = content)
    }
}
