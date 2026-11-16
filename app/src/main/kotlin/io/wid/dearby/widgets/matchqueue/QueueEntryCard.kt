package io.wid.dearby.widgets.matchqueue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.matchqueue.QueueProgram
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.cardFill
import io.wid.dearby.shared.ui.dearbyCardShadow
import io.wid.dearby.shared.ui.dearbyHairline
import io.wid.dearby.shared.ui.isDearbyDark

private val LightGradient = Brush.linearGradient(listOf(Color(0xFFE3F3F2), Color(0xFFF4F8F8)))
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
    covers: List<QueueProgram>,
    seen: Int,
    total: Int,
    onOpen: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.queue_card_title)
    val sub = if (signedIn) {
        stringResource(R.string.queue_card_sub, total, seen)
    } else {
        stringResource(R.string.queue_card_sub_signed_out)
    }
    val dark = isDearbyDark()
    val shape = MaterialTheme.shapes.large
    Surface(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = DearbySpacing.gutter, vertical = 8.dp)
            .dearbyCardShadow(dark, shape),
        shape = shape,
        // 웹 QueueCard: 라이트는 민트 그라데이션(#E3F3F2 → #F4F8F8) + 그림자, 다크는 카드 면(#171A1B)에 0.5dp 선
        color = if (dark) {
            cardFill()
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        border = dearbyHairline(),
        onClick = if (signedIn) onOpen else onSignIn,
    ) {
        Row(
            Modifier
                .then(if (dark) Modifier else Modifier.background(LightGradient))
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
private fun CoverStack(covers: List<QueueProgram>) {
    val count = covers.size
    if (count == 0) return
    val thumbShape = MaterialTheme.shapes.extraSmall
    Box(
        Modifier.width(ThumbWidth + (ThumbWidth - ThumbOverlap) * (count - 1)).height(ThumbHeight),
    ) {
        covers.forEachIndexed { index, program ->
            Image(
                painterResource(requireNotNull(program.cover)),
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
