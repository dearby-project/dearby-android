package io.wid.dearby.widgets.tabbar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.BottomAppBarState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.wid.dearby.shared.ui.DearbyGlass
import io.wid.dearby.shared.ui.isDearbyDark

/** 떠 있는 탭 막대가 화면 아래 모서리(내비게이션 막대 위)에서 띄운 간격 */
private val BarMargin = 8.dp
private val BarHeight = 64.dp

/** 탭 루트 목록이 탭 막대에 가리지 않도록 아래에 두는 여백: 막대 높이 + 띄운 간격 + 숨 쉴 자리 */
val TabBarContentInset: Dp = BarHeight + BarMargin + 12.dp

// 시안 `.tab.on`: 청록 글자 + rgba(0,127,128,.10) 알약
private val SelectedPill = Color(0x1A007F80)

/**
 * 아래 떠 있는 탭 막대(시안 `.tabs`): 좌우 18 · 높이 64 · 모서리 32의 유리 알약에 탭 다섯이 같은 폭으로 놓인다.
 * 고른 탭은 청록 글자와 아이콘에 옅은 청록 알약, 안 고른 탭은 본문 가까운 색이다. 탭 루트에서만 그리고, [scrollBehavior]가 이어 준
 * 스크롤에 따라 아래로 스크롤하면 아래로 내려가 숨고 위로 스크롤하면 다시 나온다(시안 ①-s: iOS는 작은 캡슐로 줄고 Android는 숨는다).
 * 흐림은 [io.wid.dearby.shared.ui.DearbyBackdropHost]의 overlay에 둘 때 켜진다. 탭 라벨은 판단에 쓰이는 글이라 12sp다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoxScope.DearbyTabBar(
    selected: DearbyTab,
    onSelect: (DearbyTab) -> Unit,
    scrollBehavior: BottomAppBarScrollBehavior,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val unselected = if (isDearbyDark()) colors.onSurfaceVariant else Color(0xFF3A3A3C)
    Box(
        modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .collapseOnScroll(scrollBehavior.state)
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(bottom = BarMargin),
    ) {
        DearbyGlass(RoundedCornerShape(32.dp), Modifier.fillMaxWidth().height(BarHeight)) {
            Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.Center) {
                DearbyTab.entries.forEach { tab ->
                    val isSelected = tab == selected
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(28.dp))
                            .background(if (isSelected) SelectedPill else Color.Transparent)
                            .selectable(
                                selected = isSelected,
                                role = Role.Tab,
                                onClick = { onSelect(tab) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(
                            3.dp,
                            Alignment.CenterVertically,
                        ),
                    ) {
                        Icon(
                            if (isSelected) tab.selectedIcon else tab.icon,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = if (isSelected) colors.primary else unselected,
                        )
                        Text(
                            stringResource(tab.label),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) colors.primary else unselected,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

// 스크롤 상태의 heightOffset(0에서 -막대 높이까지)만큼 아래로 내려 보낸다. 간격과 내비게이션 막대 자리를 포함한 높이만큼이 숨길 수 있는 양이라 화면 밖으로 다 나간다
@OptIn(ExperimentalMaterial3Api::class)
private fun Modifier.collapseOnScroll(state: BottomAppBarState): Modifier =
    onSizeChanged { state.heightOffsetLimit = -it.height.toFloat() }
        .graphicsLayer { translationY = -state.heightOffset }
