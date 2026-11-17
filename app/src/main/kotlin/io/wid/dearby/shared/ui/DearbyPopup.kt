package io.wid.dearby.shared.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * 메뉴(Material 3 DropdownMenu): 모서리 12(기본 칸은 6이다), 라이트는 시안 `.menu`처럼 그림자가 큰 흰 면, 다크는 0.5dp 선을 두른 면.
 * 열고 닫는 동작 · 자리 잡기는 Material 3 그대로다. 화면은 DropdownMenu 대신 이것을 쓴다
 */
@Composable
fun DearbyDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        containerColor = controlFill(),
        tonalElevation = 0.dp,
        shadowElevation = if (isDearbyDark()) 0.dp else 12.dp,
        border = if (isDearbyDark()) dearbyHairline() else null,
        content = content,
    )
}

/** 대화상자(AlertDialog)의 modifier: 면이 바탕과 비슷해 두 모드 모두 [dearbyHairline] 테두리를 두른다 */
@Composable
fun dearbyDialogOutline(): Modifier =
    Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge)

/**
 * 바텀 시트(ModalBottomSheet)의 modifier: 위쪽 모서리를 따라 [dearbyHairline] 테두리를 두른다(두 모드 같다). 시트는 화면 아래까지 이어져
 * 아래 변이 보이면 안 되므로 닫힌 도형이 아니라 위쪽 두 모서리와 그 사이만 잇는 열린 선으로 그린다
 */
@Composable
fun dearbySheetOutline(): Modifier {
    val color = MaterialTheme.colorScheme.outlineVariant
    val radius = with(LocalDensity.current) { SheetCorner.toPx() }
    val stroke = with(LocalDensity.current) { 1.dp.toPx() }
    return Modifier.drawWithContent {
        drawContent()
        val half = stroke / 2
        val r = radius.coerceAtMost(size.width / 2)
        val path = Path().apply {
            moveTo(half, r)
            arcTo(
                Rect(half, half, half + 2 * (r - half), half + 2 * (r - half)),
                180f,
                90f,
                false,
            )
            lineTo(size.width - r, half)
            arcTo(
                Rect(
                    size.width - half - 2 * (r - half),
                    half,
                    size.width - half,
                    half + 2 * (r - half),
                ),
                270f,
                90f,
                false,
            )
            lineTo(size.width - half, r)
        }
        drawPath(path, color, style = Stroke(stroke))
    }
}

private val SheetCorner = 24.dp
