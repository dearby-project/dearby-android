package io.wid.dearby.views.mycards

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.card.CARD_LIMIT
import io.wid.dearby.entities.card.Card
import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.shared.ui.DearbyAddRow
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.widgets.loadstate.DetailStatus

/**
 * 내 명함 관리(계약 "명함"): 명함 목록(5장까지, 기본 명함이 맨 앞)과 추가. 줄을 누르면 그 명함의 이름 · 담을 항목 · 기본 여부를 고친다.
 * 명함의 이름과 장수는 본인만 본다. 모양은 설정 화면의 줄 묶음과 같다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyCardsScreen(
    cards: CardApi,
    onBack: () -> Unit,
    onOpenCard: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = viewModel { MyCardsViewModel(cards) }
    val state by model.cards.collectAsState()
    // 고치고 돌아올 때마다 다시 받는다
    LifecycleResumeEffect(model) {
        model.load()
        onPauseOrDispose {}
    }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.cards_manage)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        DetailStatus(
            state = state,
            notFound = R.string.my_cards_load_failed,
            failed = R.string.my_cards_load_failed,
            onRetry = model::load,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) { list ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = DearbySpacing.gutter, vertical = 8.dp),
            ) {
                DearbyGroup {
                    list.forEach { card ->
                        CardRow(card) { onOpenCard(card.id) }
                        DearbyGroupDivider()
                    }
                    DearbyAddRow(
                        title = stringResource(R.string.my_cards_add),
                        enabled = list.size < CARD_LIMIT,
                        onClick = { onOpenCard(null) },
                    )
                }
                Text(
                    stringResource(
                        if (list.size < CARD_LIMIT) {
                            R.string.my_cards_hint
                        } else {
                            R.string.my_cards_limit
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        horizontal = DearbySpacing.rowInset,
                    ).padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun CardRow(card: Card, onClick: () -> Unit) {
    ListItem(
        headlineContent = {
            Text(
                card.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        supportingContent = { Text(stringResource(R.string.cards_item_count, card.items.size)) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (card.isDefault) {
                    Text(
                        stringResource(R.string.cards_pick_default),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
