package io.wid.dearby.widgets.tabbar

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.wid.dearby.shared.ui.DearbyBackdropHost
import io.wid.dearby.shared.ui.LocalTabBarInset

/**
 * 화면(NavHost)과 그 위에 떠 있는 탭 막대. [content]는 시스템 막대를 피한 안쪽 여백을 받고 녹화되어 [tabBar]의 유리 면에 흐려 비치며,
 * 탭 막대가 보이는 동안 탭 루트 목록은 [LocalTabBarInset]만큼 아래 여백을 둔다
 */
@Composable
fun DearbyTabScaffold(
    tabBarVisible: Boolean,
    tabBar: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    DearbyBackdropHost(modifier.fillMaxSize(), overlay = tabBar) {
        Scaffold { padding ->
            CompositionLocalProvider(
                LocalTabBarInset provides if (tabBarVisible) TabBarContentInset else 0.dp,
            ) { content(padding) }
        }
    }
}
