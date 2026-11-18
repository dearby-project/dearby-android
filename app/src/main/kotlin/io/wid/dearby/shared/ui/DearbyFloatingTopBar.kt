package io.wid.dearby.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 떠 있는 앱 막대의 높이: 목록은 이만큼 위에 여백을 두고 그 아래로 지나가게 한다 */
val DearbyTopBarHeight = 56.dp

// 막대 아래로 더 번지는 페이드(시안 `.edge`: 바탕색 58% → 투명)
private val EdgeFade = 20.dp

/**
 * 떠 있는 앱 막대(시안 `.nav`, Android `mtop.fl`): 막대 면 없이 목록이 위 가장자리에서 바탕색으로 바래고, [title](22/600, 왼쪽 24)과
 * 오른쪽 유리 알약 단추 묶음([actions])만 뜬다. 목록은 [DearbyTopBarHeight]만큼 위 여백을 두고 같은 칸에 겹쳐 그린다.
 * 유리 알약의 흐림은 [DearbyBackdropHost]의 overlay에 둘 때 켜진다. [navigationIcon]은 왼쪽 유리 원이다(없으면 제목이 왼쪽 끝).
 * 제목 자리에 다른 것(검색 칸)을 두려면 [DearbyTopBarFrame]을 쓴다
 */
@Composable
fun BoxScope.DearbyFloatingTopBar(
    modifier: Modifier = Modifier,
    title: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    DearbyTopBarFrame(modifier) {
        if (navigationIcon != null) {
            DearbyGlass(CircleShape) { navigationIcon() }
            Spacer(Modifier.width(8.dp))
        }
        if (title != null) {
            Text(
                title,
                Modifier.weight(1f).padding(start = if (navigationIcon != null) 0.dp else 8.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (actions != null) DearbyTopBarActions(actions)
    }
}

/** 떠 있는 앱 막대의 틀: 위 가장자리 페이드와 높이 [DearbyTopBarHeight]의 가로 줄(좌우 16). 줄 안은 [content]가 채운다 */
@Composable
fun BoxScope.DearbyTopBarFrame(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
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
    Row(
        modifier.align(Alignment.TopCenter).fillMaxWidth().height(DearbyTopBarHeight)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** 앱 막대 오른쪽의 유리 알약(설정 · 알림 같은 단추 묶음) */
@Composable
fun DearbyTopBarActions(actions: @Composable RowScope.() -> Unit) {
    DearbyGlass(PillShape, clipContent = false) {
        Row(
            Modifier.padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
}

private val PillShape = RoundedCornerShape(24.dp)

/** 탭 루트 화면의 목록이 떠 있는 탭 막대에 가리지 않도록 아래에 두는 여백. 탭 막대가 없는 화면은 0이다 */
val LocalTabBarInset = staticCompositionLocalOf<Dp> { 0.dp }
