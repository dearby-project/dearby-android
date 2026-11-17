package io.wid.dearby.features.block

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.wid.dearby.R
import io.wid.dearby.entities.block.BlockStore
import io.wid.dearby.entities.block.BlocksState
import io.wid.dearby.entities.block.ReportReason
import io.wid.dearby.shared.ui.dearbyDialogOutline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 메뉴가 가리키는 사람 */
data class Person(val handle: String, val name: String)

/**
 * 다른 사람의 ⋯ 메뉴에 붙는 "신고하기" · "차단하기"(차단했으면 "차단 풀기")(서버 block.md · report.md, 웹 docs/flows/cards.md "신고와 차단"과
 * 같은 문구). 차단하기는 확인 대화상자로 무엇이 바뀌는지 알린 뒤 보내고, 풀기는 묻지 않고 바로 보낸다. 신고는 시트([ReportSheet])로 사유를
 * 받아 보내고, 아직 차단하지 않은 사람이면 이어서 "차단도 할까요"를 묻는다(서버 block.md "화면은 신고 뒤에 차단도 할지 묻는다").
 * 결과는 [showMessage]로 한 줄 알린다. [onBlocked]는 차단이 끝난 뒤 화면이 할 일(참가자 목록에서 그 줄 빼기 등)
 */
