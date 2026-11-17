package io.wid.dearby.features.team

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.isHandleFormat
import io.wid.dearby.entities.profile.ui.Avatar
import io.wid.dearby.entities.team.Team
import io.wid.dearby.entities.team.TeamInvitation
import io.wid.dearby.shared.lib.takeCodePoints
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.EntrySheetFrame
import kotlinx.coroutines.launch

private const val NAME_LIMIT = 30
private const val TEXT_LIMIT = 300

/**
 * 팀 만들기 · 고치기 시트: 이름(한 줄 30자) · 소개(300자, 선택). [onSave]는 실패 문장(문자열 리소스)을 돌려주고 null이면 닫힌다
 */
@Composable
fun TeamEditSheet(
    title: String,
    saveLabel: String,
    onSave: suspend (name: String, intro: String) -> Int?,
    onDismiss: () -> Unit,
    initialName: String = "",
    initialIntro: String = "",
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var intro by rememberSaveable { mutableStateOf(initialIntro) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    EntrySheetFrame(
        title = title,
        saveLabel = saveLabel,
        hasChanges = name != initialName || intro != initialIntro,
        canSave = name.isNotBlank(),
        busy = false,
        errorMessage = error?.let { stringResource(it) },
        onSave = {
            error = onSave(name.trim(), intro.trim())
            error == null
        },
        onDismiss = onDismiss,
    ) {
        DearbyTextField(
            value = name,
            onValueChange = { name = it.replace('\n', ' ').takeCodePoints(NAME_LIMIT) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.team_name)) },
            singleLine = true,
        )
        DearbyTextField(
            value = intro,
            onValueChange = { intro = it.takeCodePoints(TEXT_LIMIT) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp),
            label = { Text(stringResource(R.string.team_intro)) },
            supportingText = { Text("${intro.codePointCount(0, intro.length)}/$TEXT_LIMIT") },
        )
    }
}

/** 초대할 사람 하나(받은 명함 · 활동 안 팀 찾기 목록에서) */
data class TeamInvitee(
    val key: String,
    val handle: String?,
    val userId: String?,
    val name: String,
    val imageUrl: String?,
    val detail: String?,
)

/**
 * 초대하기 시트: 사람 하나 고르기(또는 핸들 넣기, 지원 전 팀만) → 메시지(선택, 300자) → `초대하기`.
 * 지원 전 팀은 서로 연락처를 나눈 사람만, 활동 안 팀은 같은 활동의 확정된 참가자만 초대할 수 있다(계약 02 "팀 꾸리기")
 */
