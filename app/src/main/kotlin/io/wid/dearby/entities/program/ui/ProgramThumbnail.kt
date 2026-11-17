package io.wid.dearby.entities.program.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import io.wid.dearby.entities.organization.logoCandidates
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.shared.ui.LogoTile
import io.wid.dearby.shared.ui.httpsOrNull

/**
 * 프로그램의 정사각 썸네일(서버 program.md "썸네일과 커버"): 프로그램 로고 → 조직의 로고 후보(보여 줄 로고 → 자동 아이콘 → 회사 도메인 로고,
 * organization.md "썸네일") → 브랜드 색 바탕에 조직 첫 글자. 조직 없이 사용자가 연 프로그램은 연 사람의 프로필 사진이다.
 * 바탕색은 프로그램 색 → 조직 색 → 청록이다
 */
@Composable
fun ProgramThumbnail(program: Program, size: Dp, modifier: Modifier = Modifier) {
    val host = program.organization?.logoCandidates()
        ?: listOfNotNull(program.host?.logoUrl)
    val initial = (program.organization?.initial ?: program.host?.initial)
        ?.takeIf { it.isNotBlank() }
        ?: program.hostName?.take(1)
        ?: program.name.take(1)
    LogoTile(
        logoUrls = listOfNotNull(program.logo?.url) + host,
        tint = program.brandTint(),
        initial = initial,
        size = size,
        modifier = modifier,
    )
}

/**
 * 카드 왼쪽 정사각 썸네일(홈의 내 활동 카드): 프로그램 커버가 있으면 그것(가운데 맞춰 자름, 모서리 12), 없거나 받지 못하면
 * [ProgramThumbnail]의 조직 로고 · 첫 글자 모양이다. 꾸밈이라 화면 읽기에서는 숨긴다
 */
@Composable
fun ProgramCoverThumbnail(program: Program, size: Dp, modifier: Modifier = Modifier) {
    val url = httpsOrNull(program.cover?.url)
    if (url == null) {
        ProgramThumbnail(program, size, modifier)
        return
    }
    SubcomposeAsyncImage(
        model = url,
        contentDescription = null,
        modifier = modifier.size(size).clip(RoundedCornerShape(12.dp)).clearAndSetSemantics {},
        contentScale = ContentScale.Crop,
        loading = { ProgramThumbnail(program, size) },
        error = { ProgramThumbnail(program, size) },
    )
}
