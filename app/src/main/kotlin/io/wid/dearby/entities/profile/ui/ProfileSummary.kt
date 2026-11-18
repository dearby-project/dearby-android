package io.wid.dearby.entities.profile.ui

import android.content.ClipData
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.Contact
import io.wid.dearby.entities.profile.ContactLine
import io.wid.dearby.entities.profile.LineKind
import io.wid.dearby.entities.profile.LinkGroup
import io.wid.dearby.entities.profile.LinkItem
import io.wid.dearby.entities.profile.ProfileContent
import io.wid.dearby.entities.profile.contactLines
import io.wid.dearby.entities.profile.contactLinkItems
import io.wid.dearby.entities.profile.jobHeadline
import io.wid.dearby.entities.profile.joinedLabel
import io.wid.dearby.entities.profile.linkGroups
import io.wid.dearby.shared.lib.openExternal
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.isDearbyDark
import kotlinx.coroutines.launch

/**
 * 프로필 머리(시안 ㉗-a · ㉗-i, 웹 ProfileSummary와 같은 배치): 사진(없으면 이름 첫 글자) 원 옆 이름 · @핸들 · 현직업 줄들, 아래 소개(3줄까지) ·
 * 가입 시기 · 아이콘 줄 두 묶음("연락처" · "SNS") · 이메일 · 전화 줄. 내 프로필과 다른 사람 프로필이 함께 쓴다.
 * 보일 칸이 없는 묶음은 라벨도 그리지 않는다. [joinedAt]은 내 프로필에만 있다(다른 사람 프로필에는 가입일이 오지 않는다).
 * 링크를 열 수 없거나 값을 복사했을 때(Android 12L 이하만) 알릴 말은 [showMessage]로 넘긴다
 */
@Composable
fun ProfileSummary(
    profile: ProfileContent,
    showMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    joinedAt: String? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(profile.name, imageUrl = profile.imageUrl)
            Column(Modifier.padding(start = 16.dp)) {
                Text(
                    profile.name,
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "@${profile.handle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                profile.jobHeadline()?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        // 큰 글자에서는 두 줄까지 보인다(한 줄로 자르면 "디어바이 · Android · …"처럼 직업이 말없이 사라진다)
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        profile.bio?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
        joinedLabel(joinedAt)?.let { Joined(it) }
        profile.linkGroups().forEach { (group, items) -> LinkRow(group, items, showMessage) }
        val lines = profile.contactLines()
        if (lines.isNotEmpty()) {
            DearbyCard(Modifier.padding(top = 16.dp)) {
                lines.forEach { ContactRow(it, showMessage) }
            }
        }
    }
}

/**
 * 연락처 목록만 그린다(팀 화면의 팀원 연락처): 로고 아이콘 줄(디스코드 · LINE · WhatsApp · Instagram) → 이메일 · 전화 줄(누르면 복사, ↗는 메일 · 전화).
 * 그릴 것이 없으면 아무것도 그리지 않는다
 */
@Composable
fun ContactList(
    contacts: List<Contact>,
    showMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = contacts.contactLinkItems()
    val lines = contacts.contactLines()
    if (items.isEmpty() && lines.isEmpty()) return
    Column(modifier) {
        if (items.isNotEmpty()) LinkButtons(items, showMessage)
        lines.forEach { ContactRow(it, showMessage) }
    }
}

@Composable
private fun Joined(label: String) {
    Row(
        Modifier.padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            Icons.Outlined.DateRange,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// 묶음 이름(라벨) 바로 아래 둥근 아이콘 버튼 가로 한 줄, 넘치면 줄바꿈. 버튼은 40dp이고 누르는 영역은 Material이 48dp로 넓힌다
@Composable
private fun LinkRow(group: LinkGroup, items: List<LinkItem>, showMessage: (String) -> Unit) {
    val label = if (group == LinkGroup.Contact) {
        R.string.profile_group_contact
    } else {
        R.string.profile_group_sns
    }
    Text(
        stringResource(label),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp).semantics { heading() },
    )
    LinkButtons(items, showMessage, Modifier.padding(top = 2.dp))
}

// 둥근 로고 아이콘 버튼 가로 줄(넘치면 줄바꿈)
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkButtons(
    items: List<LinkItem>,
    showMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val openFailed = stringResource(R.string.link_open_failed)
    val dark = isDearbyDark()
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEach { item ->
            OutlinedIconButton(
                onClick = { if (!context.openExternal(item.href)) showMessage(openFailed) },
                // 테두리는 테두리색(웹 SocialLinks `border-border`). 버튼은 로고로 알아본다
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                // 서비스 로고는 회사 지침대로 검정(라이트) · 흰색(다크)만 쓴다. 링크 아이콘은 글자색을 따른다
                Icon(
                    painterResource(item.kind?.logo() ?: R.drawable.ic_arrow_outward),
                    contentDescription = item.label,
                    tint = if (item.kind == null) {
                        LocalContentColor.current
                    } else if (dark) {
                        Color.White
                    } else {
                        Color.Black
                    },
                )
            }
        }
    }
}

// 이메일 · 전화 줄: 줄을 누르면 값을 복사하고(Android 13 이상은 시스템이 복사 확인을 띄운다. 12L 이하만 앱이 알린다),
// 오른쪽 ↗를 따로 누르면 메일 쓰기 · 전화 걸기. 이 머리에는 인증 표시를 붙이지 않는다(시안 ㉗-a · ㉗-i에 없다)
@Composable
private fun ContactRow(line: ContactLine, showMessage: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copied = stringResource(R.string.copied)
    val openFailed = stringResource(R.string.link_open_failed)
    val email = line.kind == LineKind.Email
    ListItem(
        headlineContent = { Text(line.value, style = MaterialTheme.typography.titleMedium) },
        modifier = Modifier.clickable(onClickLabel = stringResource(R.string.contact_copy)) {
            scope.launch {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, line.value)))
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) showMessage(copied)
            }
        },
        leadingContent = {
            Icon(
                if (email) Icons.Outlined.Email else Icons.Outlined.Phone,
                contentDescription = stringResource(
                    if (email) R.string.contact_email else R.string.contact_phone,
                ),
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        trailingContent = {
            IconButton(onClick = {
                if (!context.openExternal(line.href)) showMessage(openFailed)
            }) {
                Icon(
                    painterResource(R.drawable.ic_arrow_outward),
                    contentDescription = stringResource(
                        if (email) R.string.contact_email_send else R.string.contact_phone_call,
                    ),
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