@Composable
fun TeamInviteSheet(
    people: List<TeamInvitee>,
    note: String,
    allowsHandle: Boolean,
    onInvite: suspend (TeamInvitee, String) -> Int?,
    onDismiss: () -> Unit,
) {
    var pickedKey by rememberSaveable { mutableStateOf(people.singleOrNull()?.key) }
    var handle by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    val typed = handle.trim().removePrefix("@").lowercase()
    val target = people.firstOrNull { it.key == pickedKey }
        ?: if (allowsHandle && isHandleFormat(typed)) {
            TeamInvitee("handle-$typed", typed, null, "@$typed", null, null)
        } else {
            null
        }
    EntrySheetFrame(
        title = stringResource(R.string.team_invite),
        saveLabel = stringResource(R.string.team_invite_send),
        hasChanges = target != null || message.isNotEmpty(),
        canSave = target != null,
        busy = false,
        errorMessage = error?.let { stringResource(it) },
        onSave = {
            val who = target ?: return@EntrySheetFrame false
            error = onInvite(who, message.trim())
            error == null
        },
        onDismiss = onDismiss,
        scrollContent = true,
    ) {
        Text(
            note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (people.isEmpty()) {
            Text(
                stringResource(R.string.team_invite_nobody),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.selectableGroup()) {
            people.forEach { person ->
                val selected = person.key == pickedKey
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = {
                            pickedKey = if (selected) null else person.key
                            handle = ""
                        },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Avatar(
                        person.name,
                        size = 36.dp,
                        textStyle = MaterialTheme.typography.titleSmall,
                        imageUrl = person.imageUrl,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(person.name, style = MaterialTheme.typography.titleMedium)
                        person.detail?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                    }
                    RadioButton(
                        selected = selected,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }
        }
        if (allowsHandle) {
            DearbyTextField(
                value = handle,
                onValueChange = {
                    handle = it.trim().take(40)
                    if (it.isNotEmpty()) pickedKey = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.team_invite_handle)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                ),
            )
        }
        DearbyTextField(
            value = message,
            onValueChange = { message = it.takeCodePoints(TEXT_LIMIT) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
            label = { Text(stringResource(R.string.team_message)) },
            supportingText = { Text(stringResource(R.string.team_invite_message_note)) },
        )
    }
}

/**
 * 받은 초대 · 합류 요청에 답하는 시트: 보낸 사람과 메시지(있으면 `메시지 신고하기`) → 답 메시지(선택, 300자) → `수락`(주 버튼) · `거절`.
 * 신고는 메시지가 있을 때만이다(서버 report.md "팀 초대": 메시지가 없으면 400, 보낸 사람은 프로필에서 신고한다)
 */
@Composable
fun TeamAnswerSheet(
    invitation: TeamInvitation,
    onAnswer: suspend (accept: Boolean, reply: String) -> Int?,
    onDismiss: () -> Unit,
    onReport: (() -> Unit)? = null,
) {
    var reply by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var declining by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    EntrySheetFrame(
        title = stringResource(
            if (invitation.isJoinRequest) {
                R.string.team_join_request_title
            } else {
                R.string.team_invitation_title
            },
        ),
        saveLabel = stringResource(R.string.team_accept),
        hasChanges = reply.isNotEmpty(),
        canSave = !declining,
        busy = declining,
        errorMessage = error?.let { stringResource(it) },
        onSave = {
            error = onAnswer(true, reply.trim())
            error == null
        },
        onDismiss = onDismiss,
    ) {
        Text(invitationText(invitation), style = MaterialTheme.typography.titleMedium)
        invitation.message?.takeIf(String::isNotBlank)?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge)
            if (onReport != null) {
                TextButton(
                    onClick = onReport,
                    enabled = !declining,
                    contentPadding = PaddingValues(horizontal = 0.dp),
                ) {
                    Text(
                        stringResource(R.string.report_invitation_action),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        DearbyTextField(
            value = reply,
            onValueChange = { reply = it.takeCodePoints(TEXT_LIMIT) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
            label = { Text(stringResource(R.string.team_reply)) },
            supportingText = {
                Text(
                    stringResource(
                        if (invitation.isJoinRequest) {
                            R.string.team_answer_note_request
                        } else {
                            R.string.team_answer_note_invite
                        },
                    ),
                )
            },
        )
        DearbyOutlineButton(
            onClick = {
                declining = true
                scope.launch {
                    error = onAnswer(false, reply.trim())
                    declining = false
                    if (error == null) onDismiss()
                }
            },
            enabled = !declining,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.team_decline)) }
    }
}

/** 합류 요청 시트(활동 안 팀 꾸리기): 팀 소개 → 메시지(선택, 300자) → `합류 요청` */
@Composable
fun TeamJoinRequestSheet(team: Team, onSend: suspend (String) -> Int?, onDismiss: () -> Unit) {
    var message by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    EntrySheetFrame(
        title = stringResource(R.string.team_join_request_to, team.name),
        saveLabel = stringResource(R.string.team_join_request),
        hasChanges = message.isNotEmpty(),
        canSave = true,
        busy = false,
        errorMessage = error?.let { stringResource(it) },
        onSave = {
            error = onSend(message.trim())
            error == null
        },
        onDismiss = onDismiss,
    ) {
        team.intro?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        DearbyTextField(
            value = message,
            onValueChange = { message = it.takeCodePoints(TEXT_LIMIT) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
            label = { Text(stringResource(R.string.team_message)) },
            supportingText = { Text(stringResource(R.string.team_join_request_note)) },
        )
    }
}

/** `○○님이 알파 팀에 초대했어요` · `○○님이 알파 팀에 합류를 요청했어요` */
@Composable
fun invitationText(invitation: TeamInvitation): String = stringResource(
    if (invitation.isJoinRequest) R.string.team_join_requested else R.string.team_invited,
    invitation.sender.displayName,
    invitation.team.name,
)
