package io.wid.dearby.widgets.tabbar

import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.BottomAppBarState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * 아래 탭 막대(Material 3 NavigationBar). 탭 루트에서만 그리고, [scrollBehavior]가 이어 준 스크롤에 따라
 * 아래로 스크롤하면 숨고 위로 스크롤하면 다시 나온다(시안 ①-s, Android는 NavigationBar 숨김).
 * 보이는 높이가 줄어드는 만큼 Scaffold 안쪽 여백도 따라 줄어 내용이 막대 자리를 채운다.
 * 모양은 Material 3 그대로 두고 색만 웹 토큰에 맞춘다: 막대 면은 바탕색(회색 채움 없음)에 위쪽 1dp 구분선,
 * 안 고른 항목은 보조색, 고른 항목은 민트 알약 위 청록 아이콘(민트 위 청록)과 청록 글자다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DearbyTabBar(
    selected: DearbyTab,
    onSelect: (DearbyTab) -> Unit,
    scrollBehavior: BottomAppBarScrollBehavior,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val divider = colors.outlineVariant
    NavigationBar(
        modifier = modifier.collapseOnScroll(scrollBehavior.state).drawWithContent {
            drawContent()
            val stroke = 1.dp.toPx()
            drawLine(divider, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
        },
        containerColor = colors.background,
        tonalElevation = 0.dp,
    ) {
        DearbyTab.entries.forEach { tab ->
            val isSelected = tab == selected
            NavigationBarItem(
                selected = isSelected,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(if (isSelected) tab.selectedIcon else tab.icon, contentDescription = null)
                },
                label = { Text(stringResource(tab.label), fontWeight = FontWeight.Medium) },
                colors =
                NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.onSecondaryContainer,
                    selectedTextColor = colors.primary,
                    indicatorColor = colors.secondaryContainer,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant,
                ),
            )
        }
    }
}

// 스크롤 상태의 heightOffset(0에서 -막대 높이까지)만큼 보이는 높이를 줄인다. 줄이기 전의 원래 높이가 숨길 수 있는 만큼이다
@OptIn(ExperimentalMaterial3Api::class)
private fun Modifier.collapseOnScroll(state: BottomAppBarState): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val height = (placeable.height + state.heightOffset.roundToInt()).coerceAtLeast(0)
        layout(placeable.width, height) { placeable.placeRelative(0, 0) }
    }.onSizeChanged { state.heightOffsetLimit = -it.height.toFloat() }
