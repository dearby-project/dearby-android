package io.wid.dearby.shared.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// 시안 "배지와 모서리는 한 체계": 작은 마크 6 · 썸네일 · 버튼 · 메뉴 12 · 상세 섹션 카드 16 · 커버 · 배너 · 카드 20.
// 버튼과 배지는 캡슐이라 Material 3 기본이 이미 맞다. 가장 큰 칸 24는 시안의 바텀 시트 위쪽 모서리다
internal val DearbyShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(24.dp),
    )
