package io.wid.dearby.views.cards

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import io.wid.dearby.R
import io.wid.dearby.entities.card.ui.QrImage
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.ui.Avatar
import io.wid.dearby.features.cardexchange.KeepScreenBright
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.dearbyDialogOutline
import kotlinx.coroutines.delay
import kotlin.math.ceil

private val QrSize = 220.dp

/**
 * 내 QR(시안 Qr): 건넬 명함 칩(눌러서 바꾸기) → QR(누르면 크게) → 닉네임 · 핸들 → 남은 시간과 안내. 아래에 만난 곳(활동)과 바꾸기.
 * 모양은 이 앱의 섹션 카드(DearbyCard)와 줄 묶음(DearbyGroup)을 그대로 쓴다
 */
@Composable
internal fun QrPanel(
    profile: MyProfile,
    state: QrUiState,
    onPickCard: () -> Unit,
    onPickPlace: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var enlarged by rememberSaveable { mutableStateOf(false) }
    val seconds by rememberSecondsLeft(state.deadline)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        DearbyCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth()
                    .padding(horizontal = DearbySpacing.cardInset, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(R.string.cards_qr_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                CardChip(state.card?.name, onPickCard)
                Box(Modifier.size(QrSize), contentAlignment = Alignment.Center) {
                    val text = state.qrText
                    when {
                        state.phase == QrPhase.Ready && text != null -> QrImage(
                            text = text,
                            description = stringResource(R.string.cards_qr_description),
                            modifier = Modifier.fillMaxSize().clickable(
                                onClickLabel = stringResource(R.string.cards_qr_enlarge),
                                role = Role.Button,
                            ) { enlarged = true },
                        )

                        state.phase == QrPhase.Loading -> {
                            val loading = stringResource(R.string.cards_qr_loading)
                            CircularProgressIndicator(
                                Modifier.semantics { contentDescription = loading },
                            )
                        }

                        // 새 코드를 받지 못했다: 까닭 한 줄과 "새로 고침"
                        else -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                stringResource(
                                    if (state.phase == QrPhase.RateLimited) {
                                        R.string.cards_qr_rate_limited
                                    } else {
                                        R.string.cards_qr_failed
                                    },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.semantics {
                                    liveRegion = LiveRegionMode.Polite
                                },
                            )
                            DearbyOutlineButton(onClick = onRefresh) {
                                Text(stringResource(R.string.cards_qr_refresh))
                            }
                        }
                    }
                }
                Text(
                    "${profile.name} · @${profile.handle}",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // 초마다 바뀌는 글이라 화면 읽기에 알리지 않는다(자리가 흔들리지 않게 숫자 폭을 맞춘다)
                    Text(
                        seconds?.let { stringResource(R.string.cards_qr_countdown, it) }.orEmpty(),
                        style = MaterialTheme.typography.bodySmall
                            .copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(R.string.cards_qr_once),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        DearbyGroup {
            ListItem(
                headlineContent = {
                    Text(
                        state.place?.title ?: stringResource(R.string.cards_place_none),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = Modifier.clickable(
                    onClickLabel = stringResource(R.string.cards_place_change),
                    role = Role.Button,
                    onClick = onPickPlace,
                ),
                overlineContent = { Text(stringResource(R.string.cards_place_label)) },
                leadingContent = {
                    Icon(
                        Icons.Outlined.Place,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                trailingContent = {
                    Text(
                        stringResource(R.string.cards_place_change),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
        Text(
            stringResource(R.string.cards_brightness),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    val text = state.qrText
    if (enlarged && text != null) EnlargedQr(text) { enlarged = false }
}

// 건넬 명함 칩(Material 3 AssistChip, 캡슐): 눌러서 바꾼다
@Composable
private fun CardChip(name: String?, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                name?.let { stringResource(R.string.cards_card_chip, it) }
                    ?: stringResource(R.string.cards_pick_title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = Modifier.widthIn(max = 260.dp),
        enabled = name != null,
        trailingIcon = { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null) },
        shape = CircleShape,
        colors = AssistChipDefaults.assistChipColors(
            labelColor = MaterialTheme.colorScheme.onSurface,
            trailingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = AssistChipDefaults.assistChipBorder(
            enabled = true,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

// QR을 화면 가득 크게 보인다(계약 "QR을 누르면 화면 가득 크게"). 대화상자는 창이 따로라 그 창의 밝기도 올린다
@Composable
private fun EnlargedQr(text: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        KeepScreenBright(true, (LocalView.current.parent as? DialogWindowProvider)?.window)
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().systemBarsPadding()) {
                IconButton(onClick = onDismiss, Modifier.align(Alignment.TopStart).padding(8.dp)) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.profile_edit_close),
                    )
                }
                QrImage(
                    text = text,
                    description = stringResource(R.string.cards_qr_large_description),
                    modifier = Modifier.align(Alignment.Center)
                        .padding(DearbySpacing.gutter)
                        .widthIn(max = 480.dp)
                        .clickable(
                            onClickLabel = stringResource(R.string.profile_edit_close),
                            role = Role.Button,
                            onClick = onDismiss,
                        ),
                )
            }
        }
    }
}

/** 이 코드가 끝날 때까지 남은 초. 코드가 없으면 null */
@Composable
private fun rememberSecondsLeft(deadline: Long?): State<Int?> = produceState(null, deadline) {
    if (deadline == null) {
        value = null
        return@produceState
    }
    while (true) {
        val left = deadline - SystemClock.elapsedRealtime()
        value = ceil(left / 1000.0).toInt().coerceAtLeast(0)
        delay(250)
    }
}

/**
 * 내 QR이 찍혀 교환이 이뤄졌다(계약 "○○님과 명함을 교환했어요"): 받은 명함으로 가는 길과, 모르는 사람이면 그 자리에서 거두기.
 * QR은 이미 새 코드로 바뀌어 있다
 */
@Composable
internal fun RedeemedCard(
    redeemed: Redeemed,
    onOpen: (String) -> Unit,
    onRevoke: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    val person = redeemed.person
    DearbyCard(modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(
                start = DearbySpacing.cardInset,
                top = 8.dp,
                end = 8.dp,
                bottom = 12.dp,
            ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (person != null) {
                    Avatar(
                        person.name,
                        size = 40.dp,
                        textStyle = MaterialTheme.typography.titleMedium,
                        imageUrl = person.imageUrl,
                    )
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        person?.let { stringResource(R.string.cards_redeemed, it.name) }
                            ?: stringResource(R.string.cards_redeemed_unknown),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (person != null) {
                        Text(
                            "@${person.handle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.profile_edit_close),
                    )
                }
            }
            val note = when {
                redeemed.revoked -> R.string.cards_redeemed_revoked
                redeemed.revokeFailed -> R.string.cards_redeemed_revoke_failed
                else -> null
            }
            if (note != null) {
                Text(
                    stringResource(note),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (redeemed.revokeFailed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(top = 4.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            // 글자 단추의 글자가 위 사진의 왼쪽 선에 맞게 단추 안쪽 여백만큼 당긴다
            Row(
                Modifier.offset(x = (-12).dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                redeemed.receivedCardId?.let { id ->
                    TextButton(onClick = { onOpen(id) }) {
                        Text(stringResource(R.string.cards_redeemed_open))
                    }
                }
                if (redeemed.givenCardId != null && !redeemed.revoked) {
                    TextButton(onClick = { confirming = true }, enabled = !redeemed.revoking) {
                        Text(
                            stringResource(R.string.cards_redeemed_revoke),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
    if (confirming) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.cards_revoke_title)) },
            text = { Text(stringResource(R.string.cards_revoke_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    onRevoke()
                }) { Text(stringResource(R.string.cards_redeemed_revoke)) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

// 고르기 시트 맨 아래의 "내 명함 관리" 줄
@Composable
internal fun ManageRow(onClick: () -> Unit) {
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
