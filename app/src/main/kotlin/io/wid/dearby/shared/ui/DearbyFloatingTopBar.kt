package io.wid.dearby.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 떠 있는 앱 막대의 높이: 목록은 이만큼 위에 여백을 두고 그 아래로 지나가게 한다 */
val DearbyTopBarHeight = 56.dp

// 막대 아래로 더 번지는 페이드(시안 `.edge`: 바탕색 58% → 투명)
private val EdgeFade = 20.dp

/**
 * 떠 있는 앱 막대(시안 `.nav`): 막대 없이 목록이 위 가장자리에서 바탕색으로 바래고, 가운데 제목(17/600)과 오른쪽 유리 알약 단추 묶음만 뜬다.
 * 목록은 [DearbyTopBarHeight]만큼 위 여백을 두고 같은 칸에 겹쳐 그린다. 유리 알약의 흐림은 [DearbyBackdropHost]의 overlay에 둘 때 켜진다.
 * [navigationIcon]은 왼쪽 유리 원이고, [actions]는 오른쪽 알약 안의 단추들이다(없으면 알약도 없다)
 */
@Composable
fun BoxScope.DearbyFloatingTopBar(
    modifier: Modifier = Modifier,
    title: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val page = pageColor()
    Box(
        modifier.align(Alignment.TopCenter).fillMaxWidth().height(DearbyTopBarHeight + EdgeFade)
            .background(
                Brush.verticalGradient(
                    0f to page,
                    0.58f to page,
                    1f to Color.Transparent,
                ),
            ),
    )
    Box(
        modifier.align(Alignment.TopCenter).fillMaxWidth().height(DearbyTopBarHeight)
            .padding(horizontal = 16.dp),
    ) {
        if (navigationIcon != null) {
            DearbyGlass(
                CircleShapeFull,
                Modifier.align(Alignment.CenterStart),
            ) { navigationIcon() }
        }
        if (title != null) {
            Text(
                title,
                Modifier.align(Alignment.Center).padding(horizontal = 56.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (actions != null) {
            DearbyGlass(PillShape, Modifier.align(Alignment.CenterEnd)) {
                Row(
                    Modifier.padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}

private val PillShape = RoundedCornerShape(24.dp)
private val CircleShapeFull = CircleShape

/** 탭 루트 화면의 목록이 떠 있는 탭 막대에 가리지 않도록 아래에 두는 여백. 탭 막대가 없는 화면은 0이다 */
val LocalTabBarInset = staticCompositionLocalOf<Dp> { 0.dp }
