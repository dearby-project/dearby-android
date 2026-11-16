package io.wid.dearby.views.activity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.assignment.Assignment
import io.wid.dearby.entities.assignment.AssignmentLabels
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.lib.openExternal
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.lib.webUrlOrNull
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyButtonSize
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.dearbySheetOutline
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime

private const val MAX_LINKS = 3
private const val MAX_MEMO = 500

/**
 * 과제 하나(시안 Assignment, 계약 02 "과제", iOS `AssignmentSheet`와 같은 구성 · 문구): 챕터 · 제목 · 남은 날 · 상태 → 마감 · 기간 →
 * 할 일 → 내는 방법 → 내가 낸 것 → 내기. 링크는 3개까지(https), 메모는 500자. 마감 전에는 몇 번이든 다시 내고 거둘 수 있다.
 * 마감이 지났고 늦은 제출을 받지 않으면 내기 칸이 없다. 409 `ASSIGNMENT_CLOSED` · `ASSIGNMENT_NOT_OPEN`은 아래에 알린다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssignmentSheet(
    assignment: Assignment,
    chapterName: String?,
    sending: Boolean,
    today: LocalDate,
    now: Instant,
    onSend: suspend (links: List<String>, memo: String?, withdraw: Boolean) -> Int?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val links = remember(assignment.id) {
        mutableStateListOf<String>().apply {
            addAll(assignment.submission?.links.orEmpty().ifEmpty { listOf("") })
        }
    }
    var memo by remember(assignment.id) { mutableStateOf(assignment.submission?.memo.orEmpty()) }
    var message by remember { mutableStateOf<Int?>(null) }
    var confirmWithdraw by remember { mutableStateOf(false) }
    val cleaned = links.map { it.trim() }.filter { it.isNotEmpty() }
    val invalidLink = cleaned.any {
        !it.lowercase().startsWith("https://") ||
            webUrlOrNull(it) == null
    }
    val canSend =
        (cleaned.isNotEmpty() || memo.isNotBlank()) && !invalidLink && memo.length <= MAX_MEMO &&
            !sending
    val open = assignment.canSubmit(now)

    fun close() {
        scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
    }

    fun send(withdraw: Boolean) {
        message = null
        scope.launch {
            val failure = onSend(cleaned, memo.trim().ifEmpty { null }, withdraw)
            if (failure == null) close() else message = failure
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        modifier = dearbySheetOutline(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = DearbySpacing.gutter).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.semantics(mergeDescendants = true) {
                },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                chapterName?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    assignment.title,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssignmentLabels.dday(assignment, now)?.let { DearbyBadge(it) }
                    AssignmentLabels.statusText(assignment.status)?.let {
                        DearbyBadge(
                            it,
                            kind = assignment.badgeKind,
                        )
                    }
                }
            }
            Labeled(
                stringResource(R.string.assignment_due),
                AssignmentLabels.dueText(assignment, today),
            )
            assignment.opensAt?.let { opens ->
                Labeled(
                    stringResource(R.string.assignment_period),
                    "${opens.date.parenthesizedText(
                        today,
                    )} ~ ${assignment.dueAt.date.parenthesizedText(today)}",
                )
            }
            ActivityLabels.nonEmpty(assignment.description)?.let {
                Section(stringResource(R.string.assignment_todo)) {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }
            ActivityLabels.nonEmpty(assignment.howToSubmit)?.let {
                Section(stringResource(R.string.assignment_how)) {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                    Note(
                        stringResource(
                            resubmitNote(assignment.acceptLate),
                        ),
                    )
                }
            }
            assignment.submission?.let { submission ->
                val openLink = stringResource(R.string.assignment_open_link)
                Section(stringResource(R.string.assignment_mine)) {
                    submission.links.forEach { link ->
                        webUrlOrNull(link)?.let { url ->
                            Text(
                                link,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable(onClickLabel = openLink) {
                                        context.openExternal(url)
                                    }
                                    .padding(vertical = 12.dp),
                            )
                        }
                    }
                    ActivityLabels.nonEmpty(submission.memo)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                    }
                    val at = submission.submittedAt?.let {
                        runCatching {
                            OffsetDateTime.parse(it).atZoneSameInstant(SeoulZone)
                        }.getOrNull()
                    }
                    if (at != null) {
                        val whenText = "${at.toLocalDate().parenthesizedText(
                            today,
                        )} ${at.toLocalTime().clockText()}"
                        Note(
                            stringResource(R.string.assignment_submitted_at, whenText) +
                                if (submission.late) {
                                    stringResource(
                                        R.string.assignment_late_suffix,
                                    )
                                } else {
                                    ""
                                },
                        )
                    }
                }
            }
            when {
                open -> {
                    Section(
                        stringResource(
                            if (assignment.submission ==
                                null
                            ) {
                                R.string.assignment_submit_links
                            } else {
                                R.string.assignment_resubmit_links
                            },
                        ),
                    ) {
                        links.forEachIndexed { index, value ->
                            DearbyTextField(
                                value = value,
                                onValueChange = { links[index] = it.take(500) },
                                label = {
                                    Text(stringResource(R.string.assignment_link, index + 1))
                                },
                                placeholder = { Text("https://") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (links.size < MAX_LINKS) {
                            TextButton(onClick = { links.add("") }) {
                                Text(stringResource(R.string.assignment_add_link))
                            }
                        }
                        if (invalidLink) {
                            Text(
                                stringResource(R.string.assignment_https_only),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Section(stringResource(R.string.assignment_memo)) {
                        DearbyTextField(
                            value = memo,
                            onValueChange = { memo = it.take(MAX_MEMO) },
                            label = { Text(stringResource(R.string.assignment_memo)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Note("${memo.length}/$MAX_MEMO")
                    }
                    DearbyButton(
                        onClick = { send(withdraw = false) },
                        enabled = canSend,
                        size = DearbyButtonSize.Large,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(
                                if (assignment.submission ==
                                    null
                                ) {
                                    R.string.assignment_submit
                                } else {
                                    R.string.assignment_resubmit_action
                                },
                            ),
                        )
                    }
                    if (assignment.submission != null) {
                        TextButton(
                            onClick = { confirmWithdraw = true },
                            enabled = !sending,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                stringResource(R.string.assignment_withdraw),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                assignment.notOpenYet(now) -> Note(stringResource(R.string.assignment_not_open))

                else -> Note(stringResource(R.string.assignment_closed))
            }
            message?.let {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(Modifier.padding(bottom = 16.dp)) {}
        }
    }

    if (confirmWithdraw) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { confirmWithdraw = false },
            title = { Text(stringResource(R.string.assignment_withdraw_title)) },
            text = { Text(stringResource(R.string.assignment_withdraw_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmWithdraw = false
                    send(withdraw = true)
                }) {
                    Text(
                        stringResource(R.string.assignment_withdraw_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmWithdraw = false
                }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun Labeled(label: String, value: String) {
    Row(
        Modifier.semantics(mergeDescendants = true) {
        },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun resubmitNote(acceptLate: Boolean): Int =
    if (acceptLate) R.string.assignment_resubmit_late else R.string.assignment_resubmit

/** 상태 배지: 냈으면 민트 면, 아니면 선 */
internal val Assignment.badgeKind: DearbyBadgeKind
    get() = if (done) DearbyBadgeKind.Mint else DearbyBadgeKind.Outline
