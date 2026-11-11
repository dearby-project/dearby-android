package io.wid.dearby.entities.program.ui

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill

/**
 * 프로그램의 정사각 썸네일(서버 program.md "썸네일과 커버"): 프로그램 로고 → 조직의 보여 줄 로고 → 브랜드 색 바탕에 조직 첫 글자.
 * 바탕색은 프로그램 색 → 조직 색 → 청록이다. 로고는 면 색 상자에 담아 어두운 바탕에서도 떠 보이게 한다.
 * 받는 동안과 받지 못했을 때는 첫 글자 모양이다. 누를 수 없고 화면 읽기에서는 숨긴다(이름은 곁의 글이 말한다).
 * 이미지는 `https`일 때만 부르고 세션 토큰은 싣지 않는다(Coil 기본 클라이언트)
 */
@Composable
fun ProgramThumbnail(program: Program, size: Dp, modifier: Modifier = Modifier) {
    val hostLogo = program.organization?.logoUrl ?: program.host?.logoUrl
    val logo = httpsOrNull(program.logo?.url) ?: httpsOrNull(hostLogo)
    val shape = RoundedCornerShape(size * 0.19f)
    // 받는 동안과 받지 못했을 때는 뒤의 첫 글자 타일이 보인다(목록 행마다 하위 구성을 만들지 않으려고 겹쳐 그린다)
    var loaded by remember(logo) { mutableStateOf(false) }
    Box(
        modifier
            .size(size)
            .clip(shape)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clearAndSetSemantics {},
    ) {
        if (!loaded) InitialTile(program, size)
        if (logo != null) {
            AsyncImage(
                model = logo,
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
                onError = { loaded = false },
            )
        }
    }
}

@Composable
private fun InitialTile(program: Program, size: Dp) {
    val tint = program.brandTint()
    val initial = (program.organization?.initial ?: program.host?.initial)
        ?.takeIf { it.isNotBlank() }
        ?: program.hostName?.take(1)
        ?: program.name.take(1)
    Box(
        Modifier.fillMaxSize().background(tint ?: TealFill),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initial,
            style = if (size >= 56.dp) {
                MaterialTheme.typography.headlineMedium
            } else {
                MaterialTheme.typography.titleLarge
            },
            color = tint?.onBrandColor() ?: OnTealFill,
        )
    }
}
