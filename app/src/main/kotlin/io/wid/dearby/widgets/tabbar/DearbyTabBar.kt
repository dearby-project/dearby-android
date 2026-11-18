package io.wid.dearby.widgets.tabbar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import io.wid.dearby.R
import io.wid.dearby.shared.ui.CapTextScale
import io.wid.dearby.shared.ui.DearbyGlass
import io.wid.dearby.shared.ui.DearbyGlassStyle
import io.wid.dearby.shared.ui.isDearbyDark
import kotlin.math.max

// iOS 시스템 탭 막대(iOS 26 `TabView`, Liquid Glass)와 똑같은 모양. iPhone 18 Pro(402×874pt) 시뮬레이터 캡처를 재서 pt를 dp로 옮겼다(README "테마"의 측정표).

/** 막대 높이(캡슐 전체, 모서리는 높이의 절반) */
private val BarHeight = 63.dp

/** 화면 좌우 가장자리에서 막대까지 */
private val SideMargin = 21.dp

/** 화면 아래 가장자리에서 막대 아래까지(내비게이션 막대가 더 높으면 그 위) */
private val BottomMargin = 21.dp

/** 막대 안쪽 좌우 여백: 탭 다섯 칸이 이 안을 같은 폭으로 나눈다 */
private val InnerInset = 9.dp

/** 고른 탭의 알약: 높이 52 · 칸보다 8 넓다 */
private val PillHeight = 52.dp
private val PillExtra = 8.dp

private val IconSize = 28.dp

/** 스크롤 때 줄어든 막대(시안 ①-s `tabmin`): 고른 탭 아이콘 하나가 든 작은 캡슐 */
private val MinWidth = 64.dp
private val MinHeight = 52.dp

/** 탭 루트 목록이 막대에 가리지 않도록 아래에 두는 여백: 막대 높이 + 띄운 간격 + 숨 쉴 자리 */
val TabBarContentInset: Dp = BarHeight + 12.dp

// 스크롤이 이 거리만큼 내려가면 막대가 다 줄어든다
private val MinimizeDistance = 96.dp

