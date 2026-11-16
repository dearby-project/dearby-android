package io.wid.dearby.widgets.organizationlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.ui.OrganizationThumbnail
import io.wid.dearby.shared.ui.DearbySpacing

/**
 * 하위 조직 행(시안 ⑦): 64dp 로고 또는 첫 글자 썸네일 + 이름. 같은 이름의 조직을 가르도록 지역(`경기 수원시`)이 있으면 이름 아래 한 줄에 둔다.
 * 줄 전체가 하나의 버튼이다
 */
@Composable
fun OrganizationRow(
    organization: Organization,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** 이름 아래 덧붙는 한 줄(발견의 `활동 5개`) */
    detail: String? = null,
) {
    val region = listOfNotNull(organization.region?.takeIf { it.isNotBlank() }, detail)
        .joinToString(" · ").takeIf(String::isNotEmpty)
    val spoken = listOfNotNull(organization.name, region).joinToString(", ")
    Row(
        modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.organization_open),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = DearbySpacing.cardInset, vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OrganizationThumbnail(organization, 64.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                organization.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (region != null) {
                Text(
                    region,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
