package io.wid.dearby.features.joinactivity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.ActivityTrack
import io.wid.dearby.entities.activity.ActivityTrackGroup
import io.wid.dearby.entities.activity.JoinMode
import io.wid.dearby.entities.activity.TRACK_MODE_APPLY
import io.wid.dearby.entities.application.ApplicationQuestion
import io.wid.dearby.entities.application.QuestionKind
import io.wid.dearby.entities.team.teamSizeText
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.dearbySheetOutline
import kotlinx.coroutines.launch

/**
 * 신청 시트(웹 docs/flows/hosting.md "지원서 질문 · 지원자"와 같은 문구): "지원할 때 고름" 구분마다 트랙 라디오(정원이 있으면 `정원 30명`,
 * 409 `TRACK_FULL`로 찬 것을 안 트랙은 "정원이 찼어요"로 고를 수 없음) → 지원서 질문(짧은 답 · 긴 답 · 하나 고르기 · 여러 개 고르기 · 링크)
 * → "개설자에게 이름 · 핸들 · 사진(과 답)이 보여요" → 보내기. 보내는 동안은 닫히지 않는다.
 * [ApplicationMode.Tracks]면 트랙만, [ApplicationMode.Answers]면 지원서만 보인다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplicationSheet(
    activity: Activity,
    state: ApplicationUiState,
    onChooseTrack: (groupId: String, trackId: String) -> Unit,
    onText: (ApplicationQuestion, String) -> Unit,
    onChoice: (ApplicationQuestion, String) -> Unit,
    onAsTeam: (Boolean) -> Unit = {},
    onRetryQuestions: () -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val mode = state.mode ?: return
    val scope = rememberCoroutineScope()
    val sending by rememberUpdatedState(state.sending)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target -> !(target == SheetValue.Hidden && sending) },
    )
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }
    val groups = activity.trackGroups.filter {
        it.mode == TRACK_MODE_APPLY && it.tracks.isNotEmpty()
    }
    val questions = state.questions.orEmpty().filter { it.questionKind != null }
    val showTracks = mode != ApplicationMode.Answers && groups.isNotEmpty()
    val showQuestions = mode != ApplicationMode.Tracks
    val instant = activity.joinMode == JoinMode.Instant

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = dearbySheetOutline(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
                .padding(start = DearbySpacing.gutter, end = DearbySpacing.gutter, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(
                    when (mode) {
                        ApplicationMode.Tracks -> R.string.apply_change_tracks

                        ApplicationMode.Answers -> R.string.apply_edit_answers_title

                        ApplicationMode.Apply ->
                            if (questions.isNotEmpty()) {
                                R.string.apply_form_title
                            } else {
                                joinLabel(
                                    instant,
                                )
                            }
                    },
                ),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                activity.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val team = state.team
            if (mode == ApplicationMode.Apply && team != null) {
                TeamChoice(
                    team,
                    asTeam = state.asTeam,
                    enabled = !state.sending,
                    onAsTeam = onAsTeam,
                )
            }
            if (showTracks) {
                groups.forEach { group ->
                    TrackGroupChoices(
                        group = group,
                        selected = state.tracks[group.id],
                        full = state.fullTrackIds,
                        missing = state.showMissing && group.id !in state.tracks,
                        enabled = !state.sending,
                        onChoose = { onChooseTrack(group.id, it) },
                    )
                }
                if (mode == ApplicationMode.Tracks) {
                    Text(
                        stringResource(R.string.apply_tracks_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (showQuestions) {
                when {
                    state.questions == null && state.questionsFailed -> Column {
                        Text(
                            stringResource(R.string.apply_questions_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        TextButton(onClick = onRetryQuestions) {
                            Text(stringResource(R.string.retry))
                        }
                    }

                    state.questions == null -> Row(
                        Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) { CircularProgressIndicator(Modifier.height(24.dp), strokeWidth = 2.dp) }

                    else -> questions.forEach { question ->
                        QuestionField(
                            question = question,
                            draft = state.drafts[question.id] ?: AnswerDraft(),
                            error = state.fieldErrors[question.id],
                            enabled = !state.sending,
                            onText = { onText(question, it) },
                            onChoice = { onChoice(question, it) },
                        )
                    }
                }
            }
            if (mode == ApplicationMode.Apply) {
                Text(
                    stringResource(
                        if (questions.isNotEmpty()) {
                            R.string.apply_visible_answers
                        } else {
                            R.string.apply_visible
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val error = state.error?.let { res ->
                state.errorArg?.let { stringResource(res, it) } ?: stringResource(res)
            } ?: state.errorDetail
            if (error != null) {
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DearbyButton(
                    onClick = onSubmit,
                    enabled = !state.sending && (!showQuestions || state.questions != null) &&
                        !(
                            mode == ApplicationMode.Apply && state.asTeam &&
                                team?.validSize == false
                            ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.sending) {
                        CircularProgressIndicator(
                            Modifier.height(20.dp),
                            color = OnTealFill,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            stringResource(
                                when {
                                    mode != ApplicationMode.Apply -> R.string.apply_save
                                    state.asTeam -> R.string.team_apply
                                    else -> joinLabel(instant)
                                },
                            ),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                TextButton(
                    onClick = close,
                    enabled = !state.sending,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.cancel)) }
            }
        }
    }
}

/** 바로 참여는 "참여하기", 개설자 승인은 "참여 신청"(웹과 같다) */
fun joinLabel(instant: Boolean): Int =
    if (instant) R.string.apply_join_instant else R.string.apply_join_approval

