package io.wid.dearby.entities.profile.ui

import android.content.ClipData
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.ContactLine
import io.wid.dearby.entities.profile.LineKind
import io.wid.dearby.entities.profile.LinkGroup
import io.wid.dearby.entities.profile.LinkItem
import io.wid.dearby.entities.profile.ProfileContent
import io.wid.dearby.entities.profile.contactLines
import io.wid.dearby.entities.profile.joinedLabel
import io.wid.dearby.entities.profile.linkGroups
import io.wid.dearby.shared.lib.openExternal
import io.wid.dearby.shared.ui.DearbyCard
import kotlinx.coroutines.launch

/**
 * 프로필 머리(시안 ㉗-a · ㉗-i, 웹 ProfileSummary와 같은 배치): 이름 첫 글자 원 옆 이름 · @핸들 · 직업, 아래 소개(3줄까지) ·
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
            Avatar(profile.name)
            Column(Modifier.padding(start = 16.dp)) {
                Text(
                    profile.name,
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "@${profile.handle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                profile.job?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        profile.bio?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyLarge,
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

// 사진이 없어 이름 첫 글자 원(민트 바탕에 청록 글자). 글자는 꾸밈이라 화면 읽기는 건너뛴다.
// 시안의 32/700은 글자 계층 열 가지에 없어 화면 제목 26/700을 쓴다
@Composable
private fun Avatar(name: String) {
    Box(
        Modifier
            .size(80.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (name.isEmpty()) "" else String(Character.toChars(name.codePointAt(0))),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
        )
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
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// 묶음 이름(라벨) 바로 아래 둥근 아이콘 버튼 가로 한 줄, 넘치면 줄바꿈. 버튼은 40dp이고 누르는 영역은 Material이 48dp로 넓힌다
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkRow(group: LinkGroup, items: List<LinkItem>, showMessage: (String) -> Unit) {
    val context = LocalContext.current
    val openFailed = stringResource(R.string.link_open_failed)
    val dark = isSystemInDarkTheme()
    val label = if (group == LinkGroup.Contact) {
        R.string.profile_group_contact
    } else {
        R.string.profile_group_sns
    }
    Text(
        stringResource(label),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp).semantics { heading() },
    )
    FlowRow(
        Modifier.padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEach { item ->
            OutlinedIconButton(onClick = {
                if (!context.openExternal(item.href)) showMessage(openFailed)
            }) {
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
// 오른쪽 ↗를 따로 누르면 메일 쓰기 · 전화 걸기. 이메일 · 전화는 본인 확인을 하지 않으니 확인 표시를 붙이지 않는다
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
