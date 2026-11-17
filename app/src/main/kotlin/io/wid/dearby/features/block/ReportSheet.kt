package io.wid.dearby.features.block

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.block.REPORT_DETAIL_LIMIT
import io.wid.dearby.entities.block.ReportReason
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.takeCodePoints
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.dearbySheetOutline
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * 신고 시트(웹 docs/flows/cards.md "신고와 차단"과 같은 문구): 사유 하나(사칭 · 스팸 · 부적절한 내용 · 기타), 자세한 내용(500자, 기타면
 * 꼭 적는다), `신고하기`. 보내는 동안은 닫히지 않는다. 실패 문장은 시트 안에 둔다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReportSheet(prompt: BlockPrompt, person: Person) {
    var reason by rememberSaveable { mutableStateOf<ReportReason?>(null) }
    var detail by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val sending by rememberUpdatedState(prompt.sendingReport)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target -> !(target == SheetValue.Hidden && sending) },
    )
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { prompt.reporting = null }
    }
    val canSend = reason != null && !prompt.sendingReport &&
        (reason != ReportReason.OTHER || detail.isNotBlank())

    ModalBottomSheet(
        onDismissRequest = { prompt.reporting = null },
        sheetState = sheetState,
        modifier = dearbySheetOutline(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = DearbySpacing.gutter, end = DearbySpacing.gutter, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.report_action),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                if (prompt.reportingInvitation != null) {
                    stringResource(R.string.report_invitation_description, person.name)
                } else {
                    stringResource(R.string.report_description, person.handle)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(Modifier.selectableGroup()) {
                ReportReason.entries.forEach { option ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(
                                selected = reason == option,
                                enabled = !prompt.sendingReport,
                                role = Role.RadioButton,
                                onClick = { reason = option },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(
                            selected = reason == option,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(
                                selectedColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                        Text(
                            stringResource(reasonText(option)),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
            DearbyTextField(
                value = detail,
                onValueChange = { detail = it.takeCodePoints(REPORT_DETAIL_LIMIT) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                enabled = !prompt.sendingReport,
                label = {
                    Text(
                        stringResource(
                            if (reason == ReportReason.OTHER) {
                                R.string.report_detail_required
                            } else {
                                R.string.report_detail
                            },
                        ),
                    )
                },
            )
            prompt.reportError?.let {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DearbyButton(
                    onClick = { reason?.let { prompt.sendReport(it, detail) } },
                    enabled = canSend,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (prompt.sendingReport) {
                        CircularProgressIndicator(
                            Modifier.height(20.dp),
                            color = OnTealFill,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            stringResource(R.string.report_action),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                TextButton(
                    onClick = close,
                    enabled = !prompt.sendingReport,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.cancel)) }
            }
        }
    }
}

@StringRes
private fun reasonText(reason: ReportReason): Int = when (reason) {
    ReportReason.IMPERSONATION -> R.string.report_reason_impersonation
    ReportReason.SPAM -> R.string.report_reason_spam
    ReportReason.INAPPROPRIATE -> R.string.report_reason_inappropriate
    ReportReason.OTHER -> R.string.report_reason_other
}

@StringRes
internal fun reportFailureText(error: Exception, invitation: Boolean = false): Int = when {
    error is IOException -> R.string.failure_network

    error is ApiException && error.code == "REPORT_ALREADY_PENDING" ->
        if (invitation) R.string.report_invitation_pending else R.string.report_pending

    error is ApiException && invitation && error.status == 404 -> R.string.report_invitation_gone

    error is ApiException && error.code == "PROFILE_NOT_FOUND" -> R.string.report_not_found

    else -> R.string.report_failed
}
