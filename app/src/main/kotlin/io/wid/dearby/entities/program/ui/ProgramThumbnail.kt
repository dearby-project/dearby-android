package io.wid.dearby.entities.program.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import io.wid.dearby.entities.organization.logoCandidates
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.shared.ui.LogoTile

/**
 * 프로그램의 정사각 썸네일(서버 program.md "썸네일과 커버"): 프로그램 로고 → 조직의 로고 후보(보여 줄 로고 → 자동 아이콘 → 회사 도메인 로고,
 * organization.md "썸네일") → 브랜드 색 바탕에 조직 첫 글자. 조직 없이 사용자가 연 프로그램은 연 사람의 프로필 사진이다.
 * 바탕색은 프로그램 색 → 조직 색 → 청록이다
 */
@Composable
fun ProgramThumbnail(program: Program, size: Dp, modifier: Modifier = Modifier) {
    val host = program.organization?.summary?.logoCandidates()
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
