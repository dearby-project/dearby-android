package io.wid.dearby.entities.organization.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import io.wid.dearby.entities.organization.OrganizationSummary
import io.wid.dearby.entities.organization.logoCandidates
import io.wid.dearby.shared.ui.LogoTile
import io.wid.dearby.shared.ui.parseBrandColor

/** 조직의 정사각 썸네일: 서버 계약의 로고 후보([logoCandidates]) → 브랜드 색(없으면 청록) 바탕에 첫 글자 */
@Composable
fun OrganizationThumbnail(
    organization: OrganizationSummary,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    LogoTile(
        logoUrls = organization.logoCandidates(),
        tint = parseBrandColor(organization.brandColor),
        initial = organization.initial?.takeIf { it.isNotBlank() } ?: organization.name.take(1),
        size = size,
        modifier = modifier,
    )
}
