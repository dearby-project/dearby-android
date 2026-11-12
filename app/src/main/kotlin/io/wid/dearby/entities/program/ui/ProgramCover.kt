package io.wid.dearby.entities.program.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import io.wid.dearby.entities.program.Program
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.httpsOrNull
import io.wid.dearby.shared.ui.onBrandColor

/**
 * 프로그램 커버(활동 상세 맨 위). 커버가 없거나 받지 못하면 브랜드 색 바탕에 프로그램 이름(시안 ④ "커버가 없을 때").
 * 비율은 커버 크기를 따르되 너무 길거나 납작하지 않게 1.3 ~ 2.0으로 묶는다. 꾸밈이라 화면 읽기에서는 숨긴다
 */
@Composable
fun ProgramCover(program: Program, modifier: Modifier = Modifier) {
    val cover = program.cover
    val ratio = if (cover?.width != null && cover.height != null && cover.height > 0) {
        (cover.width.toFloat() / cover.height).coerceIn(1.3f, 2f)
    } else {
        16f / 9f
    }
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(MaterialTheme.shapes.large)
            .clearAndSetSemantics {},
    ) {
        val url = httpsOrNull(cover?.url)
        if (url == null) {
            Fallback(program)
        } else {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = { Fallback(program) },
                error = { Fallback(program) },
            )
        }
    }
}

@Composable
private fun Fallback(program: Program) {
    val tint = program.brandTint()
    Box(
        Modifier.fillMaxSize().background(tint ?: TealFill).padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            program.name,
            style = MaterialTheme.typography.headlineLarge,
            color = tint?.onBrandColor() ?: OnTealFill,
            textAlign = TextAlign.Center,
        )
    }
}