/**
 * 아래 떠 있는 탭 막대. 값은 iOS 시스템 탭 막대를 잰 것이다: 높이 63 · 좌우 21 · 아래 21 · 유리 면(라이트 흰색 계열 + 0.33pt 윤곽선, 다크 흰색 14% + 밝은 위 ·
 * 아래 가장자리) · 탭 라벨 10 · 아이콘은 SF Symbols의 채움 모양 · 고른 탭은 청록 아이콘과 글자에 77×52 알약(라이트 검정 7%, 다크 검정 54%).
 * 탭 루트에서만 그리고, iOS의 `tabBarMinimizeBehavior(.onScrollDown)`처럼 아래로 스크롤하면 숨지 않고 고른 탭 아이콘 하나의 작은 캡슐로 줄고
 * 위로 스크롤하면 다시 펼쳐진다([scrollBehavior]의 스크롤 상태가 줄어든 정도를 정한다). 흐림은 [io.wid.dearby.shared.ui.DearbyBackdropHost]의
 * overlay에 둘 때 켜진다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoxScope.DearbyTabBar(
    selected: DearbyTab,
    onSelect: (DearbyTab) -> Unit,
    scrollBehavior: BottomAppBarScrollBehavior,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val state = scrollBehavior.state
    LaunchedEffect(density) { state.heightOffsetLimit = -with(density) { MinimizeDistance.toPx() } }
    val limit = state.heightOffsetLimit
    val fraction = if (limit < 0f) (state.heightOffset / limit).coerceIn(0f, 1f) else 0f
    // 거의 다 줄어든 막대: 보이는 건 고른 탭 하나라 누르면 이동하지 않고 막대를 펼친다(iOS 탭 막대처럼)
    val minimized = fraction > 0.5f
    val dark = isDearbyDark()
    val navigation = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BoxWithConstraints(
        modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .padding(horizontal = SideMargin)
            .padding(bottom = max(navigation.value, BottomMargin.value).dp),
    ) {
        val full = maxWidth
        val slot = (full - InnerInset * 2) / DearbyTab.entries.size
        val index = DearbyTab.entries.indexOf(selected)
        // 줄어들면 막대는 왼쪽 가장자리에 붙은 채 폭 · 높이가 줄고, 고른 칸이 캡슐 가운데로 미끄러져 들어온다
        val width = lerp(full, MinWidth, fraction)
        val height = lerp(BarHeight, MinHeight, fraction)
        val slotCenter = InnerInset + slot * index + slot / 2
        DearbyGlass(
            RoundedCornerShape(BarHeight / 2),
            Modifier.align(Alignment.CenterStart).width(width).height(height),
            style = DearbyGlassStyle.Ios,
        ) {
            Row(
                Modifier.wrapContentWidth(
                    Alignment.Start,
                    unbounded = true,
                ).width(full).fillMaxHeight()
                    .offset(x = -(slotCenter - MinWidth / 2) * fraction)
                    .padding(horizontal = InnerInset),
                horizontalArrangement = Arrangement.Center,
            ) {
                DearbyTab.entries.forEach { tab ->
                    val isSelected = tab == selected
                    Tab(
                        tab,
                        isSelected,
                        dark,
                        slot,
                        // 줄어들면 고른 탭만 남는다
                        Modifier.weight(1f).alpha(if (isSelected) 1f else 1f - fraction),
                        fraction,
                        hidden = minimized && !isSelected,
                        expandLabel = if (minimized && isSelected) {
                            stringResource(R.string.tab_bar_expand)
                        } else {
                            null
                        },
                    ) {
                        if (minimized) {
                            if (isSelected) state.heightOffset = 0f
                        } else {
                            onSelect(tab)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tab(
    tab: DearbyTab,
    selected: Boolean,
    dark: Boolean,
    slot: Dp,
    modifier: Modifier,
    fraction: Float,
    hidden: Boolean,
    expandLabel: String?,
    onClick: () -> Unit,
) {
    // 측정: 라이트 안 고른 #0F0F0F · 고른 #006B6C, 다크 안 고른 #FDFEFF · 고른 #40C5C6
    val color = when {
        selected && dark -> Color(0xFF40C5C6)
        selected -> Color(0xFF006B6C)
        dark -> Color(0xFFFDFEFF)
        else -> Color(0xFF0F0F0F)
    }
    val pill = if (dark) Color(0x8A000000) else Color(0x12000000)
    val label = stringResource(tab.label)
    Box(
        modifier.fillMaxHeight()
            // 줄어들어 보이지 않는 탭은 화면 읽기 · 초점 순서에서도 뺀다
            .then(if (hidden) Modifier.clearAndSetSemantics {} else Modifier)
            .then(
                if (expandLabel != null) {
                    // 줄어든 막대의 고른 탭은 "탭 막대 펼치기" 단추다
                    Modifier.clickable(
                        onClickLabel = expandLabel,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier.selectable(selected = selected, role = Role.Tab, onClick = onClick)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier.requiredWidth(slot + PillExtra).height(PillHeight)
                    .alpha(1f - fraction)
                    .background(pill, RoundedCornerShape(PillHeight / 2)),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(IconSize), contentAlignment = Alignment.Center) {
                // 막대가 줄어 라벨이 사라져도 이름이 남도록 아이콘에 라벨을 붙인다(라벨 글자는 화면 읽기에서 뺀다)
                Icon(
                    tab.icon,
                    contentDescription = label,
                    modifier = Modifier.requiredSize(tab.iconSize),
                    tint = color,
                )
            }
            // 막대 높이가 정해져 있어 라벨의 글자 배율은 1.3배까지만 키운다(그래도 아이콘 · 이름은 화면 읽기로 온전히 전해진다)
            CapTextScale {
                Text(
                    label,
                    modifier = Modifier.alpha(1f - fraction).padding(top = 1.dp)
                        .clearAndSetSemantics {},
                    style = TextStyle(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = MaterialTheme.typography.labelLarge.fontFamily,
                    ),
                    color = color,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
