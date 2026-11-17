package io.wid.dearby.views.organization

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.ui.OrganizationThumbnail
import io.wid.dearby.entities.program.ActivityCounts
import io.wid.dearby.entities.program.ProgramLabels
import io.wid.dearby.features.follow.FollowButton
import io.wid.dearby.features.follow.FollowerCountLine
import io.wid.dearby.shared.ui.DearbyBannerHead
import io.wid.dearby.shared.ui.DearbyCountLine
import io.wid.dearby.shared.ui.parseBrandColor

/**
 * 조직 화면의 머리(시안 ⑦): 배너(브랜드 색, 조직에는 커버가 없다)와 배너에 걸친 로고 → 이름 → 경로 줄 → 지역 → 개수 줄.
 * 경로 줄은 최상위부터 현재 조직까지(`삼성 › 삼성전자`)이고 상위 조직은 청록 글자로 누르면 그 조직 화면, 현재 조직은 굵은 글자다.
 * 개수 줄은 프로그램 목록이 오면 그린다([counts]와 [programCount]). 팔로우 단추는 로고 줄 오른쪽에 두고 팔로워 수는 개수 줄 위에 둔다
 */
@Composable
fun OrganizationHeadView(
    organization: Organization,
    programCount: Int?,
    counts: ActivityCounts?,
    onOpenOrganization: (String) -> Unit,
    onToggleFollow: () -> Unit,
    followBusy: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        DearbyBannerHead(
            coverUrl = null,
            tint = parseBrandColor(organization.brandColor),
            action = {
                FollowButton(
                    following = organization.following == true,
                    onClick = onToggleFollow,
                    enabled = !followBusy,
                )
            },
        ) {
            OrganizationThumbnail(organization, it)
        }
        Text(
            organization.name,
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(top = 14.dp).semantics { heading() },
        )
        if (organization.ancestors.isNotEmpty()) PathLine(organization, onOpenOrganization)
        organization.region?.takeIf { it.isNotBlank() }?.let {
            Row(
                Modifier.padding(top = 4.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_group_pin),
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        FollowerCountLine(organization.followerCount, Modifier.padding(top = 8.dp))
        if (programCount != null && counts != null) {
            DearbyCountLine(
                ProgramLabels.organizationCounts(programCount, counts),
                Modifier.padding(top = 4.dp),
            )
        }
    }
}

// 경로 줄: 건물 아이콘 → 상위 조직(청록, 눌러 이동) › … › 현재 조직(굵게). 자르지 않고 줄을 바꾼다
@Composable
private fun PathLine(organization: Organization, onOpenOrganization: (String) -> Unit) {
    val path = stringResource(R.string.organization_path)
    FlowRow(
        Modifier.padding(top = 4.dp).semantics { contentDescription = path },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Apartment,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        organization.ancestors.forEach { ancestor ->
            Text(
                ancestor.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(
                        onClickLabel = stringResource(R.string.organization_open_ancestor),
                        role = Role.Button,
                    ) { onOpenOrganization(ancestor.id) }
                    .minimumInteractiveComponentSize(),
            )
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            organization.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