@Stable
class BlockPrompt internal constructor(
    private val store: BlockStore,
    // 차단 목록(State라 바뀌면 메뉴가 다시 그려진다)
    private val blocks: State<BlocksState>,
    private val launch: (suspend () -> Unit) -> Unit,
    private val texts: (Int, String) -> String,
    private val showMessage: (String) -> Unit,
    private val onBlocked: (String) -> Unit,
) {
    /** 차단 확인을 묻고 있는 사람. [afterReport]면 신고 뒤에 묻는 것이다 */
    internal var asking by mutableStateOf<Person?>(null)
    internal var afterReport by mutableStateOf(false)

    /** 신고 시트를 연 사람 */
    internal var reporting by mutableStateOf<Person?>(null)

    /** 신고하는 것이 그 사람이 보낸 팀 초대 · 합류 요청의 메시지면 그 초대 id(아니면 프로필 신고) */
    internal var reportingInvitation by mutableStateOf<String?>(null)

    /** 보내는 중인 핸들(차단 · 풀기) */
    var busy by mutableStateOf<String?>(null)
        private set

    /** 신고를 보내는 중 */
    internal var sendingReport by mutableStateOf(false)

    /** 신고 시트 안의 오류 문장 */
    internal var reportError by mutableStateOf<Int?>(null)

    fun isBlocked(handle: String): Boolean =
        (blocks.value as? BlocksState.Loaded)?.items?.any { it.handle.equals(handle, true) } == true

    /** 차단하기를 눌렀다: 확인을 묻는다 */
    fun ask(person: Person) {
        afterReport = false
        asking = person
    }

    fun report(person: Person) {
        reportError = null
        reportingInvitation = null
        reporting = person
    }

    /**
     * 받은 팀 초대 · 합류 요청([invitationId])의 메시지를 신고한다(서버 report.md "팀 초대"). 보낸 뒤 [person]을 아직 차단하지 않았으면
     * 프로필 신고처럼 차단도 묻는다(핸들을 모르면 묻지 않는다)
     */
    fun reportInvitation(invitationId: String, person: Person) {
        reportError = null
        reportingInvitation = invitationId
        reporting = person
    }

    internal fun confirm() {
        val person = asking ?: return
        asking = null
        afterReport = false
        send(person.handle, R.string.block_failed) {
            store.block(person.handle)
            showMessage(texts(R.string.block_done, person.name))
            onBlocked(person.handle)
        }
    }

    fun unblock(person: Person) = send(person.handle, R.string.unblock_failed) {
        store.unblock(person.handle)
        showMessage(texts(R.string.unblock_done, person.name))
    }

    internal fun sendReport(reason: ReportReason, detail: String) {
        val person = reporting ?: return
        if (sendingReport) return
        sendingReport = true
        reportError = null
        launch {
            try {
                val invitationId = reportingInvitation
                if (invitationId != null) {
                    store.reportInvitation(invitationId, reason, detail)
                } else {
                    store.report(person.handle, reason, detail)
                }
                reporting = null
                reportingInvitation = null
                showMessage(texts(R.string.report_done, ""))
                if (person.handle.isNotEmpty() && !isBlocked(person.handle)) {
                    afterReport = true
                    asking = person
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportError = reportFailureText(e, invitation = reportingInvitation != null)
            } finally {
                sendingReport = false
            }
        }
    }

    private fun send(handle: String, failed: Int, request: suspend () -> Unit) {
        if (busy != null) return
        busy = handle
        launch {
            try {
                request()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showMessage(texts(failed, ""))
            } finally {
                busy = null
            }
        }
    }
}

/** 화면마다 하나. 차단 목록을 아직 받지 않았으면 받아 메뉴가 "차단하기"와 "차단 풀기"를 가르게 한다 */
@Composable
fun rememberBlockPrompt(
    store: BlockStore,
    showMessage: (String) -> Unit,
    onBlocked: (String) -> Unit = {},
): BlockPrompt {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val blocks = store.state.collectAsState()
    val currentShow by rememberUpdatedState(showMessage)
    val currentBlocked by rememberUpdatedState(onBlocked)
    LaunchedEffect(store) { store.ensureLoaded() }
    // 회전해도 열린 확인 · 시트가 남게 [핸들, 이름, 종류, 초대 id]로 저장한다
    var saved by rememberSaveable { mutableStateOf<List<String>?>(null) }
    val prompt = remember(store) {
        BlockPrompt(
            store = store,
            blocks = blocks,
            launch = { block -> scope.launch { block() } },
            texts = { res, arg -> context.getString(res, arg) },
            showMessage = { currentShow(it) },
            onBlocked = { currentBlocked(it) },
        ).also { prompt ->
            saved?.let { (handle, name, kind) ->
                val person = Person(handle, name)
                if (kind == "report") {
                    prompt.reportingInvitation = saved?.getOrNull(3)
                    prompt.reporting = person
                } else {
                    prompt.afterReport = kind == "after"
                    prompt.asking = person
                }
            }
        }
    }
    LaunchedEffect(prompt.asking, prompt.reporting, prompt.afterReport) {
        saved = prompt.reporting?.let {
            listOfNotNull(it.handle, it.name, "report", prompt.reportingInvitation)
        }
            ?: prompt.asking?.let {
                listOf(it.handle, it.name, if (prompt.afterReport) "after" else "block")
            }
    }
    BlockConfirmDialog(prompt)
    prompt.reporting?.let { person -> ReportSheet(prompt, person) }
    return prompt
}

/** ⋯ 메뉴의 줄들: "신고하기", 그리고 차단했으면 "차단 풀기", 아니면 "차단하기"(오류색) */
@Composable
fun BlockMenuItems(prompt: BlockPrompt, person: Person, onDismissMenu: () -> Unit) {
    val blocked = prompt.isBlocked(person.handle)
    DropdownMenuItem(
        text = { Text(stringResource(R.string.report_action)) },
        onClick = {
            onDismissMenu()
            prompt.report(person)
        },
    )
    DropdownMenuItem(
        text = {
            Text(
                stringResource(if (blocked) R.string.unblock_action else R.string.block_action),
                color = if (blocked) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        },
        enabled = prompt.busy == null,
        onClick = {
            onDismissMenu()
            if (blocked) prompt.unblock(person) else prompt.ask(person)
        },
    )
}

@Composable
private fun BlockConfirmDialog(prompt: BlockPrompt) {
    val person = prompt.asking ?: return
    val after = prompt.afterReport
    val dismiss = {
        prompt.asking = null
        prompt.afterReport = false
    }
    AlertDialog(
        modifier = dearbyDialogOutline(),
        onDismissRequest = dismiss,
        title = {
            Text(
                stringResource(
                    if (after) R.string.block_after_report_title else R.string.block_title,
                    person.name,
                ),
            )
        },
        text = {
            val message = stringResource(R.string.block_message)
            Text(
                if (after) {
                    stringResource(R.string.block_after_report_message, message)
                } else {
                    message
                },
            )
        },
        confirmButton = {
            TextButton(onClick = prompt::confirm) {
                Text(
                    stringResource(R.string.block_action),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss) {
                Text(
                    stringResource(
                        if (after) R.string.block_after_report_skip else R.string.cancel,
                    ),
                )
            }
        },
    )
}
