package io.wid.dearby.shared.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.wid.dearby.R

/**
 * LIVE 알약(시안 `.livep`): 최소 56×28 청록 캡슐에 흰 막대 셋과 `LIVE`(11/700, 자간 .04em), 청록빛 그림자. 글자가 커지면 알약이 글자만큼 넓어진다
 * (글자 배율은 1.3배까지만 키워 열 폭을 지나치게 먹지 않는다).
 * 진행 중인 활동의 썸네일 열 맨 아래에 둔다. 막대는 움직이지 않는다(움직임 줄이기와 같게, 시안의 막대 애니메이션은 따르지 않는다).
 *
 * 홈 오늘 카드에서는 이 알약이 잠금 화면 띄우기 토글이다(계약 "잠금 화면의 진행 중 표시"): [on]이 켜짐(위 청록 모양)이고,
 * 꺼짐은 같은 크기에 면 없이 선(`outlineVariant`) + 보조 글자색(`onSurfaceVariant`, 오늘 카드의 `다음` 칩과 같은 색)이며 그림자가 없다.
 * 두 모양 사이는 색이 바뀌는 기본 애니메이션이고 동작 줄이기면 바로 바뀐다. 기본값(켜짐)은 내 활동 행의 "진행 중" 표시 그대로다
 */
@Composable
fun DearbyLivePill(modifier: Modifier = Modifier, on: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val spec = if (rememberReduceMotion()) snap<Color>() else tween<Color>()
    val fill by animateColorAsState(if (on) TealFill else TealFill.copy(alpha = 0f), spec)
    val content by animateColorAsState(if (on) OnTealFill else colors.onSurfaceVariant, spec)
    val line by animateColorAsState(
        if (on) colors.outlineVariant.copy(alpha = 0f) else colors.outlineVariant,
        spec,
    )
    Row(
        modifier.defaultMinSize(56.dp, 28.dp)
            .then(if (on) Modifier.dearbyShadow(CircleShape, DearbyElevation.Teal) else Modifier)
            .background(fill, CircleShape)
            .border(1.dp, line, CircleShape)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.height(12.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            listOf(5, 12, 8).forEach {
                Box(
                    Modifier.width(
                        2.5.dp,
                    ).height(it.dp).background(content, RoundedCornerShape(2.dp)),
                )
            }
        }
        CapTextScale {
            Text(
                stringResource(R.string.home_today_live),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.44.sp,
                ),
                fontWeight = FontWeight.Bold,
                color = content,
                maxLines = 1,
            )
        }
    }
}
