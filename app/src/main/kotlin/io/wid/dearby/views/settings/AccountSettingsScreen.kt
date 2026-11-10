package io.wid.dearby.views.settings

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.identity.IdentitiesState
import io.wid.dearby.entities.identity.Identity
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.profile.joinedDayLabel
import io.wid.dearby.features.auth.LinkError
import io.wid.dearby.features.auth.LinkUiState
import io.wid.dearby.features.auth.SignInProvider
import io.wid.dearby.features.changehandle.ChangeHandleSheet
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 알림창에 보일 제목과 문장 */
private data class Notice(val title: String, val message: String)

// 서버의 소문자 제공자 이름(목록 · 해제). 연결 주소의 apple-web은 로그인 쪽이 안다
private val SignInProvider.serverName: String
    get() = name.lowercase()

@Composable
private fun SignInProvider.label(): String = when (this) {
    SignInProvider.Google -> stringResource(R.string.sign_in_google_name)
    SignInProvider.Apple -> stringResource(R.string.sign_in_apple_name)
    SignInProvider.Discord -> stringResource(R.string.sign_in_discord_name)
}

/**
 * 계정(시안 ㉗-c): 핸들(누르면 바꾸기 시트 ㉗-c2) → 연결된 로그인 → 계정 삭제 · 가입일(프로필을 만든 날).
 * 패스키는 서버 결정으로 없다. 프로필이 없으면 핸들과 가입일 없이 연결된 로그인과 계정 삭제만 보인다.
 * 연결은 로그인과 같은 증표 받기를 쓰고(features/auth), 연결이 하나뿐이면 해제를 두지 않는다. 설정 값이 없거나 서버가 꺼 둔
 * 제공자는 연결 줄도 숨긴다([linkable]). 탈퇴는 확인을 받은 뒤 부르고 성공하면 로그아웃되어 이 화면이 닫힌다
 */
