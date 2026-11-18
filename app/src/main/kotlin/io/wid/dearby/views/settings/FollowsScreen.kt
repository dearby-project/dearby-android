package io.wid.dearby.views.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.follow.FollowStore
import io.wid.dearby.entities.follow.FollowedOrganization
import io.wid.dearby.entities.follow.FollowedProgram
import io.wid.dearby.entities.follow.FollowsState
import io.wid.dearby.entities.organization.subtitle
import io.wid.dearby.entities.organization.ui.OrganizationThumbnail
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import kotlinx.coroutines.launch

/**
 * 설정 › 팔로우한 곳(서버 follow.md `GET /v1/follows/me`, 계약 "팔로우"): `조직`과 `시리즈` 두 묶음, 각각 팔로우한 최근 순.
 * 줄을 누르면 그 조직 · 시리즈 화면이고 줄 오른쪽 `취소`는 묻지 않고 바로 팔로우를 취소해 목록에서 뺀다(실패하면 되돌리고 알린다).
 * 다른 기기에서 바꿨을 수 있어 들어올 때마다 다시 받는다(받은 목록은 그동안 그대로 보인다)
 */
@Composable
fun FollowsScreen(
    store: FollowStore,
    onOpenOrganization: (String) -> Unit,
    onOpenProgram: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by store.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val cancelFailed = stringResource(R.string.unfollow_failed)
    val cancelled = stringResource(R.string.unfollow_done)
    val undoLabel = stringResource(R.string.undo)

    // 취소하면 "되돌리기"가 있는 스낵바를 띄운다(눌러서 되돌리면 다시 팔로우하고 목록을 새로 받는다)
    fun cancel(unfollow: suspend () -> Boolean, refollow: suspend () -> Boolean) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (!unfollow()) {
                snackbar.showSnackbar(cancelFailed)
                return@launch
            }
            val result = snackbar.showSnackbar(
                cancelled,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed && !refollow()) {
                snackbar.showSnackbar(cancelFailed)
            }
        }
    }
    LaunchedEffect(store) { store.load() }

    SettingsPage(
        title = stringResource(R.string.follows_title),
        onBack = onBack,
        modifier = modifier,
        snackbar = snackbar,
    ) {
        Text(
            stringResource(R.string.follows_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
        when (val now = state) {
            FollowsState.Loading -> {
                val label = stringResource(R.string.loading)
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 40.dp)
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }

            FollowsState.Failed -> DearbyEmptyState(
                icon = Icons.Outlined.CloudOff,
                title = stringResource(R.string.follows_load_failed),
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                actionLabel = stringResource(R.string.retry),
                onAction = { scope.launch { store.load() } },
            )

            is FollowsState.Loaded -> {
                val organizations = now.follows.organizations
                val programs = now.follows.programs
                if (organizations.isEmpty() && programs.isEmpty()) {
                    DearbyEmptyState(
                        icon = Icons.Outlined.PersonAdd,
                        title = stringResource(R.string.follows_empty),
                        description = stringResource(R.string.follows_empty_hint),
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                    )
                }
                if (organizations.isNotEmpty()) {
                    DearbyGroupHeader(stringResource(R.string.follows_organizations))
                    DearbyGroup {
                        organizations.forEachIndexed { index, item ->
                            if (index > 0) DearbyGroupDivider()
                            OrganizationFollowRow(
                                item,
                                onOpen = { onOpenOrganization(item.organization.id) },
                                onCancel = {
                                    cancel(
                                        { store.unfollowOrganization(item.organization.id) },
                                        { store.refollowOrganization(item.organization.id) },
                                    )
                                },
                            )
                        }
                    }
                }
                if (programs.isNotEmpty()) {
                    DearbyGroupHeader(stringResource(R.string.follows_programs))
                    DearbyGroup {
                        programs.forEachIndexed { index, item ->
                            if (index > 0) DearbyGroupDivider()
                            ProgramFollowRow(
                                item,
                                onOpen = { onOpenProgram(item.program.id) },
                                onCancel = {
                                    cancel(
                                        { store.unfollowProgram(item.program.id) },
                                        { store.refollowProgram(item.program.id) },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrganizationFollowRow(
    item: FollowedOrganization,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
) {
    val organization = item.organization
    FollowRow(
        name = organization.name,
        detail = organization.subtitle(),
        thumbnail = { OrganizationThumbnail(organization, 44.dp) },
        onOpen = onOpen,
        onCancel = onCancel,
    )
}

@Composable
private fun ProgramFollowRow(item: FollowedProgram, onOpen: () -> Unit, onCancel: () -> Unit) {
    val program = item.program
    FollowRow(
        name = program.name,
        detail = listOfNotNull(program.hostName, ProgramKind.label(program.kind))
            .joinToString(" · ").takeIf(String::isNotEmpty),
        thumbnail = { ProgramThumbnail(program, 44.dp) },
        onOpen = onOpen,
        onCancel = onCancel,
    )
}

@Composable
private fun FollowRow(
    name: String,
    detail: String?,
    thumbnail: @Composable () -> Unit,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
) {
    val cancelLabel = stringResource(R.string.follows_cancel_label, name)
    ListItem(
        headlineContent = {
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = detail?.let {
            {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        leadingContent = thumbnail,
        trailingContent = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.semantics { contentDescription = cancelLabel },
            ) { Text(stringResource(R.string.follows_cancel)) }
        },
        modifier = Modifier.clickableRow(enabled = true, onClick = onOpen),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