@Composable
private fun TrackGroupChoices(
    group: ActivityTrackGroup<ActivityTrack>,
    selected: String?,
    full: Set<String>,
    missing: Boolean,
    enabled: Boolean,
    onChoose: (String) -> Unit,
) {
    Column {
        Text(
            group.name,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Column(Modifier.selectableGroup()) {
            group.tracks.forEach { track ->
                val isFull = track.full == true || track.id in full
                val note = when {
                    isFull -> stringResource(R.string.apply_track_full_short)

                    track.capacity != null -> stringResource(
                        R.string.apply_track_capacity,
                        track.capacity,
                    )

                    else -> null
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                        selected = selected == track.id,
                        enabled = enabled && !isFull,
                        role = Role.RadioButton,
                        onClick = { onChoose(track.id) },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(
                        selected = selected == track.id,
                        onClick = null,
                        enabled = !isFull,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                    Text(
                        track.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isFull) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f),
                    )
                    note?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isFull) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
        if (missing) {
            Text(
                stringResource(R.string.apply_pick_track, group.name),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun QuestionField(
    question: ApplicationQuestion,
    draft: AnswerDraft,
    error: Int?,
    enabled: Boolean,
    onText: (String) -> Unit,
    onChoice: (String) -> Unit,
) {
    val kind = question.questionKind ?: return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                question.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (question.required) {
                Text(
                    stringResource(R.string.apply_required),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        question.description?.takeIf(String::isNotBlank)?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when (kind) {
            QuestionKind.SINGLE_CHOICE -> Column(Modifier.selectableGroup()) {
                question.options.forEach { option ->
                    val selected = option in draft.choices
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                            selected = selected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onChoice(option) },
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(
                                selectedColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                        Text(option, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            QuestionKind.MULTIPLE_CHOICE -> Column {
                question.options.forEach { option ->
                    val checked = option in draft.choices
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                            value = checked,
                            enabled = enabled,
                            role = Role.Checkbox,
                            onValueChange = { onChoice(option) },
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                        Text(option, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            else -> DearbyTextField(
                value = draft.text,
                onValueChange = onText,
                modifier = Modifier.fillMaxWidth().then(
                    if (kind ==
                        QuestionKind.LONG_TEXT
                    ) {
                        Modifier.heightIn(min = 120.dp)
                    } else {
                        Modifier
                    },
                ),
                enabled = enabled,
                singleLine = kind != QuestionKind.LONG_TEXT,
                placeholder = if (kind == QuestionKind.LINK) {
                    { Text("https://") }
                } else {
                    null
                },
                keyboardOptions = if (kind == QuestionKind.LINK) {
                    KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false)
                } else {
                    KeyboardOptions.Default
                },
                isError = error != null,
            )
        }
        error?.let {
            Text(
                stringResource(it),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** 지원 방식 묶음: `혼자 지원`(개인도 받을 때) · `○○ 팀으로 지원`(팀원 모두 함께 신청) */
@Composable
private fun TeamChoice(
    team: TeamApplyOption,
    asTeam: Boolean,
    enabled: Boolean,
    onAsTeam: (Boolean) -> Unit,
) {
    Column {
        Text(
            stringResource(R.string.team_apply_way),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Column(Modifier.selectableGroup()) {
            if (team.allowsIndividual) {
                ChoiceRow(stringResource(R.string.team_apply_alone), null, !asTeam, enabled) {
                    onAsTeam(false)
                }
            }
            ChoiceRow(
                stringResource(R.string.team_apply_as, team.name),
                stringResource(R.string.team_apply_as_note, team.memberCount),
                asTeam,
                enabled,
            ) { onAsTeam(true) }
        }
        if (asTeam && !team.validSize) {
            Text(
                stringResource(
                    R.string.team_apply_size_problem,
                    teamSizeText(team.minMembers, team.maxMembers).orEmpty(),
                    team.memberCount,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    detail: String?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
            selected = selected,
            enabled = enabled,
            role = Role.RadioButton,
            onClick = onClick,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary),
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            detail?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
