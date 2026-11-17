package io.wid.dearby.widgets.matchqueue

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.matchqueue.QueueItem
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.cardFill

/**
 * 맞춤 대기열을 다 봤을 때(시안 ㉒-b): 겹친 카드 더미 위의 체크 배지 + 제목 + 보조 문구 한 묶음이 가운데에 온다.
 * 일러스트는 시안의 SVG를 Compose 도형으로 단순하게 옮겼다(카드 둘과 청록 체크 원)
 */
@Composable
fun QueueEnd(
    title: Int,
    sub: Int,
    bookmarked: List<QueueItem>,
    onOpenActivity: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            val shape = MaterialTheme.shapes.large
            val card = Modifier.size(112.dp, 148.dp)
            // 자리를 옮기고 기울인 뒤에 모양을 자른다(자르기를 먼저 하면 가운데에서 기울지 않은 채 잘린다)
            Box(
                card.offset(x = (-22).dp, y = 8.dp).rotate(-8f).clip(shape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            )
            Box(
                card.offset(x = 22.dp, y = 8.dp).rotate(8f).clip(shape)
                    .background(cardFill())
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, shape),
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
            stringResource(title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(sub),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        // 이번 묶음에서 찜한 활동: 비교하고 다시 찾는 자리(2026-11-17 결정). 누르면 그 활동의 상세로 간다
        if (bookmarked.isNotEmpty()) {
            Text(
                stringResource(R.string.queue_end_bookmarked_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp).semantics { heading() },
            )
            bookmarked.forEach { item ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(
                            onClickLabel = stringResource(R.string.activity_open_detail),
                            role = Role.Button,
                        ) { onOpenActivity(item.id) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ProgramThumbnail(item.program, 48.dp)
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.activity.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            ActivityLabels.hostLine(item.program),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
