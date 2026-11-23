package io.wid.dearby.widgets.matchqueue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.wid.dearby.R
import io.wid.dearby.entities.matchqueue.MatchQueueState
import io.wid.dearby.entities.matchqueue.MatchQueueStore
import io.wid.dearby.entities.matchqueue.QueueItem
import io.wid.dearby.entities.matchqueue.QueueLoad
import io.wid.dearby.shared.ui.DearbyElevation
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.cardFill
import io.wid.dearby.shared.ui.dearbyShadow
import io.wid.dearby.shared.ui.httpsOrNull
import io.wid.dearby.shared.ui.isDearbyDark

// 시안 `.qc`: 135도 민트 그라데이션. 다크는 청록 16%에서 카드 면(#202427)으로
private val LightGradient = Brush.linearGradient(listOf(Color(0xFFE3F3F2), Color(0xFFF4F8F8)))
private val DarkGradient = Brush.linearGradient(listOf(Color(0x292FB3B4), Color(0xFF202427)))
private val ThumbWidth = 34.dp
private val ThumbHeight = 44.dp
private val ThumbOverlap = 12.dp

/**
 * 홈 맨 위의 오늘의 맞춤 대기열 카드(시안 ① ②). 로그인했으면 커버 겹침 · 제목 · "프로그램 N개 중 M개 봤어요" · 쉐브론이고
 * 카드 전체가 버튼이다. 로그인하지 않았으면 커버 자리에 청록 타일, 부제는 로그인 안내, 오른쪽에 로그인 버튼 모양이며 카드 전체가 로그인 시트를 연다
 */
@Composable
fun QueueEntryCard(
    signedIn: Boolean,
    covers: List<QueueItem>,
    sub: String,
    onOpen: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.queue_card_title)
    val dark = isDearbyDark()
    val shape = MaterialTheme.shapes.large
    Surface(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = DearbySpacing.gutter, vertical = 8.dp)
            .dearbyShadow(shape),
        shape = shape,
        color = if (dark) cardFill() else MaterialTheme.colorScheme.primaryContainer,
        onClick = if (signedIn) onOpen else onSignIn,
    ) {
        Row(
            Modifier
                .background(if (dark) DarkGradient else LightGradient)
                .padding(horizontal = DearbySpacing.rowInset, vertical = 18.dp)
                // 화면 읽기에는 카드 전체가 한 덩어리 버튼이다
                .clearAndSetSemantics { contentDescription = "$title, $sub" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (signedIn) CoverStack(covers) else SignInTile()
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (signedIn) {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    stringResource(R.string.sign_in),
                    style = MaterialTheme.typography.labelLarge,
                    color = OnTealFill,
                    modifier = Modifier
                        .dearbyShadow(RoundedCornerShape(percent = 50), DearbyElevation.Teal)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(TealFill)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}

// 커버 썸네일 세 장이 왼쪽으로 12dp씩 겹친다. 맨 앞(왼쪽 끝)이 아래에 깔리고 뒤 장이 위에 온다
@Composable
private fun CoverStack(covers: List<QueueItem>) {
    val count = covers.size
    if (count == 0) return
    val thumbShape = MaterialTheme.shapes.extraSmall
    Box(
        Modifier.width(ThumbWidth + (ThumbWidth - ThumbOverlap) * (count - 1)).height(ThumbHeight),
    ) {
        covers.forEachIndexed { index, item ->
            AsyncImage(
                model = httpsOrNull(item.program.cover?.url),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset(x = (ThumbWidth - ThumbOverlap) * index)
                    .size(ThumbWidth, ThumbHeight)
                    .clip(thumbShape)
                    .border(2.dp, Color.White, thumbShape),
            )
        }
    }
}

// 로그아웃 상태: 커버 자리의 청록 타일
@Composable
private fun SignInTile() {
    val thumbShape = MaterialTheme.shapes.extraSmall
    Box(
        Modifier
            .size(ThumbWidth, ThumbHeight)
            .clip(thumbShape)
            .background(TealFill)
            .border(
                2.dp,
                if (isDearbyDark()) MaterialTheme.colorScheme.outlineVariant else Color.White,
                thumbShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = OnTealFill,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * 홈 · 발견의 맞춤 대기열 카드를 서버 대기열로 그린다. 로그인했으면 묶음을 받아(받은 것이 오늘 것이면 그대로) 보조 줄에
 * "시리즈 N개 중 M개 봤어요"를, 받는 동안은 안내를, 받지 못했으면 누르면 다시 받는다는 안내를, 오늘 고른 활동이 없으면 그 안내를 쓴다
 */
@Composable
fun MatchQueueCard(
    store: MatchQueueStore,
    signedIn: Boolean,
    onOpen: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by store.state.collectAsState()
    LaunchedEffect(signedIn) { if (signedIn) store.load() }
    val failed = signedIn && state.load == QueueLoad.Failed
    QueueEntryCard(
        signedIn = signedIn,
        covers = state.covers,
        sub = entrySub(signedIn, state),
        onOpen = if (failed) ({ store.load(force = true) }) else onOpen,
        onSignIn = onSignIn,
        modifier = modifier,
    )
}

@Composable
private fun entrySub(signedIn: Boolean, state: MatchQueueState): String = when {
    !signedIn -> stringResource(R.string.queue_card_sub_signed_out)
    state.load == QueueLoad.Failed -> stringResource(R.string.queue_card_sub_failed)
    state.load != QueueLoad.Loaded -> stringResource(R.string.queue_card_sub_loading)
    state.total == 0 -> stringResource(R.string.queue_card_sub_empty)
    else -> stringResource(R.string.queue_card_sub, state.total, state.seen)
}
