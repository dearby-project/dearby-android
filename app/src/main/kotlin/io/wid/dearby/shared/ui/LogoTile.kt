package io.wid.dearby.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest

// Brandfetch 로고는 약관상 내려받아 저장할 수 없다(서버 organization.md "썸네일"). 디스크에 남기지 않고 이미지로 바로 띄우기만 한다
private const val NO_DISK_CACHE_PREFIX = "https://cdn.brandfetch.io/"

/**
 * 정사각 로고 타일. [logoUrls]를 앞에서부터 차례로 받아 보고(앞의 것이 실패하면 다음 후보), 받는 동안과 모두 실패했을 때는
 * [tint] 바탕(없으면 청록)에 [initial] 첫 글자를 보인다. 로고는 면 색 상자에 담아 어두운 바탕에서도 떠 보이게 한다.
 * 이미지는 `https`일 때만 부르고 세션 토큰은 싣지 않는다(Coil 기본 클라이언트). 누를 수 없고 화면 읽기에서는 숨긴다(이름은 곁의 글이 말한다)
 */
@Composable
fun LogoTile(
    logoUrls: List<String?>,
    tint: Color?,
    initial: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val candidates = remember(logoUrls) { logoUrls.mapNotNull(::httpsOrNull).distinct() }
    // 실패한 후보는 건너뛰고 다음으로 간다. 후보가 바뀌면 처음부터 다시 받는다
    var index by remember(candidates) { mutableIntStateOf(0) }
    var loaded by remember(candidates) { mutableStateOf(false) }
    val url = candidates.getOrNull(index)
    val context = LocalContext.current
    val shape = RoundedCornerShape(size * 0.19f)
    // 받는 동안과 받지 못했을 때는 뒤의 첫 글자 타일이 보인다(목록 행마다 하위 구성을 만들지 않으려고 겹쳐 그린다)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clearAndSetSemantics {},
    ) {
        if (!loaded) InitialTile(initial, tint, size)
        if (url != null) {
            AsyncImage(
                model = remember(url) {
                    ImageRequest.Builder(context).data(url)
                        .diskCachePolicy(
                            if (url.startsWith(NO_DISK_CACHE_PREFIX)) {
                                CachePolicy.DISABLED
                            } else {
                                CachePolicy.ENABLED
                            },
                        )
                        .build()
                },
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
                    .then(
                        if (loaded) {
                            Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        } else {
                            Modifier
                        },
                    )
                    .padding(size * 0.12f),
                contentScale = ContentScale.Fit,
                onSuccess = { loaded = true },
                onError = {
                    loaded = false
                    index++
                },
            )
        }
    }
}

@Composable
private fun InitialTile(initial: String, tint: Color?, size: Dp) {
    Box(
        Modifier.fillMaxSize().background(tint ?: TealFill),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initial,
            style = when {
                size >= 56.dp -> MaterialTheme.typography.headlineMedium
                size >= 40.dp -> MaterialTheme.typography.titleLarge
                else -> MaterialTheme.typography.labelMedium
            },
            color = tint?.onBrandColor() ?: OnTealFill,
        )
    }
}
