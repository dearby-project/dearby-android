package io.wid.dearby.shared.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.layout
import kotlin.math.min

/**
 * 목록 행의 썸네일 가운데 줄(2026-11-17 사용자 결정: 활동 줄의 로고를 줄 높이의 세로 가운데에, iOS `dearbyRowThumbnail`과 같다).
 * 썸네일에 [dearbyThumbnailCenter]를 걸고, 행(Row)에서 왼쪽 열은 `alignBy(DearbyThumbnailCenter)`, 글 열은
 * `alignBy { it.measuredHeight / 2 }`로 맞추면 썸네일의 세로 가운데가 글 열의 세로 가운데에 온다. 종류 라벨 · 상태 줄은 썸네일 위아래에
 * 붙어 간다
 */
val DearbyThumbnailCenter = HorizontalAlignmentLine(::min)

/** 이 요소의 세로 가운데를 [DearbyThumbnailCenter]로 알린다(감싼 열을 거쳐 행까지 올라간다) */
fun Modifier.dearbyThumbnailCenter(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(
        placeable.width,
        placeable.height,
        alignmentLines = mapOf(DearbyThumbnailCenter to placeable.height / 2),
    ) { placeable.place(0, 0) }
}
