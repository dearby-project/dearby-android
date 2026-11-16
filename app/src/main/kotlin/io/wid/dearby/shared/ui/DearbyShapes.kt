package io.wid.dearby.shared.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// 웹 디자인 시스템의 모서리(styles.css `--radius-*`): 작은 마크 6 · 썸네일 · 버튼 · 메뉴 · 줄 묶음 12 · 섹션 카드 16 · 커버 · 배너 · 카드 20.
// 가장 큰 칸 24는 바텀 시트 위쪽 모서리다(웹 Sheet). 버튼은 캡슐이 아니라 12(큰 것 14)이고 DearbyButton이 정한다.
// 캡슐은 배지 · 칩 · 작은 버튼 · 아이콘 버튼 · 로그인 제공자 버튼 · 토스트만이다
internal val DearbyShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(24.dp),
    )
