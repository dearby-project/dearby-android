package io.wid.dearby.shared.ui

import androidx.compose.ui.unit.dp

/** 여백 토큰(웹 디자인 시스템과 같은 값). 화면마다 숫자를 적지 않고 이것을 쓴다 */
object DearbySpacing {
    /** 화면 좌우 여백(웹 `px-6`) */
    val gutter = 24.dp

    /** 섹션 카드 안쪽 좌우 여백(웹 Card `px-5`) */
    val cardInset = 20.dp

    /** 줄 묶음(DearbyGroup) 안 줄의 좌우 여백(웹 Item `px-4`) */
    val rowInset = 16.dp

    /** 탭 루트 TopAppBar 제목에 더하는 왼쪽 여백: Material 3 제목 자리(16)를 화면 여백(24)에 맞춘다 */
    val titleInset = gutter - 16.dp
}
