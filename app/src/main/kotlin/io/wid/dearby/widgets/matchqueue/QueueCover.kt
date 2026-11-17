package io.wid.dearby.widgets.matchqueue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.entities.program.ui.brandTint
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.httpsOrNull

/**
 * 대기열 카드의 커버 전면. 커버가 없거나 받지 못하면 브랜드 색 바탕 위쪽 가운데에 로고 타일([logoSize])을 둔다.
 * 꾸밈이라 화면 읽기에서는 숨긴다(이름은 카드의 글이 말한다)
 */
@Composable
fun QueueCover(program: Program, logoSize: Dp, modifier: Modifier = Modifier, logoTop: Dp = 96.dp) {
    val url = httpsOrNull(program.cover?.url)
    Box(modifier.background(program.brandTint() ?: TealFill).clearAndSetSemantics {}) {
        if (url == null) {
            Logo(program, logoSize, logoTop)
        } else {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = { Logo(program, logoSize, logoTop) },
                error = { Logo(program, logoSize, logoTop) },
            )
        }
    }
}

@Composable
private fun Logo(program: Program, size: Dp, top: Dp) {
    Box(Modifier.fillMaxSize().padding(top = top), contentAlignment = Alignment.TopCenter) {
        ProgramThumbnail(program, size)
    }
}
