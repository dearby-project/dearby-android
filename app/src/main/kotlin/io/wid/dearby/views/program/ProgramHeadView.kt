package io.wid.dearby.views.program

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.ui.OrganizationThumbnail
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.program.ProgramLabels
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.entities.program.ui.brandTint
import io.wid.dearby.entities.program.ui.programKindIcon
import io.wid.dearby.features.follow.FollowButton
import io.wid.dearby.features.follow.FollowerCountLine
import io.wid.dearby.shared.ui.DearbyBannerHead
import io.wid.dearby.shared.ui.DearbyCountLine
import io.wid.dearby.shared.ui.DearbyDropdownMenu

/**
 * 프로그램 화면의 머리(시안 ⑤ ⑥): 배너(커버, 없으면 브랜드 색)와 배너에 걸친 로고 → 이름 → 조직 줄 → 종류 줄 → 태그 칩 → 개수 줄.
 * 조직 줄은 상위 조직이 없으면 바로 조직 화면으로, 있으면 이 조직부터 위로의 사슬을 메뉴로 보인다.
 * 팔로우 단추는 로고 줄 오른쪽에, 팔로워 수는 개수 줄 위에 둔다. 소개 글(시안에 칸이 없다)은 그리지 않는다
 */
@Composable
fun ProgramHeadView(
    program: Program,
    onOpenOrganization: (String) -> Unit,
    onToggleFollow: () -> Unit,
    followBusy: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        DearbyBannerHead(
            coverUrl = program.cover?.url,
            tint = program.brandTint(),
            action = {
                FollowButton(
                    following = program.following == true,
                    onClick = onToggleFollow,
                    enabled = !followBusy,
                )
            },
        ) {
            ProgramThumbnail(program, it)
        }
        Text(
            program.name,
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(top = 14.dp).semantics { heading() },
        )
        OrganizationLine(program, onOpenOrganization)
        ProgramKind.label(program.kind)?.let { label ->
            Row(
                Modifier.padding(top = 4.dp).clearAndSetSemantics { contentDescription = label },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painterResource(programKindIcon(program.kind)),
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (program.tags.isNotEmpty()) {
            FlowRow(
                Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                program.tags.forEach { TagChip(it.name) }
            }
        }
        FollowerCountLine(program.followerCount, Modifier.padding(top = 4.dp))
        val counts = ProgramLabels.programCounts(program.activityCounts)
        if (counts.isNotEmpty()) DearbyCountLine(counts, Modifier.padding(top = 4.dp))
    }
}

// 조직 줄: 건물 아이콘 + 조직 이름 + 꺾쇠(상위 조직이 없으면 오른쪽, 있으면 아래). 사용자가 직접 연 프로그램은 열 조직 화면이 없어 이름만 보인다
@Composable
private fun OrganizationLine(program: Program, onOpenOrganization: (String) -> Unit) {
    val organization = program.organization
    if (organization == null) {
        program.hostName?.let { LineLabel(it, chevron = null, Modifier) }
        return
    }
    if (organization.ancestors.isEmpty()) {
        LineLabel(
            organization.name,
            chevron = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            Modifier.clickable(
                onClickLabel = stringResource(R.string.organization_open),
                role = Role.Button,
            ) { onOpenOrganization(organization.id) },
        )
    } else {
        ParentMenuLine(organization, onOpenOrganization)
    }
}

@Composable
private fun ParentMenuLine(organization: Organization, onOpenOrganization: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val description = stringResource(R.string.program_organization_parents, organization.name)
    Box {
        LineLabel(
            organization.name,
            chevron = Icons.Outlined.KeyboardArrowDown,
            // 안쪽 글이 따로 읽히지 않게 이름을 한 번에 준다(역할과 동작은 clickable이 가진다)
            Modifier.clickable(role = Role.Button) { expanded = true }
                .clearAndSetSemantics { contentDescription = description },
        )
        DearbyDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            (listOf(organization) + organization.ancestors.asReversed()).forEachIndexed {
                    index,
                    item,
                ->
                DropdownMenuItem(
                    text = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { OrganizationThumbnail(item, 24.dp) },
                    trailingIcon = {
                        Text(
                            stringResource(
                                if (index == 0) {
                                    R.string.program_organization_role
                                } else {
                                    R.string.program_organization_parent_role
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = {
                        expanded = false
                        onOpenOrganization(item.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun LineLabel(name: String, chevron: ImageVector?, modifier: Modifier) {
    Row(
        modifier.heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Outlined.Apartment,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (chevron != null) {
            Icon(
                chevron,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// 태그 칩(시안 `chip`): 민트 바탕 청록 글자 13/600 캡슐. 누르는 동작은 없다
@Composable
private fun TagChip(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}
