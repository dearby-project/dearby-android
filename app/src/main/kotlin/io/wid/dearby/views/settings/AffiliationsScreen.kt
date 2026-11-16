package io.wid.dearby.views.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.affiliation.Affiliation
import io.wid.dearby.entities.affiliation.ClubRequest
import io.wid.dearby.entities.affiliation.MyAffiliations
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.organization.subtitle
import io.wid.dearby.features.affiliation.AffiliationFailure
import io.wid.dearby.features.affiliation.AffiliationFlow
import io.wid.dearby.shared.lib.DetailState
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyAddRow
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.rememberNow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * 설정 › 소속(계약 02 "조직"의 "소속" · "동아리", 서버 affiliation.md): 인증한 소속(기한 · 기한 지남과 다시 인증 · 지우기 · 소속 추가),
 * 메일을 보낸 뒤의 안내(다시 보내기 60초 · 그만두기), 동아리(참가 기록으로 생긴 소속), 동아리 등록 요청과 내 요청의 상태.
 * 서버(503)나 이 빌드가 인증을 받지 않으면 "지금은 소속 인증을 할 수 없어요"를 보이고 추가를 막는다. 줄을 누르면 그 조직 화면
 */
@Composable
fun AffiliationsScreen(
    model: AffiliationsViewModel,
    organizations: OrganizationApi,
    onOpenOrganization: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by model.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    // 알림은 화면 범위에서 띄운다(상태를 비우면 LaunchedEffect가 다시 시작돼 띄우던 것이 취소되므로)
    val scope = rememberCoroutineScope()
    val show: (String) -> Unit = { text ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }
    val now by rememberNow()
    val today = seoulToday(now)
    var adding by rememberSaveable { mutableStateOf(false) }
    var reverify by remember { mutableStateOf<Organization?>(null) }
    var requesting by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Affiliation?>(null) }
    val flow = state.flow
    val disabled = !model.available ||
        (flow is AffiliationFlow.Failed && flow.failure == AffiliationFailure.Disabled)

    val removed = stringResource(R.string.affiliation_removed)
    val removeFailed = stringResource(R.string.affiliation_remove_failed)
    val requested = stringResource(R.string.club_request_sent)
    LaunchedEffect(state.notice) {
        val text = when (state.notice) {
            AffiliationNotice.Removed -> removed
            AffiliationNotice.RemoveFailed -> removeFailed
            AffiliationNotice.Requested -> requested
            null -> return@LaunchedEffect
        }
        show(text)
        model.noticeShown()
    }
    val doneText = (flow as? AffiliationFlow.Done)?.affiliation?.organization?.name?.let {
        stringResource(R.string.affiliation_done, it)
    }
    val failedText = (flow as? AffiliationFlow.Failed)?.failure?.let { failureText(it) }
    LaunchedEffect(flow) {
        // 연결 실패는 대화상자로 다시 시도를 묻는다
        if (flow is AffiliationFlow.Failed && flow.failure == AffiliationFailure.Network) {
            return@LaunchedEffect
        }
        val text = doneText ?: failedText ?: return@LaunchedEffect
        show(text)
        model.flowShown()
    }

    SettingsPage(
        title = stringResource(R.string.affiliation_title),
        onBack = onBack,
        modifier = modifier,
        snackbar = snackbar,
    ) {
        Text(
            stringResource(R.string.affiliation_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
        if (disabled) {
            DearbyGroup(Modifier.padding(top = 8.dp)) {
                Text(
                    stringResource(R.string.affiliation_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        when (flow) {
            is AffiliationFlow.Sent -> SentCard(
                flow,
                onResend = {
                    model.start(
                        flow.pending.organizationId,
                        flow.pending.organizationName,
                        flow.pending.email,
                    )
                },
                onCancel = model::cancel,
            )

            AffiliationFlow.Completing, AffiliationFlow.Sending -> DearbyGroup(
                Modifier.padding(top = 8.dp),
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(
                        stringResource(R.string.affiliation_completing),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            else -> Unit
        }

        DearbyGroupHeader(stringResource(R.string.affiliation_verified_header))
        VerifiedGroup(
            state = state.mine,
            busy = state.busy,
            today = today,
            canAdd = !disabled && flow !is AffiliationFlow.Completing,
            onOpen = onOpenOrganization,
            onAdd = {
                reverify = null
                adding = true
            },
            onReverify = { organization ->
                reverify = organization
                adding = true
            },
            onRemove = { removing = it },
            onRetry = model::refresh,
        )

        DearbyGroupHeader(stringResource(R.string.affiliation_clubs_header))
        ClubsGroup(state.mine, onOpenOrganization)

        DearbyGroupHeader(stringResource(R.string.club_requests_header))
        RequestsGroup(state.requests, onOpenOrganization, onAdd = { requesting = true })
        Text(
            stringResource(R.string.club_request_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
        Text(
            stringResource(R.string.affiliation_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
    }

    if (adding) {
        AddAffiliationSheet(
            organizations = organizations,
            initial = reverify,
            onSend = { organization, email ->
                model.start(organization.id, organization.name, email)
            },
            onDismiss = { adding = false },
        )
    }
    if (requesting) {
        ClubRequestSheet(
            organizations = organizations,
            onSend = model::requestClub,
            onDismiss = { requesting = false },
        )
    }
    removing?.let { target ->
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.affiliation_remove_title)) },
            text = {
                Text(stringResource(R.string.affiliation_remove_message, target.organization.name))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        removing = null
                        model.remove(target.id)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) { Text(stringResource(R.string.affiliation_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    // 이 기기에서 보낸 기록이 없는 링크(웹에서 보낸 메일): 메일을 받은 주소를 받아 링크의 조직으로 잇는다
    if (flow is AffiliationFlow.NeedEmail) {
        var email by rememberSaveable(flow.link) { mutableStateOf("") }
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = model::cancel,
            title = { Text(stringResource(R.string.affiliation_need_email_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.affiliation_need_email_message))
                    DearbyTextField(
                        value = email,
                        onValueChange = { email = it.take(254) },
                        label = { Text(stringResource(R.string.affiliation_email_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { model.completeWithEmail(email) },
                    enabled = email.contains('@'),
                ) { Text(stringResource(R.string.affiliation_need_email_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = model::cancel) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    if (flow is AffiliationFlow.Failed && flow.failure == AffiliationFailure.Network) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = model::flowShown,
            text = { Text(stringResource(R.string.affiliation_failed_network)) },
            confirmButton = {
                TextButton(onClick = model::retry) {
                    Text(stringResource(R.string.affiliation_retry))
                }
            },
            dismissButton = {
                TextButton(onClick = model::cancel) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun failureText(failure: AffiliationFailure): String = stringResource(
    when (failure) {
        AffiliationFailure.Disabled -> R.string.affiliation_failed_disabled
        AffiliationFailure.DomainMismatch -> R.string.affiliation_failed_domain
        AffiliationFailure.NoDomain -> R.string.affiliation_failed_no_domain
        AffiliationFailure.NotLeaf -> R.string.affiliation_failed_not_leaf
        AffiliationFailure.Club -> R.string.affiliation_failed_club
        AffiliationFailure.LinkExpired -> R.string.affiliation_failed_expired
        AffiliationFailure.WrongDevice -> R.string.affiliation_failed_device
        AffiliationFailure.RateLimited -> R.string.affiliation_failed_rate
        AffiliationFailure.InvalidEmail -> R.string.affiliation_failed_email
        AffiliationFailure.Network -> R.string.affiliation_failed_network
        AffiliationFailure.Unknown -> R.string.affiliation_failed_unknown
    },
)

// 메일을 보낸 뒤: 주소와 조직, 다시 보내기(보낸 뒤 60초는 막는다) · 그만두기
@Composable
private fun SentCard(flow: AffiliationFlow.Sent, onResend: () -> Unit, onCancel: () -> Unit) {
    val pending = flow.pending
    var remaining by remember(pending.sentAt) { mutableStateOf(0L) }
    LaunchedEffect(pending.sentAt) {
        while (true) {
            remaining = (RESEND_SECONDS - (Instant.now().epochSecond - pending.sentAt))
                .coerceAtLeast(0)
            if (remaining == 0L) break
            delay(1_000)
        }
    }
    DearbyGroup(Modifier.padding(top = 8.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.affiliation_sent_title, pending.email),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.affiliation_sent_body, pending.organizationName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DearbyMintButton(onClick = onResend, enabled = remaining == 0L) {
                    Text(
                        if (remaining > 0) {
                            stringResource(R.string.affiliation_resend_wait, remaining.toInt())
                        } else {
                            stringResource(R.string.affiliation_resend)
                        },
                    )
                }
                TextButton(onClick = onCancel) {
                    Text(stringResource(R.string.affiliation_cancel))
                }
            }
        }
    }
}

@Composable
private fun VerifiedGroup(
    state: DetailState<MyAffiliations>,
    busy: Set<String>,
    today: java.time.LocalDate,
    canAdd: Boolean,
    onOpen: (String) -> Unit,
    onAdd: () -> Unit,
    onReverify: (Organization) -> Unit,
    onRemove: (Affiliation) -> Unit,
    onRetry: () -> Unit,
) {
    DearbyGroup {
        when (state) {
            DetailState.Loading -> LoadingRow()

            is DetailState.Failed, DetailState.NotFound -> SettingsRow(
                title = stringResource(R.string.affiliation_load_failed),
                value = stringResource(R.string.retry),
                onClick = onRetry,
            )

            is DetailState.Loaded -> {
                val items = state.value.verified
                if (items.isEmpty()) {
                    PlainLine(stringResource(R.string.affiliation_empty))
                }
                items.forEach { affiliation ->
                    AffiliationRow(
                        affiliation = affiliation,
                        today = today,
                        busy = affiliation.id in busy,
                        canReverify = canAdd,
                        onOpen = { onOpen(affiliation.organization.id) },
                        onReverify = { onReverify(affiliation.organization) },
                        onRemove = { onRemove(affiliation) },
                    )
                    DearbyGroupDivider()
                }
                DearbyAddRow(
                    title = stringResource(R.string.affiliation_add),
                    enabled = canAdd,
                    onClick = onAdd,
                )
            }
        }
    }
}

// 소속 한 줄: 조직 이름 · 상위 사슬, `도메인 · 기한까지`(기한이 지났으면 `기한 지남` 배지와 다시 인증), 오른쪽 지우기
@Composable
private fun AffiliationRow(
    affiliation: Affiliation,
    today: java.time.LocalDate,
    busy: Boolean,
    canReverify: Boolean,
    onOpen: () -> Unit,
    onReverify: () -> Unit,
    onRemove: () -> Unit,
) {
    val until = affiliation.expiresInstant?.atZone(SeoulZone)?.toLocalDate()
        ?.parenthesizedText(today)
    ListItem(
        headlineContent = {
            Text(affiliation.organization.name, style = MaterialTheme.typography.bodyLarge)
        },
        overlineContent = affiliation.organization.subtitle()?.let { { Text(it) } },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    when {
                        affiliation.expired -> stringResource(
                            R.string.affiliation_expired_line,
                            affiliation.emailDomain,
                        )

                        until != null -> stringResource(
                            R.string.affiliation_until,
                            affiliation.emailDomain,
                            until,
                        )

                        else -> affiliation.emailDomain
                    },
                )
                if (affiliation.expired) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DearbyBadge(
                            stringResource(R.string.affiliation_expired),
                            kind = DearbyBadgeKind.Destructive,
                        )
                        DearbyMintButton(onClick = onReverify, enabled = canReverify) {
                            Text(stringResource(R.string.affiliation_reverify))
                        }
                    }
                }
            }
        },
        trailingContent = {
            IconButton(onClick = onRemove, enabled = !busy) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.affiliation_remove),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        modifier = Modifier.clickableRow(enabled = true, onClick = onOpen),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

// 동아리: 참가 기록으로 생긴 소속(본인 기록이면 `본인이 기록함`)
@Composable
private fun ClubsGroup(state: DetailState<MyAffiliations>, onOpen: (String) -> Unit) {
    val clubs = (state as? DetailState.Loaded)?.value?.clubs ?: return
    DearbyGroup {
        if (clubs.isEmpty()) PlainLine(stringResource(R.string.affiliation_clubs_empty))
        clubs.forEachIndexed { index, club ->
            if (index > 0) DearbyGroupDivider()
            ListItem(
                headlineContent = { Text(club.organization.name) },
                supportingContent = {
                    Text(
                        listOfNotNull(
                            club.activity.name,
                            if (club.selfRecorded) {
                                stringResource(R.string.affiliation_self_recorded)
                            } else {
                                null
                            },
                        ).joinToString(" · "),
                    )
                },
                modifier = Modifier.clickableRow(enabled = true) { onOpen(club.organization.id) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
}

// 동아리 등록 요청: 내 요청마다 이름과 상태(확인 중 · 등록됨 · 등록하지 않음과 까닭), 맨 아래 요청하기
@Composable
private fun RequestsGroup(
    state: DetailState<List<ClubRequest>>,
    onOpen: (String) -> Unit,
    onAdd: () -> Unit,
) {
    DearbyGroup {
        (state as? DetailState.Loaded)?.value.orEmpty().forEach { request ->
            val organizationId = request.organizationId?.takeIf { request.approved }
            ListItem(
                headlineContent = { Text(request.name) },
                supportingContent = request.reason?.takeIf {
                    request.rejected
                }?.let { { Text(it) } },
                trailingContent = {
                    DearbyBadge(
                        stringResource(
                            when {
                                request.approved -> R.string.club_request_approved
                                request.rejected -> R.string.club_request_rejected
                                else -> R.string.club_request_pending
                            },
                        ),
                        kind = if (request.approved) {
                            DearbyBadgeKind.Mint
                        } else {
                            DearbyBadgeKind.Outline
                        },
                    )
                },
                modifier = if (organizationId != null) {
                    Modifier.clickableRow(enabled = true) { onOpen(organizationId) }
                } else {
                    Modifier
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
            DearbyGroupDivider()
        }
        DearbyAddRow(
            title = stringResource(R.string.club_request_add),
            enabled = true,
            onClick = onAdd,
        )
    }
}

@Composable
private fun PlainLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp),
    )
}

@Composable
private fun LoadingRow() {
    val label = stringResource(R.string.loading)
    Row(
        Modifier.fillMaxWidth().padding(16.dp).semantics { contentDescription = label },
        horizontalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
    }
}

private const val RESEND_SECONDS = 60L
