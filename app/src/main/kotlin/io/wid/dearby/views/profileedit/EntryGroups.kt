package io.wid.dearby.views.profileedit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.category.JobCategoryStore
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.profile.EntryKind
import io.wid.dearby.entities.profile.LinkGroup
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.profile.ProfileEditing
import io.wid.dearby.entities.profile.ProfileLimits
import io.wid.dearby.entities.profile.domesticPhone
import io.wid.dearby.entities.profile.key
import io.wid.dearby.features.changehandle.ChangeHandleSheet
import io.wid.dearby.features.editprofile.ConnectedEntrySheet
import io.wid.dearby.features.editprofile.CurrentJobSheet
import io.wid.dearby.features.editprofile.EntryIcon
import io.wid.dearby.features.editprofile.ProfileEntrySheet
import io.wid.dearby.features.editprofile.ProfileLinkSheet
import io.wid.dearby.features.editprofile.verificationLabel
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader

internal const val SHEET_HANDLE = "handle"
private const val SHEET_ENTRY = "entry:"
private const val SHEET_LINK = "link:"
private const val SHEET_NEW_LINK = "link-new"

/**
 * 연락처 · SNS · 링크 묶음(웹 `ContactGroup` · `SocialLinkGroup` · `LinkGroup`과 같은 뜻): 넣은 것만 줄(로고 · 값 | 비공개면 자물쇠)이고
 * 맨 아래에 "추가" 줄이 있다. 줄을 누르면 고치기 시트다. 연결해서 들어오는 GitHub · 디스코드는 연결돼 있을 때만 줄이 나오고
 * 공개 여부만 바꾼다. 누르면 [onOpen]에 열 시트의 이름을 넘긴다
 */
@Composable
internal fun EntryGroups(profile: MyProfile, enabled: Boolean, onOpen: (String) -> Unit) {
    EntryGroup(
        LinkGroup.Contact,
        R.string.profile_group_contact,
        R.string.profile_edit_add_contact,
        profile,
        enabled,
        onOpen,
    )
    EntryGroup(
        LinkGroup.Sns,
        R.string.profile_group_sns,
        R.string.profile_edit_add_sns,
        profile,
        enabled,
        onOpen,
    )
    CustomLinksGroup(profile, enabled, onOpen)
}

@Composable
private fun EntryGroup(
    group: LinkGroup,
    title: Int,
    addTitle: Int,
    profile: MyProfile,
    enabled: Boolean,
    onOpen: (String) -> Unit,
) {
    val items = ProfileEditing.items(group, profile)
    val addable = ProfileEditing.addable(group, profile)
    DearbyGroupHeader(stringResource(title))
    DearbyGroup {
        items.forEachIndexed { index, item ->
            if (index > 0) DearbyGroupDivider()
            val value = when {
                item.kind.isPageUrl -> item.value.withoutScheme()
                item.kind == EntryKind.Phone -> domesticPhone(item.value)
                else -> item.value
            }
            EntryRow(
                headline = value,
                isPublic = item.isPublic,
                enabled = enabled,
                icon = { EntryIcon(item.kind, description = item.kind.label) },
                onClick = { onOpen(SHEET_ENTRY + item.kind.type) },
                status = verificationLabel(item.verified),
            )
        }
        if (addable.isNotEmpty()) {
            if (items.isNotEmpty()) DearbyGroupDivider()
            AddKindRow(stringResource(addTitle), enabled, addable) {
                onOpen(SHEET_ENTRY + it.type)
            }
        }
    }
}

