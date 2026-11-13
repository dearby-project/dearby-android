package io.wid.dearby.shared.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable

/** 스위치 색: 꺼짐은 흰 트랙에 보조색(#6E6E73) 테두리와 손잡이, 켜짐은 청록 트랙(직업 시안). 회색 채움은 쓰지 않는다 */
@Composable
fun dearbySwitchColors(): SwitchColors {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    return SwitchDefaults.colors(
        uncheckedTrackColor = MaterialTheme.colorScheme.background,
        uncheckedBorderColor = muted,
        uncheckedThumbColor = muted,
    )
}
