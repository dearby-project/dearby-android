package io.wid.dearby.shared.ui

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.wid.dearby.R

/**
 * LIVE 알약(시안 `.livep`): 최소 56×28 청록 캡슐에 흰 막대 셋과 `LIVE`(11/700, 자간 .04em), 청록빛 그림자. 글자가 커지면 알약이 글자만큼 넓어진다
 * (글자 배율은 1.3배까지만 키워 열 폭을 지나치게 먹지 않는다).
 * 진행 중인 활동의 썸네일 열 맨 아래에 둔다. 막대는 움직이지 않는다(움직임 줄이기와 같게, 시안의 막대 애니메이션은 따르지 않는다)
 */
@Composable
fun DearbyLivePill(modifier: Modifier = Modifier) {
    Row(
        modifier.defaultMinSize(56.dp, 28.dp)
            .dearbyShadow(CircleShape, DearbyElevation.Teal)
            .background(TealFill, CircleShape)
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
                    ).height(it.dp).background(OnTealFill, RoundedCornerShape(2.dp)),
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
                color = OnTealFill,
                maxLines = 1,
            )
        }
    }
}

/** 시안 `.livep.off`: 흰 면에 청록 1.5dp 선과 청록 막대(켜지 않았을 때) */
@Composable
fun DearbyLivePillOff(modifier: Modifier = Modifier) {
    val teal = MaterialTheme.colorScheme.primary
    Row(
        modifier.defaultMinSize(56.dp, 28.dp).border(1.5.dp, teal, CircleShape)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(2.5.dp).height(6.dp).background(teal, RoundedCornerShape(2.dp)))
        CapTextScale {
            Text(
                stringResource(R.string.home_today_live),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.44.sp,
                ),
                fontWeight = FontWeight.Bold,
                color = teal,
                maxLines = 1,
            )
        }
    }
}