@Composable
fun AccountSettingsScreen(
    profile: MyProfileState,
    identities: IdentitiesState,
    linkable: List<SignInProvider>,
    link: LinkUiState,
    profiles: ProfileApi,
    onBack: () -> Unit,
    onRetryProfile: () -> Unit,
    onRetryIdentities: () -> Unit,
    onProfileChanged: (MyProfile) -> Unit,
    onLink: (SignInProvider, Activity) -> Unit,
    onLinkErrorShown: () -> Unit,
    onUnlink: suspend (String) -> Unit,
    onRefreshIdentities: suspend () -> Unit,
    onDelete: suspend () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current
    var changingHandle by rememberSaveable { mutableStateOf(false) }
    var unlinking by rememberSaveable { mutableStateOf<SignInProvider?>(null) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Notice?>(null) }
    val busy = working || link.busy != null

    val tryLater = stringResource(R.string.account_try_later)
    val unlinkFailed = stringResource(R.string.account_unlink_failed)
    val unlinkLast = stringResource(R.string.account_unlink_last)
    val deleteFailed = stringResource(R.string.account_delete_failed)

    // 연결 흐름이 끝난 실패를 알림창으로 옮긴다
    val linkTitle = stringResource(R.string.account_link_failed)
    val linkMessage = when (val e = link.error) {
        null -> null
        is LinkError.Server -> e.detail
        LinkError.Unavailable -> stringResource(R.string.account_link_unavailable)
        LinkError.NoBrowser -> stringResource(R.string.account_link_no_browser)
        LinkError.Generic -> stringResource(R.string.account_link_failed_retry)
    }
    val shown = notice ?: linkMessage?.let { Notice(linkTitle, it) }

    SettingsPage(
        title = stringResource(R.string.account_title),
        onBack = onBack,
        modifier = modifier,
        busy = busy,
    ) {
        HandleSection(profile, enabled = !busy, onRetryProfile) { changingHandle = true }

        DearbyGroupHeader(stringResource(R.string.account_logins))
        DearbyGroup {
            when (identities) {
                IdentitiesState.Loading -> Box(
                    Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }

                IdentitiesState.Failed -> SettingsActionRow(
                    stringResource(R.string.account_logins_load_failed),
                    onClick = onRetryIdentities,
                )

                is IdentitiesState.Loaded -> LoginRows(
                    items = identities.items,
                    linkable = linkable,
                    enabled = !busy,
                    onLink = { provider -> activity?.let { onLink(provider, it) } },
                    onUnlink = { unlinking = it },
                )
            }
        }

        Column(Modifier.padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DearbyGroup {
                SettingsActionRow(
                    stringResource(R.string.account_delete),
                    onClick = { confirmingDelete = true },
                    destructive = true,
                    enabled = !busy,
                )
            }
            val joined = (profile as? MyProfileState.Loaded)?.profile?.joinedAt
                ?.let(::joinedDayLabel)
            if (joined != null) {
                Text(
                    stringResource(R.string.account_joined, joined),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }

    if (changingHandle && profile is MyProfileState.Loaded) {
        ChangeHandleSheet(
            current = profile.profile.handle,
            profiles = profiles,
            onChanged = onProfileChanged,
            onDismiss = { changingHandle = false },
        )
    }

    unlinking?.let { provider ->
        val name = provider.label()
        AlertDialog(
            onDismissRequest = { unlinking = null },
            title = { Text(stringResource(R.string.account_unlink_of_title, name)) },
            text = { Text(stringResource(R.string.account_unlink_message, name)) },
            confirmButton = {
                TextButton(onClick = {
                    unlinking = null
                    scope.launch {
                        working = true
                        try {
                            onUnlink(provider.serverName)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: ApiException) {
                            // 낡은 목록이 원인일 수 있다(마지막 수단 409 · 이미 끊김 404). 다시 받아 맞춘다
                            onRefreshIdentities()
                            when {
                                e.status == 409 && e.code == "LAST_SIGN_IN_METHOD" ->
                                    notice = Notice(unlinkFailed, unlinkLast)

                                e.status == 404 -> Unit

                                else -> notice = Notice(unlinkFailed, e.detail ?: tryLater)
                            }
                        } catch (_: Exception) {
                            notice = Notice(unlinkFailed, tryLater)
                        } finally {
                            working = false
                        }
                    }
                }) { Text(stringResource(R.string.account_login_unlink)) }
            },
            dismissButton = {
                TextButton(onClick = { unlinking = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (confirmingDelete) {
        val note = if (profile is MyProfileState.Loaded) {
            "\n" + stringResource(R.string.account_delete_handle_note)
        } else {
            ""
        }
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.account_delete)) },
            text = { Text(stringResource(R.string.account_delete_message) + note) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDelete = false
                    scope.launch {
                        working = true
                        try {
                            // 성공하면 로그아웃되어 이 화면이 닫힌다
                            onDelete()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: ApiException) {
                            notice = Notice(deleteFailed, e.detail ?: tryLater)
                        } catch (_: Exception) {
                            notice = Notice(deleteFailed, tryLater)
                        } finally {
                            working = false
                        }
                    }
                }) {
                    Text(
                        stringResource(R.string.account_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    shown?.let {
        AlertDialog(
            onDismissRequest = {
                notice = null
                onLinkErrorShown()
            },
            title = { Text(it.title) },
            text = { Text(it.message) },
            confirmButton = {
                TextButton(onClick = {
                    notice = null
                    onLinkErrorShown()
                }) { Text(stringResource(R.string.confirm)) }
            },
        )
    }
}

// 프로필을 불러온 뒤에만 핸들 줄이 있다. 불러오지 못했으면 다시 불러오기, 아직 없거나 묻는 중이면 아무것도 없다
@Composable
private fun HandleSection(
    profile: MyProfileState,
    enabled: Boolean,
    onRetry: () -> Unit,
    onChange: () -> Unit,
) {
    when (profile) {
        is MyProfileState.Loaded -> DearbyGroup {
            SettingsRow(
                title = stringResource(R.string.account_handle),
                icon = Icons.Outlined.Person,
                value = "@${profile.profile.handle}",
                end = RowEnd.Chevron,
                enabled = enabled,
                onClick = onChange,
            )
        }

        MyProfileState.Failed -> DearbyGroup {
            SettingsActionRow(
                stringResource(R.string.account_profile_load_failed),
                onClick = onRetry,
            )
        }

        MyProfileState.Loading, MyProfileState.Missing -> Unit
    }
}

@Composable
private fun LoginRows(
    items: List<Identity>,
    linkable: List<SignInProvider>,
    enabled: Boolean,
    onLink: (SignInProvider) -> Unit,
    onUnlink: (SignInProvider) -> Unit,
) {
    val rows = SignInProvider.entries.mapNotNull { provider ->
        val linked = items.firstOrNull { it.provider == provider.serverName }
        when {
            linked != null -> provider to linked
            provider in linkable -> provider to null
            else -> null
        }
    }
    rows.forEachIndexed { index, (provider, linked) ->
        if (index > 0) DearbyGroupDivider()
        val name = provider.label()
        if (linked != null) {
            val connected = stringResource(R.string.account_login_linked)
            val detail = listOfNotNull(linked.email ?: linked.displayName, connected)
                .joinToString(" · ")
            ListItem(
                headlineContent = { Text(name, style = MaterialTheme.typography.bodyLarge) },
                supportingContent = { Text(detail, style = MaterialTheme.typography.bodyMedium) },
                leadingContent = {
                    Icon(
                        Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                trailingContent = if (items.size > 1) {
                    {
                        val label = stringResource(R.string.account_login_unlink_of, name)
                        TextButton(
                            onClick = { onUnlink(provider) },
                            enabled = enabled,
                            modifier = Modifier.semantics { contentDescription = label },
                        ) {
                            Text(
                                stringResource(R.string.account_login_unlink),
                                modifier = Modifier.clearAndSetSemantics {},
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                } else {
                    null
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        } else {
            ListItem(
                headlineContent = { Text(name, style = MaterialTheme.typography.bodyLarge) },
                modifier = Modifier.clickableRow(enabled) { onLink(provider) },
                leadingContent = {
                    Icon(
                        Icons.Outlined.AddCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                trailingContent = {
                    Text(
                        stringResource(R.string.account_login_link),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
}