@Composable
private fun CustomLinksGroup(profile: MyProfile, enabled: Boolean, onOpen: (String) -> Unit) {
    DearbyGroupHeader(stringResource(R.string.profile_edit_links))
    DearbyGroup {
        profile.links.forEachIndexed { index, link ->
            if (index > 0) DearbyGroupDivider()
            val address = link.url.withoutScheme()
            EntryRow(
                headline = link.title?.takeIf(String::isNotBlank) ?: address,
                supporting = address.takeIf { !link.title.isNullOrBlank() },
                isPublic = link.isPublic,
                enabled = enabled,
                icon = {
                    Icon(
                        painterResource(R.drawable.ic_arrow_outward),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                },
                onClick = { onOpen(SHEET_LINK + link.url) },
            )
        }
        if (profile.links.size < ProfileLimits.LINKS) {
            if (profile.links.isNotEmpty()) DearbyGroupDivider()
            AddRow(stringResource(R.string.profile_edit_add_link), enabled) {
                onOpen(SHEET_NEW_LINK)
            }
        }
    }
}

// 넣은 항목 한 줄: 줄 전체가 하나의 누르는 대상이고 화면 읽기가 "종류, 값, 공개 여부, 버튼, 고치기" 순으로 읽는다.
// [status]는 오른쪽 보조 글자(이메일 · 전화의 인증 여부)이고, 비공개이면 그 오른쪽에 자물쇠가 붙는다
@Composable
private fun EntryRow(
    headline: String,
    isPublic: Boolean,
    enabled: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    supporting: String? = null,
    status: String? = null,
) {
    val state = stringResource(
        if (isPublic) R.string.profile_edit_state_public else R.string.profile_edit_state_private,
    )
    ListItem(
        headlineContent = { Text(headline, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = Modifier
            .clickable(
                enabled = enabled,
                onClickLabel = stringResource(R.string.profile_edit_row_edit),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { stateDescription = state },
        supportingContent = supporting?.let {
            { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        leadingContent = icon,
        trailingContent = if (isPublic && status == null) {
            null
        } else {
            {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (status != null) {
                        Text(
                            status,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!isPublic) {
                        Icon(
                            Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

// 추가 줄
@Composable
internal fun AddRow(title: String, enabled: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title, color = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        leadingContent = {
            Icon(
                Icons.Outlined.AddCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

// 종류를 골라 더하는 추가 줄: 남은 종류가 하나면 바로 시트를 열고, 둘 이상이면 메뉴로 고른다
@Composable
private fun AddKindRow(
    title: String,
    enabled: Boolean,
    kinds: List<EntryKind>,
    onPick: (EntryKind) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        AddRow(title, enabled) {
            if (kinds.size == 1) onPick(kinds.first()) else expanded = true
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.small,
        ) {
            kinds.forEach { kind ->
                DropdownMenuItem(
                    text = { Text(kind.label) },
                    leadingIcon = { EntryIcon(kind, description = null) },
                    onClick = {
                        expanded = false
                        onPick(kind)
                    },
                )
            }
        }
    }
}

/**
 * 열린 시트 하나([id]는 `sheet` 문자열). 그릴 시트가 없으면(회전 뒤 되살아났는데 링크 · 연결이 이미 없음, 모르는 종류) 바로 닫는다.
 * 시트는 연 때의 항목을 쥔다: 저장으로 프로필이 바뀌어도 내려가는 동안 내용이 바뀌거나 사라지지 않게
 * `remember(id)`로 처음 한 번만 프로필에서 찾는다
 */
@Composable
internal fun EditSheets(
    id: String,
    profile: MyProfile,
    store: MyProfileStore,
    profiles: ProfileApi,
    organizations: OrganizationApi,
    categories: JobCategoryStore,
    onDismiss: () -> Unit,
) {
    when {
        id == SHEET_NEW_JOB -> CurrentJobSheet(
            existing = null,
            store = store,
            organizations = organizations,
            categories = categories,
            onDismiss = onDismiss,
        )

        id.startsWith(SHEET_JOB) -> {
            val job = remember(id) {
                currentJobKeyOf(id)?.let { key ->
                    profile.currentJobs.firstOrNull { it.key == key }
                }
            }
            if (job != null) {
                CurrentJobSheet(job, store, organizations, categories, onDismiss)
            } else {
                CloseNow(onDismiss)
            }
        }

        id == SHEET_HANDLE -> ChangeHandleSheet(
            current = profile.handle,
            profiles = profiles,
            onChanged = store::replace,
            onDismiss = onDismiss,
        )

        id == SHEET_NEW_LINK -> ProfileLinkSheet(
            original = null,
            store = store,
            onDismiss = onDismiss,
        )

        id.startsWith(SHEET_LINK) -> {
            val link = remember(id) {
                profile.links.firstOrNull { it.url == id.removePrefix(SHEET_LINK) }
            }
            if (link != null) ProfileLinkSheet(link, store, onDismiss) else CloseNow(onDismiss)
        }

        id.startsWith(SHEET_ENTRY) -> {
            val kind = EntryKind.byType(id.removePrefix(SHEET_ENTRY))
            val item = remember(id) { kind?.let { ProfileEditing.item(it, profile) } }
            when {
                kind == null -> CloseNow(onDismiss)

                // 이메일 · 전화는 더하지 못한다: 넣은 항목이 없어졌으면(다른 곳에서 지워짐) 닫는다
                kind.requiresVerification && item == null -> CloseNow(onDismiss)

                kind.connected ->
                    if (item != null) {
                        ConnectedEntrySheet(item, store, onDismiss)
                    } else {
                        CloseNow(onDismiss)
                    }

                else -> ProfileEntrySheet(kind, item, store, onDismiss)
            }
        }

        else -> CloseNow(onDismiss)
    }
}

// 그릴 시트가 없는데 열린 이름이 남아 있으면 바로 비운다
@Composable
private fun CloseNow(onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { onDismiss() }
}

// 줄에 보이는 주소: 스킴을 뗀다
private fun String.withoutScheme(): String = replace(Regex("(?i)^https?://"), "")
