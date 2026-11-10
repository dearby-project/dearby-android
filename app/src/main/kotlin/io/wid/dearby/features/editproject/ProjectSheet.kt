package io.wid.dearby.features.editproject

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.project.ContributionCounter
import io.wid.dearby.entities.project.ContributionState
import io.wid.dearby.entities.project.GitHubFailure
import io.wid.dearby.entities.project.GitHubStep
import io.wid.dearby.entities.project.MyProjectsStore
import io.wid.dearby.entities.project.Project
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.entities.project.ProjectDraft
import io.wid.dearby.entities.project.ProjectInput
import io.wid.dearby.entities.project.ProjectLimits
import io.wid.dearby.entities.project.Repository
import io.wid.dearby.entities.project.YearMonth
import io.wid.dearby.entities.project.isCountMissing
import io.wid.dearby.entities.project.shownWith
import io.wid.dearby.entities.project.toGitHubFailure
import io.wid.dearby.entities.project.ui.RelatedAppLabel
import io.wid.dearby.entities.project.ui.RepositoryLabel
import io.wid.dearby.shared.lib.singleLine
import io.wid.dearby.shared.ui.DearbyAddRow
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.EntrySheetFrame
import io.wid.dearby.shared.ui.MonthPickerDialog
import io.wid.dearby.shared.ui.dearbyTextFieldColors
import kotlinx.serialization.json.Json

// 초안은 회전 · 프로세스 재생성에도 남기려고 JSON 문자열로 저장한다. 기본값도 적어 복원 때 값이 달라지지 않게 한다
private val DraftJson = Json { encodeDefaults = true }

private val DraftSaver = Saver<ProjectDraft, String>(
    save = { DraftJson.encodeToString(it) },
    restore = { runCatching { DraftJson.decodeFromString<ProjectDraft>(it) }.getOrNull() },
)

private const val ADDING_APP = "app"
private const val ADDING_REPOSITORY = "repository"
private const val PICKING_FROM = "from"
private const val PICKING_TO = "to"

// 저장 전에 세는 중인 기여 수 요청을 기다리는 상한(넘으면 그냥 저장한다. 센 숫자는 서버가 7일 기록해 다음 저장에 붙는다)
private const val COUNT_WAIT_MILLIS = 8_000L

/**
 * 프로젝트 만들기 · 고치기 시트(시안 ㉙-u2): 이름 · 작업 기간(시작, 진행 중이 아니면 끝) · 관련 앱 · GitHub 저장소. 최소는 이름과 시작이다.
 * [original]이 null이면 만든다. 고치기는 폼 통째로 `PUT`하고 휴지통 단추가 있다(`DELETE`).
 * - 작업 기간은 줄을 누르면 연 · 월 고르기 대화상자다. 끝이 시작보다 앞서면 저장할 수 없다.
 * - 관련 앱 · 저장소는 시트 위에 시트로 넣고 줄 오른쪽 닫기 단추로 뺀다. 저장해야 서버에 반영된다.
 * - 저장소를 넣으면(GitHub 연결 시) 내 기여 수를 센다. 서버가 센 숫자를 기록했다가 저장할 때 붙이므로 저장 전에 세는 중인 요청을 기다린다.
 * - 입력이 있으면 스와이프 · 바깥 · 뒤로 가기 · 취소가 닫지 않고 한 번 묻는다(EntrySheetFrame).
 * 시트는 연 때의 프로젝트 id와 기준 초안을 쥐고 있어(회전해도 남는다) 저장 중 다른 곳에서 지워져도 비지 않는다.
 * 저장 중 404 · 403이면 목록을 다시 받고 닫는다
 */
