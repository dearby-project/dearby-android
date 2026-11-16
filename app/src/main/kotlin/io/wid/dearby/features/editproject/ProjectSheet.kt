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
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.project.ContributionState
import io.wid.dearby.entities.project.GitHubFailure
import io.wid.dearby.entities.project.GitHubStep
import io.wid.dearby.entities.project.MyProjectsStore
import io.wid.dearby.entities.project.Project
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.entities.project.ProjectDraft
import io.wid.dearby.entities.project.ProjectLimits
import io.wid.dearby.entities.project.RelatedApp
import io.wid.dearby.entities.project.YearMonth
import io.wid.dearby.entities.project.isCountMissing
import io.wid.dearby.entities.project.shownWith
import io.wid.dearby.entities.project.toGitHubFailure
import io.wid.dearby.entities.project.ui.RelatedAppLabel
import io.wid.dearby.entities.project.ui.RepositoryLabel
import io.wid.dearby.shared.ui.DearbyAddRow
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.EntrySheetFrame
import io.wid.dearby.shared.ui.MonthPickerDialog
import io.wid.dearby.shared.ui.dearbySwitchColors

private const val ADDING_APP = "app"
private const val ADDING_REPOSITORY = "repository"
private const val PICKING_FROM = "from"
private const val PICKING_TO = "to"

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
    val model = viewModel { ProjectSheetViewModel(createSavedStateHandle(), projects, api, github) }
    // 시트를 열 때 연 때의 프로젝트로 채운다(회전 · 프로세스 재생성에서는 그대로 둔다)
    remember(model) { model.open(original) }
    // 컴포지션에서 빠지면(닫기 · 로그아웃 등) 세던 요청을 멈춘다. 받은 결과는 모델에 남는다
    DisposableEffect(model) { onDispose { model.stopCounting() } }
    val draft by model.draft.collectAsState()
    val counts by model.counts.collectAsState()
    val state by model.uiState.collectAsState()
    ProjectSheetContent(
        draft = draft,
        counts = counts,
        state = state,
        projects = projects,
        api = api,
        github = github,
        gitHubConnected = gitHubConnected,
        onNameChange = model::onNameChange,
        onInProgressChange = model::onInProgressChange,
        onFromPicked = model::onFromPicked,
        onToPicked = model::onToPicked,
        onAppAdded = model::onAppAdded,
        onAppRemoved = model::onAppRemoved,
        onRepositoriesAdded = model::onRepositoriesAdded,
        onRepositoryRemoved = model::onRepositoryRemoved,
        onRecount = model::recount,
        onSave = model::submit,
        onDelete = model::remove,
        awaitInFlight = model::awaitInFlight,
        onDismiss = {
            model.reset()
            onDismiss()
        },
    )
}

@Composable
private fun ProjectSheetContent(
    draft: ProjectDraft,
    counts: ContributionState,
    state: ProjectSheetUiState,
    projects: MyProjectsStore,
    api: ProjectApi,
    github: GitHubController,
    gitHubConnected: Boolean,
    onNameChange: (String) -> Unit,
    onInProgressChange: (Boolean) -> Unit,
    onFromPicked: (YearMonth) -> Unit,
    onToPicked: (YearMonth) -> Unit,
    onAppAdded: (RelatedApp) -> Unit,
    onAppRemoved: (String) -> Unit,
    onRepositoriesAdded: (List<String>, Boolean) -> Unit,
    onRepositoryRemoved: (String) -> Unit,
    onRecount: (List<String>) -> Unit,
    onSave: suspend () -> Boolean,
    onDelete: suspend () -> Boolean,
    awaitInFlight: suspend () -> Boolean?,
    onDismiss: () -> Unit,
) {
    val editing = state.editing
    var adding by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val updating by projects.updating.collectAsState()
    val describe = rememberProjectSaveText()
    val describeGitHub = rememberGitHubText()
    val focus = remember { FocusRequester() }

    val repositoryNames = draft.repositories.map { it.fullName }

    LaunchedEffect(Unit) {
        if (!editing) runCatching { focus.requestFocus() }
    }
    // 회전으로 화면이 다시 만들어졌을 때 가는 중이던 저장 · 지우기가 성공으로 끝나면 닫는다
    LaunchedEffect(Unit) {
        if (awaitInFlight() == true) onDismiss()
    }

    EntrySheetFrame(
        title = stringResource(
            if (editing) R.string.project_sheet_edit_title else R.string.project_sheet_add_title,
        ),
        saveLabel = stringResource(
            if (editing) R.string.entry_sheet_save else R.string.entry_sheet_add,
        ),
        hasChanges = state.hasChanges,
        canSave = state.canSave,
        busy = updating,
        errorMessage = state.failure?.let(describe),
        onSave = onSave,
        onDismiss = onDismiss,
        deleteLabel = if (editing) stringResource(R.string.project_delete) else null,
        deleteMessage = stringResource(R.string.project_delete_message),
        scrollContent = true,
        onDelete = onDelete,
    ) {
        DearbyTextField(
            value = draft.name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            label = { Text(stringResource(R.string.project_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
        )
        PeriodGroup(
            draft = draft,
            onPick = { picking = it },
            onInProgress = onInProgressChange,
        )
        AppsGroup(
            draft = draft,
            onAdd = { adding = ADDING_APP },
            onRemove = onAppRemoved,
        )
        RepositoriesGroup(
            draft = draft,
            counts = counts,
            onRecount = onRecount,
            gitHubConnected = gitHubConnected,
            describeGitHub = describeGitHub,
            onAdd = { adding = ADDING_REPOSITORY },
            onRemove = onRepositoryRemoved,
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
                if (which == PICKING_FROM) onFromPicked(picked) else onToPicked(picked)
                picking = null
            },
            onDismiss = { picking = null },
        )
    }

    when (adding) {
        ADDING_APP -> AppAddSheet(
            added = draft.relatedApps.map { it.url },
            api = api,
            onAdd = onAppAdded,
            onDismiss = { adding = null },
        )

        ADDING_REPOSITORY -> RepositoryAddSheet(
            added = repositoryNames,
            api = api,
            github = github,
            gitHubConnected = gitHubConnected,
            onAdd = { names -> onRepositoriesAdded(names, gitHubConnected) },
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
                trailingContent = {
                    Switch(
                        checked = inProgress,
                        onCheckedChange = null,
                        colors = dearbySwitchColors(),
                    )
                },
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
                style = MaterialTheme.typography.bodySmall,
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
                    style = MaterialTheme.typography.bodySmall,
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
    onRecount: (List<String>) -> Unit,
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
            TextButton(onClick = { onRecount(recountNames) }) {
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
                style = MaterialTheme.typography.bodySmall,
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
