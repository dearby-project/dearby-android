package io.wid.dearby.shared.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 메뉴(Material 3 DropdownMenu): 모서리 12(기본 칸은 6이다). 라이트는 바탕색, 다크는 떠 있는 면(#1F2325)에 0.5dp 선을 두른다.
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
        // 떠 있는 면(웹 `popover`): 다크는 조작 면과 같은 밝기라 카드 위에서도 떠 보인다
        containerColor = controlFill(),
        border = if (isDearbyDark()) BorderStroke(0.5.dp, DarkHairline) else null,
        content = content,
    )
}

/** 대화상자(AlertDialog)의 modifier: 다크에서 면이 바탕과 같은 색이라 0.5dp 선을 두른다. 라이트는 아무것도 하지 않는다 */
@Composable
fun dearbyDialogOutline(): Modifier = if (isDearbyDark()) {
    Modifier.border(0.5.dp, DarkHairline, MaterialTheme.shapes.extraLarge)
} else {
    Modifier
}

/** 바텀 시트(ModalBottomSheet)의 modifier: 다크에서 면이 바탕과 같은 색이라 0.5dp 선을 두른다(웹 다크 Sheet). 라이트는 아무것도 하지 않는다 */
@Composable
fun dearbySheetOutline(): Modifier = if (isDearbyDark()) {
    Modifier.border(
        0.5.dp,
        DarkHairline,
        MaterialTheme.shapes.extraLarge.copy(
            bottomStart = CornerSize(0.dp),
            bottomEnd = CornerSize(0.dp),
        ),
    )
} else {
    Modifier
}
