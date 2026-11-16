package io.wid.dearby.entities.card.ui

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.wid.dearby.R
import io.wid.dearby.entities.card.Card
import io.wid.dearby.shared.ui.DearbyChoice
import io.wid.dearby.shared.ui.DearbyChoiceSheet

/**
 * 건넬 명함 고르기: 내 명함 목록(이름 · 기본 명함 · 항목 수)과 맨 아래 "내 명함 관리". 내 QR의 건넬 명함과 받은 명함 상세의
 * 줄 명함이 함께 쓴다([title] · [description]만 다르다)
 */
@Composable
fun CardPickerSheet(
    cards: List<Card>,
    selectedId: String?,
    title: String,
    description: String,
    onSelect: (Card) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val default = stringResource(R.string.cards_default_card)
    DearbyChoiceSheet(
        title = title,
        choices = cards.map { card ->
            val count = stringResource(R.string.cards_item_count, card.items.size)
            DearbyChoice(card.id, card.name, if (card.isDefault) "$default · $count" else count)
        },
        selected = selectedId,
        onSelect = { id -> cards.find { it.id == id }?.let(onSelect) },
        onDismiss = onDismiss,
        description = description,
        footer = { ManageRow(onManage) },
    )
}

// 고르기 시트 맨 아래의 "내 명함 관리" 줄
@Composable
private fun ManageRow(onClick: () -> Unit) {
    ListItem(
        headlineContent = {
            Text(stringResource(R.string.cards_manage), color = MaterialTheme.colorScheme.primary)
        },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        leadingContent = {
            Icon(
                Icons.Outlined.Style,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
