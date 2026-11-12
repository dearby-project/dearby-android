package io.wid.dearby.widgets.matchqueue

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill

/**
 * 맞춤 대기열을 다 봤을 때(시안 ㉒-b): 겹친 카드 더미 위의 체크 배지 + 제목 + 보조 문구 한 묶음이 가운데에 온다.
 * 일러스트는 시안의 SVG를 Compose 도형으로 단순하게 옮겼다(카드 둘과 청록 체크 원)
 */
@Composable
fun QueueEnd(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            val card = Modifier.size(112.dp, 148.dp).clip22()
            Box(
                card.offset(
                    x = (-22).dp,
                    y = 8.dp,
                ).rotate(-8f).background(MaterialTheme.colorScheme.primaryContainer),
            )
            Box(
                card.offset(x = 22.dp, y = 8.dp).rotate(8f)
                    .background(MaterialTheme.colorScheme.background)
                    .border(
                        0.5.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(22.dp),
                    ),
            )
            Box(
                Modifier.size(72.dp).background(TealFill, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    tint = OnTealFill,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        Text(
            stringResource(R.string.queue_end_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.queue_end_sub),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun Modifier.clip22(): Modifier = this.then(Modifier.clip(RoundedCornerShape(22.dp)))
