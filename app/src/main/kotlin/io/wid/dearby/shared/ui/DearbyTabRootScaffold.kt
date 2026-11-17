package io.wid.dearby.shared.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 떠 있는 앱 막대([DearbyFloatingTopBar])를 쓰는 탭 루트 화면의 틀. [content]에는 앱 막대 높이만큼의 위 여백이 담긴 [PaddingValues]가
 * 오므로, 목록은 그것을 `contentPadding`에 쓰면 막대 아래로 지나가고 스크롤이 없는 내용은 `padding`으로 막대 아래에 놓인다.
 * 안전 영역은 바깥이 소비했으므로 안쪽 Scaffold는 더하지 않는다
 */
@Composable
fun DearbyTabRootScaffold(
    title: String,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    DearbyBackdropHost(
        modifier = modifier.fillMaxSize(),
        overlay = { DearbyFloatingTopBar(title = title, actions = actions) },
    ) {
        Scaffold(
            snackbarHost = snackbarHost,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { content(PaddingValues(top = DearbyTopBarHeight)) }
    }
}
