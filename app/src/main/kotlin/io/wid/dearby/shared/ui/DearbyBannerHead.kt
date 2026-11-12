package io.wid.dearby.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

private val AvatarSize = 76.dp
private val AvatarBorder = 3.dp
private val AvatarOverlap = 38.dp

/**
 * 프로그램 · 조직 화면 머리의 배너와 배너에 걸친 로고(시안 ⑤ ⑥ ⑦): 배너는 [coverUrl]이 있으면 그 이미지, 없거나 받지 못하면
 * [tint](없으면 청록)에서 옅어지는 색 면이다. 꾸밈이라 화면 읽기에서는 숨긴다. [avatar]는 안쪽 70dp 자리에 그리고
 * 면 색 테두리와 그림자로 배너 위에 떠 보이게 한다. 이 아래에 이름 줄이 이어진다
 */
@Composable
fun DearbyBannerHead(
    coverUrl: String?,
    tint: Color?,
    modifier: Modifier = Modifier,
    avatar: @Composable () -> Unit,
) {
    val base = tint ?: TealFill
    val avatarShape = RoundedCornerShape(20.dp)
    Box(modifier.fillMaxWidth().padding(bottom = AvatarOverlap)) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(345f / 170f)
                .clip(MaterialTheme.shapes.large)
                .background(Brush.linearGradient(listOf(base, base.copy(alpha = 0.7f))))
                .clearAndSetSemantics {},
        ) {
            httpsOrNull(coverUrl)?.let {
                AsyncImage(
                    model = it,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Box(
            Modifier.align(Alignment.BottomStart)
                .offset(x = 18.dp, y = AvatarOverlap)
                .shadow(4.dp, avatarShape)
                .background(MaterialTheme.colorScheme.background, avatarShape)
                .padding(AvatarBorder),
        ) { avatar() }
    }
}

/** [DearbyBannerHead] 안쪽 로고 칸의 한 변(전체 76dp에서 테두리 3dp씩을 뺀다) */
val BannerAvatarSize = AvatarSize - AvatarBorder * 2