@Composable
fun ProjectSheet(
    original: Project?,
    projects: MyProjectsStore,
    api: ProjectApi,
    github: GitHubController,
    gitHubConnected: Boolean,
    onDismiss: () -> Unit,
) {
    val originalId = rememberSaveable { original?.id.orEmpty() }.takeIf(String::isNotEmpty)
    val editing = originalId != null
    val baseline by rememberSaveable(stateSaver = DraftSaver) {
        mutableStateOf(original?.let(ProjectDraft::of) ?: ProjectDraft())
    }
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(baseline) }
    var adding by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val updating by projects.updating.collectAsState()
    val describe = rememberProjectSaveText()
    val describeGitHub = rememberGitHubText()
    val focus = remember { FocusRequester() }

    val scope = rememberCoroutineScope()
    val counter = remember { ContributionCounter(scope) { api.contributions(it) } }
    DisposableEffect(counter) { onDispose { counter.cancel() } }
    val counts by counter.state.collectAsState()

    val repositoryNames = draft.repositories.map { it.fullName }
    val hasChanges = draft != baseline ||
        repositoryNames.any { counts.results[it.lowercase()]?.hasAnyCount == true }

    LaunchedEffect(Unit) {
        if (!editing) runCatching { focus.requestFocus() }
    }
    // 기여 수를 세다 GitHub가 끊겨 있다고 답했다(다른 곳에서 끊음): 프로필을 다시 받아 연결 여부를 맞춘다
    LaunchedEffect(counts.failure) {
        val failure = counts.failure?.toGitHubFailure(GitHubStep.Count)
        if (failure == GitHubFailure.NotConnected) github.noteDisconnected()
    }

    EntrySheetFrame(
        title = stringResource(
            if (editing) R.string.project_sheet_edit_title else R.string.project_sheet_add_title,
        ),
        saveLabel = stringResource(
            if (editing) R.string.entry_sheet_save else R.string.entry_sheet_add,
        ),
        hasChanges = hasChanges,
        canSave = draft.isValid && (hasChanges || !editing),
        busy = updating,
        errorMessage = error,
        onSave = {
            val toSave = draft
            // 세는 중이면 끝나기를 기다린다: 서버가 센 기록이 있어야 저장할 때 숫자가 붙는다(실패해도 저장한다)
            counter.settled(COUNT_WAIT_MILLIS)
            projects.runProjectSave(describe, { error = it }) {
                error = null
                save(toSave, originalId)
            }
        },
        onDismiss = {
            github.resetGrant()
            onDismiss()
        },
        deleteLabel = if (editing) stringResource(R.string.project_delete) else null,
        deleteMessage = stringResource(R.string.project_delete_message),
        scrollContent = true,
        onDelete = {
            projects.runProjectSave(describe, { error = it }) {
                error = null
                originalId?.let { delete(it) }
            }
        },
    ) {
        TextField(
            value = draft.name,
            onValueChange = {
                draft = draft.copy(name = it.singleLine(ProjectLimits.NAME))
                error = null
            },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            label = { Text(stringResource(R.string.project_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            colors = dearbyTextFieldColors(),
        )
        PeriodGroup(
            draft = draft,
            onPick = { picking = it },
            onInProgress = { inProgress ->
                draft = draft.copy(
                    to = if (inProgress) null else maxOf(draft.from, YearMonth.current()),
                )
                error = null
            },
        )
        AppsGroup(
            draft = draft,
            onAdd = { adding = ADDING_APP },
            onRemove = { url ->
                draft = draft.copy(relatedApps = draft.relatedApps.filterNot { it.url == url })
                error = null
            },
        )
        RepositoriesGroup(
            draft = draft,
            counts = counts,
            counter = counter,
            gitHubConnected = gitHubConnected,
            describeGitHub = describeGitHub,
            onAdd = { adding = ADDING_REPOSITORY },
            onRemove = { name ->
                draft = draft.copy(
                    repositories = draft.repositories.filterNot { it.fullName == name },
                )
                error = null
            },
        )
    }

    picking?.let { which ->
        val value = if (which == PICKING_FROM) draft.from else draft.to ?: draft.from
        val years =
            listOfNotNull(draft.from.year, draft.to?.year, YearMonth.current().year, FIRST_YEAR)
        MonthPickerDialog(
            title = stringResource(
                if (which ==
                    PICKING_FROM
                ) {
                    R.string.project_period_from
                } else {
                    R.string.project_period_to
                },
            ),
            year = value.year,
            month = value.month,
            years = years.min()..years.max(),
            onPick = { year, month ->
                val picked = YearMonth(year, month)
                draft = if (which == PICKING_FROM) {
                    draft.copy(from = picked)
                } else {
                    draft.copy(to = picked)
                }
                error = null
                picking = null
            },
            onDismiss = { picking = null },
        )
    }

    when (adding) {
        ADDING_APP -> AppAddSheet(
            added = draft.relatedApps.map { it.url },
            api = api,
            onAdd = { app ->
                draft = draft.copy(relatedApps = draft.relatedApps + app)
                error = null
            },
            onDismiss = { adding = null },
        )

        ADDING_REPOSITORY -> RepositoryAddSheet(
            added = repositoryNames,
            api = api,
            github = github,
            gitHubConnected = gitHubConnected,
            onAdd = { names ->
                val fresh = names.distinctBy { it.lowercase() }
                    .filter { !ProjectInput.isRepositoryAdded(it, repositoryNames) }
                val room = (ProjectLimits.ITEMS - draft.repositories.size).coerceAtLeast(0)
                val taken = fresh.take(room)
                draft = draft.copy(repositories = draft.repositories + taken.map(::Repository))
                error = null
                if (gitHubConnected) counter.count(taken)
            },
            onDismiss = { adding = null },
        )
    }
}

private const val FIRST_YEAR = 2000

@Composable
private fun PeriodGroup(
    draft: ProjectDraft,
    onPick: (String) -> Unit,
    onInProgress: (Boolean) -> Unit,
) {
    Column {
        DearbyGroupHeader(stringResource(R.string.project_period))
        DearbyGroup {
            PeriodRow(stringResource(R.string.project_period_from), draft.from) {
                onPick(PICKING_FROM)
            }
            DearbyGroupDivider()
            val inProgress = draft.to == null
            ListItem(
                headlineContent = { Text(stringResource(R.string.project_in_progress)) },
                modifier = Modifier.toggleable(
                    value = inProgress,
                    role = Role.Switch,
                    onValueChange = onInProgress,
                ),
                trailingContent = { Switch(checked = inProgress, onCheckedChange = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
            draft.to?.let { to ->
                DearbyGroupDivider()
                PeriodRow(stringResource(R.string.project_period_to), to) { onPick(PICKING_TO) }
            }
        }
        if (draft.isBackwards) {
            Text(
                stringResource(R.string.project_period_backwards),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

// 연 · 월 줄: 누르면 고르기 대화상자. 화면 읽기는 "시작, 2025년 3월, 버튼"으로 읽는다
@Composable
private fun PeriodRow(title: String, value: YearMonth, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        modifier = Modifier
            .clickable(
                onClickLabel = stringResource(R.string.project_period_pick),
                role = Role.Button,
                onClick = onClick,
            ),
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    value.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

@Composable
private fun AppsGroup(draft: ProjectDraft, onAdd: () -> Unit, onRemove: (String) -> Unit) {
    Column {
        DearbyGroupHeader(stringResource(R.string.project_apps))
        DearbyGroup {
            draft.relatedApps.forEachIndexed { index, app ->
                if (index > 0) DearbyGroupDivider()
                RemovableRow(
                    removeLabel = stringResource(
                        R.string.project_remove_of,
                        app.name ?: app.url,
                    ),
                    onRemove = { onRemove(app.url) },
                ) { RelatedAppLabel(app, Modifier.weight(1f), iconSize = 34.dp) }
            }
            if (draft.relatedApps.size < ProjectLimits.ITEMS) {
                if (draft.relatedApps.isNotEmpty()) DearbyGroupDivider()
                DearbyAddRow(
                    stringResource(R.string.project_app_add),
                    enabled = true,
                    onClick = onAdd,
                )
            }
        }
    }
}

@Composable
private fun RepositoriesGroup(
    draft: ProjectDraft,
    counts: ContributionState,
    counter: ContributionCounter,
    gitHubConnected: Boolean,
    describeGitHub: (io.wid.dearby.entities.project.GitHubFailure, GitHubStep) -> String,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
) {
    val shown = draft.repositories.map { it.shownWith(counts.results[it.fullName.lowercase()]) }
    val recountNames = shown.filter { it.isCountMissing }.map { it.fullName }
    val counting = counts.pending.isNotEmpty()
    val anyCounted = draft.repositories.any { it.fullName.lowercase() in counts.results }
    Column {
        DearbyGroupHeader(stringResource(R.string.project_repositories))
        DearbyGroup {
            shown.forEachIndexed { index, repository ->
                if (index > 0) DearbyGroupDivider()
                val key = repository.fullName.lowercase()
                RemovableRow(
                    removeLabel = stringResource(R.string.project_remove_of, repository.fullName),
                    onRemove = { onRemove(repository.fullName) },
                ) {
                    RepositoryLabel(
                        repository,
                        Modifier.weight(1f),
                        counting = key in counts.pending,
                        countFailed =
                        key in counts.results && counts.results[key]?.hasAnyCount != true &&
                            repository.isCountMissing,
                    )
                }
            }
            if (draft.repositories.size < ProjectLimits.ITEMS) {
                if (draft.repositories.isNotEmpty()) DearbyGroupDivider()
                DearbyAddRow(
                    stringResource(R.string.project_repository_add),
                    enabled = true,
                    onClick = onAdd,
                )
            }
        }
        if (gitHubConnected && recountNames.isNotEmpty() && !counting) {
            TextButton(onClick = { counter.recount(recountNames) }) {
                Text(
                    stringResource(
                        if (counts.failure != null || anyCounted) {
                            R.string.project_recount
                        } else {
                            R.string.project_count
                        },
                    ),
                )
            }
        }
        val note = countNote(counts, draft, anyCounted, counting, describeGitHub)
        if (note != null) {
            Text(
                note.first,
                style = MaterialTheme.typography.bodyMedium,
                color = if (note.second) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(start = 16.dp, top = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

// 기여 수 세기 결과 한 줄과 오류 여부: 실패 > 가져오기 안내 > 끝난 뒤 결과
@Composable
private fun countNote(
    counts: ContributionState,
    draft: ProjectDraft,
    anyCounted: Boolean,
    counting: Boolean,
    describeGitHub: (io.wid.dearby.entities.project.GitHubFailure, GitHubStep) -> String,
): Pair<String, Boolean>? {
    val failure = counts.failure
    if (failure != null) {
        return describeGitHub(failure.toGitHubFailure(GitHubStep.Count), GitHubStep.Count) to true
    }
    if (counting || !anyCounted) return null
    val keys = draft.repositories.map { it.fullName.lowercase() }
    if (keys.any { counts.results[it]?.importRequired == true }) {
        return stringResource(R.string.project_count_import_required) to false
    }
    val gotAny = keys.any { counts.results[it]?.hasAnyCount == true }
    return stringResource(
        if (gotAny) R.string.project_count_done else R.string.project_count_partial,
    ) to false
}

// 줄 하나: 내용(누를 수 없다)과 오른쪽 빼기 단추. 단추는 따로 초점을 받아 "<이름> 빼기"로 읽힌다
@Composable
private fun RemovableRow(
    removeLabel: String,
    onRemove: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        content()
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Close, contentDescription = removeLabel)
        }
    }
}
