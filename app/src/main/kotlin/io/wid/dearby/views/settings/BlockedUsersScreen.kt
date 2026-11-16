package io.wid.dearby.views.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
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
import io.wid.dearby.entities.block.BlockStore
import io.wid.dearby.entities.block.BlockedUser
import io.wid.dearby.entities.block.BlocksState
import io.wid.dearby.entities.profile.ui.Avatar
import io.wid.dearby.features.block.Person
import io.wid.dearby.features.block.rememberBlockPrompt
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import kotlinx.coroutines.launch
import java.time.OffsetDateTime

/**
 * 설정 › 차단한 사람(서버 block.md `GET /v1/blocks/me`): 최근에 차단한 순으로 사진 · 닉네임 · @핸들과 `풀기`. 풀기는 묻지 않고 바로 보내고
 * 목록에서 뺀다. 줄을 누르면 그 사람의 공개 프로필. 위에 차단하면 무엇이 바뀌는지 한 줄로 적는다
 */
@Composable
fun BlockedUsersScreen(
    store: BlockStore,
    onOpenProfile: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by store.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val prompt = rememberBlockPrompt(store, showMessage = { text ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    })
    // 다른 기기에서 바꿨을 수 있어 들어올 때마다 다시 받는다(받은 목록은 그동안 그대로 보인다)
    LaunchedEffect(store) { store.load() }

    SettingsPage(
        title = stringResource(R.string.blocks_title),
        onBack = onBack,
        modifier = modifier,
        snackbar = snackbar,
        busy = prompt.busy != null,
    ) {
        Text(
            stringResource(R.string.blocks_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
        when (val now = state) {
            BlocksState.Loading -> {
                val label = stringResource(R.string.loading)
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 40.dp)
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }

            BlocksState.Failed -> DearbyEmptyState(
                icon = Icons.Outlined.CloudOff,
                title = stringResource(R.string.blocks_load_failed),
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                actionLabel = stringResource(R.string.retry),
                onAction = { scope.launch { store.load() } },
            )

            is BlocksState.Loaded -> if (now.items.isEmpty()) {
                DearbyEmptyState(
                    icon = Icons.Outlined.Block,
                    title = stringResource(R.string.blocks_empty),
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                )
            } else {
                DearbyGroup(Modifier.padding(top = 8.dp)) {
                    now.items.forEachIndexed { index, user ->
                        if (index > 0) DearbyGroupDivider()
                        BlockedRow(
                            user = user,
                            enabled = prompt.busy == null,
                            onOpen = { onOpenProfile(user.handle) },
                            onUnblock = { prompt.unblock(Person(user.handle, user.name)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockedRow(
    user: BlockedUser,
    enabled: Boolean,
    onOpen: () -> Unit,
    onUnblock: () -> Unit,
) {
    val unblockLabel = stringResource(R.string.blocks_unblock_label, user.name)
    ListItem(
        headlineContent = {
            Text(
                user.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            // `@핸들 · 2026년 11월 15일 차단`(서울 날짜, 웹과 같다). 시각을 읽을 수 없으면 핸들만
            val date = user.blockedAt
                ?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
                ?.let { seoulToday(it) }
            Text(
                if (date != null) {
                    stringResource(
                        R.string.blocks_row,
                        user.handle,
                        stringResource(
                            R.string.full_date_label,
                            date.year,
                            date.monthValue,
                            date.dayOfMonth,
                        ),
                    )
                } else {
                    "@${user.handle}"
                },
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = {
            Avatar(
                user.name,
                size = 44.dp,
                textStyle = MaterialTheme.typography.titleMedium,
                imageUrl = user.imageUrl,
            )
        },
        trailingContent = {
            TextButton(
                onClick = onUnblock,
                enabled = enabled,
                modifier = Modifier.semantics { contentDescription = unblockLabel },
            ) { Text(stringResource(R.string.blocks_unblock)) }
        },
        modifier = Modifier.clickableRow(enabled = true, onClick = onOpen),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
