package io.wid.dearby.views.discover

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.wid.dearby.R
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySpacing

// 빈 자리. 발견 화면을 만드는 이슈가 채운다. 제목 위치는 홈 · 프로필과 같은 앱 막대를 쓴다
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(title = {
                DearbyScreenTitle(
                    stringResource(R.string.tab_discover),
                    Modifier.padding(start = DearbySpacing.titleInset),
                )
            })
        },
        // 안전 영역은 바깥 DearbyApp이 비웠다(안쪽 Scaffold가 다시 더하지 않게)
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) {}
}
