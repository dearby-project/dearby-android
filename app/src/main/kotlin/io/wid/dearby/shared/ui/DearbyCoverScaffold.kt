package io.wid.dearby.shared.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.wid.dearby.R

/**
 * 커버 머리가 있는 안쪽 화면(활동 상세 · 프로그램 · 조직)의 틀(시안 ③ ⑤ ⑦): 막대 면 없이 왼쪽 유리 원 뒤로 가기와 오른쪽 유리 원 [actions]만
 * 내용 위에 뜬다. 내용은 [DearbyTopBarHeight]만큼 위 여백을 두고 이 아래로 지나간다. 안전 영역은 바깥이 소비했으므로 안쪽 Scaffold는 더하지 않는다
 */
@Composable
fun DearbyCoverScaffold(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: (@Composable () -> Unit)? = null,
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    DearbyBackdropHost(
        modifier = modifier.fillMaxSize(),
        overlay = {
            DearbyTopBarFrame {
                DearbyGlass(CircleShape) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (actions != null) {
                    DearbyGlass(CircleShape) { actions() }
                }
            }
        },
    ) {
        Scaffold(
            snackbarHost = snackbarHost,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            content = content,
        )
    }
}
