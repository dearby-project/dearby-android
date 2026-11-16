package io.wid.dearby.views.contacts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.card.ReceivedCard
import io.wid.dearby.entities.card.metLine
import io.wid.dearby.entities.profile.jobHeadline
import io.wid.dearby.entities.profile.ui.Avatar
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.isDearbyDark
import io.wid.dearby.widgets.loadstate.LoadFailureRow
import java.time.Instant

/**
 * 연락처 탭의 받은 명함(연락처함): 최근에 처음 만난 순. 줄마다 사진 · 닉네임, 받은 소속 한 줄(받았을 때만), 만난 날짜와 활동.
 * 내가 그 사람에게 명함을 줬으면(`givenCard`) 오른쪽에 `명함 줌` 배지를 둔다.
 * 받아 둔 목록은 새로 받는 동안과 받지 못했을 때도 그대로 보인다
 */
@Composable
internal fun ReceivedList(
    state: ReceivedUiState,
    now: Instant,
    onOpen: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        state.items.isNotEmpty() -> DearbyGroup(modifier) {
            state.items.forEachIndexed { index, card ->
                if (index > 0) DearbyGroupDivider()
                ReceivedRow(card, now) { onOpen(card.id) }
            }
        }

        state.loading -> Box(
            modifier.fillMaxWidth().padding(vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }

        state.error != null -> LoadFailureRow(
            error = state.error,
            generic = R.string.cards_received_failed,
            onRetry = onRetry,
            modifier = modifier,
        )

        else -> DearbyEmptyState(
            icon = Icons.Outlined.Style,
            title = stringResource(R.string.cards_received_empty),
            modifier = modifier.fillMaxWidth(),
            description = stringResource(R.string.cards_received_empty_sub),
        )
    }
}

@Composable
private fun ReceivedRow(card: ReceivedCard, now: Instant, onClick: () -> Unit) {
    val profile = card.profile
    ListItem(
        headlineContent = {
            Text(
                profile.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        supportingContent = {
            Column {
                profile.jobHeadline()?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // 만난 날짜와 활동은 이 줄의 핵심이라 큰 글자에서도 잘리지 않게 두 줄까지 둔다
                Text(
                    card.metLine(now),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        leadingContent = {
            Avatar(
                profile.name,
                size = 44.dp,
                textStyle = MaterialTheme.typography.titleMedium,
                imageUrl = profile.imageUrl,
            )
        },
        trailingContent = if (card.givenCard != null) {
            { GivenBadge() }
        } else {
            null
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

// 내가 이 사람에게 명함을 줬다: 회색 채움 없이 선만 두른 알약 배지(다크에서는 놓인 면이 비치게 투명)
@Composable
private fun GivenBadge() {
    Surface(
        shape = CircleShape,
        color = if (isDearbyDark()) Color.Transparent else MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            Modifier.padding(start = 6.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp),
            )
            Text(
                stringResource(R.string.cards_received_given),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}
