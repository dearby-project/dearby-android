package io.wid.dearby.views.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.BuildConfig
import io.wid.dearby.R
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.ui.Avatar
import io.wid.dearby.features.inquiry.InquiryApi
import io.wid.dearby.features.inquiry.InquirySheet
import io.wid.dearby.shared.lib.openExternal
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.ThemeMode
import io.wid.dearby.shared.ui.dearbyDialogOutline
import kotlinx.coroutines.launch

// Play 스토어의 이 앱 페이지. Play 스토어가 있는 기기에서는 https 주소도 스토어 앱이 받는다
private const val PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=io.wid.dearby"

/**
 * 설정(시안 ㉗-h, 내 프로필 탭 우상단 톱니로 연다): 사진 · 이름 카드(프로필이 있을 때만, 누르면 프로필 수정) → 계정 설정 · 소속 · 차단한 사람 → 환경설정(알림 · 캘린더 구독 · 권한 · 화면 모드) → 리소스(스토어 리뷰 · 지원팀 문의)
 * → 로그아웃(확인 대화상자) → 바닥 줄(버전 · 이용약관 · 개인정보 처리방침 · 오픈소스 라이선스).
 * 환경설정의 첫 줄은 알림 설정이다. 프로필이 없어도 열린다.
 * [inquiryEmail]은 문의 시트의 이메일 칸을 미리 채울 프로필의 이메일 연락처다
 */
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    profile: MyProfile?,
    inquiryEmail: String,
    inquiries: InquiryApi,
    onBack: () -> Unit,
    onOpenProfileEdit: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenAffiliations: () -> Unit,
    onOpenFollows: () -> Unit,
    onOpenBlocks: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var inquiryOpen by rememberSaveable { mutableStateOf(false) }
    var confirmingSignOut by rememberSaveable { mutableStateOf(false) }
    val openFailed = stringResource(R.string.link_open_failed)
    val inquirySent = stringResource(R.string.settings_inquiry_sent)

    fun open(href: String) {
        if (!context.openExternal(href)) {
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(openFailed)
            }
        }
    }

    SettingsPage(
        title = stringResource(R.string.settings_title),
        onBack = onBack,
        modifier = modifier,
        snackbar = snackbar,
    ) {
        if (profile != null) {
            DearbyGroup(Modifier.padding(bottom = 16.dp)) {
                ProfileCard(profile, onOpenProfileEdit)
            }
        }
        DearbyGroup {
            SettingsRow(
                title = stringResource(R.string.settings_account),
                icon = Icons.Outlined.AccountCircle,
                end = RowEnd.Chevron,
                onClick = onOpenAccount,
            )
            DearbyGroupDivider()
            SettingsRow(
                title = stringResource(R.string.settings_affiliations),
                iconRes = R.drawable.ic_group_school,
                end = RowEnd.Chevron,
                onClick = onOpenAffiliations,
            )
            DearbyGroupDivider()
            SettingsRow(
                title = stringResource(R.string.settings_follows),
                icon = Icons.Outlined.PersonAdd,
                end = RowEnd.Chevron,
                onClick = onOpenFollows,
            )
            DearbyGroupDivider()
            SettingsRow(
                title = stringResource(R.string.settings_blocks),
                icon = Icons.Outlined.Block,
                end = RowEnd.Chevron,
                onClick = onOpenBlocks,
            )
        }

        DearbyGroupHeader(stringResource(R.string.settings_preferences))
        DearbyGroup {
            SettingsRow(
                title = stringResource(R.string.settings_notifications),
                icon = Icons.Outlined.Notifications,
                end = RowEnd.Chevron,
                onClick = onOpenNotifications,
            )
            DearbyGroupDivider()
            SettingsRow(
                title = stringResource(R.string.settings_calendar),
                icon = Icons.Outlined.CalendarMonth,
                end = RowEnd.Chevron,
                onClick = onOpenCalendar,
            )
            DearbyGroupDivider()
            SettingsRow(
                title = stringResource(R.string.settings_permissions),
                icon = Icons.Outlined.Lock,
                end = RowEnd.Chevron,
                onClick = onOpenPermissions,
            )
            DearbyGroupDivider()
            SettingsRow(
                title = stringResource(R.string.settings_theme),
                iconRes = R.drawable.ic_dark_mode,
                value = stringResource(themeMode.label),
                end = RowEnd.Chevron,
                onClick = onOpenTheme,
            )
        }

        DearbyGroupHeader(stringResource(R.string.settings_resources))
        DearbyGroup {
            SettingsRow(
                title = stringResource(R.string.settings_store_review),
                icon = Icons.Outlined.Star,
                end = RowEnd.External,
                clickLabel = stringResource(R.string.settings_open_store),
                onClick = { open(PLAY_STORE_URL) },
            )
            DearbyGroupDivider()
            SettingsRow(
                title = stringResource(R.string.settings_inquiry),
                icon = Icons.Outlined.Email,
                onClick = { inquiryOpen = true },
            )
        }

        DearbyGroup(Modifier.padding(top = 24.dp)) {
            SettingsActionRow(
                stringResource(R.string.sign_out),
                onClick = { confirmingSignOut = true },
            )
        }

        Footer(::open)
    }

    if (inquiryOpen) {
        InquirySheet(
            inquiries = inquiries,
            prefillEmail = inquiryEmail,
            onSent = {
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(inquirySent)
                }
            },
            onDismiss = { inquiryOpen = false },
        )
    }

    if (confirmingSignOut) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { confirmingSignOut = false },
            title = { Text(stringResource(R.string.sign_out)) },
            text = { Text(stringResource(R.string.settings_sign_out_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingSignOut = false
                    onSignOut()
                }) { Text(stringResource(R.string.sign_out)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingSignOut = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

// 사진 · 이름 카드: 첫 글자 원, 이름, @핸들. 누르면 프로필 수정이다
@Composable
private fun ProfileCard(profile: MyProfile, onClick: () -> Unit) {
    ListItem(
        headlineContent = {
            Text(
                profile.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = Modifier.clickableRow(enabled = true, onClick = onClick),
        supportingContent = {
            Text("@${profile.handle}", style = MaterialTheme.typography.bodySmall)
        },
        leadingContent = {
            Avatar(
                profile.name,
                size = 56.dp,
                textStyle = MaterialTheme.typography.titleLarge,
                imageUrl = profile.imageUrl,
            )
        },
        trailingContent = {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

// 바닥 줄: 버전과 약관 링크(웹 페이지, DEARBY_WEB_ORIGIN 기준). 링크는 누르는 영역을 48dp로 한다
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Footer(open: (String) -> Unit) {
    val links = listOf(
        stringResource(R.string.settings_terms) to "/terms",
        stringResource(R.string.settings_privacy) to "/privacy",
        stringResource(R.string.settings_licenses) to "/licenses",
    )
    val browser = stringResource(R.string.settings_open_in_browser)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(
                R.string.settings_version,
                BuildConfig.VERSION_NAME,
                BuildConfig.VERSION_CODE,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            links.forEachIndexed { index, (title, path) ->
                if (index > 0) {
                    Text(
                        "·",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
                Box(
                    Modifier.heightIn(min = 48.dp)
                        .clickable(onClickLabel = browser, role = Role.Button) {
                            open(BuildConfig.DEARBY_WEB_ORIGIN + path)
                        }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.bodySmall.copy(
                            textDecoration = TextDecoration.Underline,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
