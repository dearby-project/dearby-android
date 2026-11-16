package io.wid.dearby.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 화면 아래에 떠 있는 행동 막대(시안 "하단 CTA는 플로팅"): 띠나 구분선 없이 [content]만 콘텐츠 위에 겹치고,
 * 본문이 뒤로 지나가는 위쪽 24만 바탕색으로 바랜다. 화면의 콘텐츠 Box 안에 둔다.
 * 본문 끝에는 [onHeightChanged]로 받은 높이만큼 여백을 둬 마지막 내용이 막대 위까지 올라오게 하고, 토스트(Snackbar)도 그만큼 올린다.
 * 내용은 슬롯이라 신청 버튼과 회차 참여 막대가 같은 틀을 쓴다. 제스처 막대 자리는 챙기되 바깥이 소비한 만큼은 더하지 않는다
 */
@Composable
fun BoxScope.DearbyFloatingBar(
    onHeightChanged: (Dp) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val background = MaterialTheme.colorScheme.background
    val fade = with(density) { FloatingBarFade.toPx() }
    Column(
        modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .onSizeChanged { onHeightChanged(with(density) { it.height.toDp() }) }
            .background(
                Brush.verticalGradient(
                    listOf(background.copy(alpha = 0f), background),
                    startY = 0f,
                    endY = fade,
                ),
            )
            .navigationBarsPadding()
            .padding(
                start = DearbySpacing.gutter,
                end = DearbySpacing.gutter,
                top = FloatingBarFade,
                bottom = 12.dp,
            ),
        content = content,
    )
}

// 막대 위쪽에서 바탕색이 투명에서 불투명으로 바래는 높이
private val FloatingBarFade = 24.dp
