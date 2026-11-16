package io.wid.dearby.shared.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 스위치 색. 모양은 Material 3 스위치 그대로 두고(웹의 iOS식 초록 스위치는 따르지 않는다) 색만 맞춘다:
 * 켜짐은 두 모드 모두 청록 채움(#007F80) 트랙에 흰 손잡이, 꺼짐은 바탕색 트랙에 보조색 테두리와 손잡이(회색 채움 없음. 경계 대비 3:1 이상)
 */
@Composable
fun dearbySwitchColors(): SwitchColors {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    return SwitchDefaults.colors(
        checkedTrackColor = TealFill,
        checkedThumbColor = OnTealFill,
        checkedBorderColor = Color.Transparent,
        checkedIconColor = TealFill,
        uncheckedTrackColor = MaterialTheme.colorScheme.background,
        uncheckedBorderColor = muted,
        uncheckedThumbColor = muted,
    )
}
