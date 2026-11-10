package io.wid.dearby.features.editproject

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.BuildConfig
import io.wid.dearby.R
import io.wid.dearby.entities.project.CatalogState
import io.wid.dearby.entities.project.GitHubFailure
import io.wid.dearby.entities.project.GitHubRepositoryCatalog
import io.wid.dearby.entities.project.GitHubRepositorySummary
import io.wid.dearby.entities.project.GitHubStep
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.entities.project.ProjectInput
import io.wid.dearby.entities.project.ProjectLimits
import io.wid.dearby.entities.project.isDisconnected
import io.wid.dearby.entities.project.mergeRepositories
import io.wid.dearby.entities.project.toGitHubFailure
import io.wid.dearby.entities.project.ui.GitHubMark
import io.wid.dearby.shared.lib.openExternal
import io.wid.dearby.shared.lib.singleLine
import io.wid.dearby.shared.ui.EntrySheetFrame
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.dearbyTextFieldColors
import kotlinx.coroutines.launch

private const val MODE_PICK = "pick"
private const val MODE_MANUAL = "manual"

private val NamesSaver = listSaver<List<String>, String>(save = { it }, restore = { it })

/**
 * GitHub 저장소 추가 시트. 위의 구분으로 `GitHub에서 고르기`와 `직접 입력`을 오간다.
 * - 직접 입력: `소유자/저장소`를 서버와 같은 규칙으로 먼저 보고, 이미 넣은 저장소(대소문자 무시)는 넣지 않는다.
 * - 고르기: 연결한 GitHub 계정의 공개 저장소(최근 push 순, 100개씩)를 검색해 여러 개 골라 한 번에 넣는다. 검색하는 동안 남은 쪽을
 *   5쪽까지 이어 받는다. GitHub를 연결하지 않았으면 `GitHub 연결하고 가져오기`(Client ID 설정이 있을 때만), 연결돼 있고 GitHub App 설정이
 *   있으면 `비공개 · 조직 저장소 더 가져오기`가 맨 위에 합친다.
 * - 내 역할은 고르지 않는다(서버가 저장할 때 GitHub 기록으로 정한다). 남은 자리(10개 상한)까지만 고른다.
 * GitHub 쪽 진입은 연결돼 있거나 연결할 Client ID 설정이 있을 때만 보이고 아니면 직접 입력만 보인다(로그인의 Google · 디스코드 숨김과 같다).
 * [added]는 이미 넣은 저장소 이름이다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepositoryAddSheet(
    added: List<String>,
    api: ProjectApi,
    github: GitHubController,
    gitHubConnected: Boolean,
    onAdd: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val ghState by github.state.collectAsState()
    val catalog = remember { GitHubRepositoryCatalog { api.publicRepositories(it) } }
    val cat by catalog.state.collectAsState()
    val describeGitHub = rememberGitHubText()

    var chosenMode by rememberSaveable { mutableStateOf<String?>(null) }
    var manualName by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable(stateSaver = NamesSaver) { mutableStateOf(emptyList()) }
    // 서버가 공개 목록을 꺼 두었다고 답했다(이 시트가 열려 있는 동안 연결 버튼을 숨긴다)
    var listDisabled by remember { mutableStateOf(false) }

    val canConnect = ghState.available(GitHubFlow.Connect) && !listDisabled
    val showsPick = gitHubConnected || canConnect
    val canGrant = gitHubConnected && ghState.available(GitHubFlow.Grant)
    val mode = if (showsPick) chosenMode ?: MODE_PICK else MODE_MANUAL
    val remaining = (ProjectLimits.ITEMS - added.size).coerceAtLeast(0)
    val trimmedManual = manualName.trim()
    val manualProblem = when {
        trimmedManual.isEmpty() -> null
        !ProjectInput.isRepositoryName(trimmedManual) -> R.string.repo_manual_invalid
        ProjectInput.isRepositoryAdded(trimmedManual, added) -> R.string.repo_manual_duplicate
        else -> null
    }

    // 지난번 실패가 남아 있으면 지우고 시작한다
    LaunchedEffect(Unit) { github.failureShown() }
    // 고르기에 들어갈 때(또는 GitHub를 방금 연결했을 때) 공개 목록의 첫 쪽을 받는다
    LaunchedEffect(mode, gitHubConnected) {
        if (mode == MODE_PICK && gitHubConnected) catalog.loadFirst()
    }
    LaunchedEffect(cat.firstError) {
        val failure = cat.firstError?.toGitHubFailure(GitHubStep.List) ?: return@LaunchedEffect
        // 다른 곳에서 GitHub를 끊었다: 프로필을 다시 받아 버튼이 "연결하고 가져오기"가 되게 한다
        if (failure.isDisconnected()) github.noteDisconnected()
        if (failure == GitHubFailure.ProviderDisabled) listDisabled = true
    }
    // 검색하는 동안 남은 쪽을 상한까지 하나씩 이어 받는다. 실패하면 멈추고 `저장소 더 보기`로 다시 받는다.
    // 키에는 쪽 수와 검색 여부만 넣는다(로딩 · 오류 상태를 넣으면 이어 받기를 시작하는 순간 작업이 스스로 취소된다)
    val searching = query.isNotBlank()
    LaunchedEffect(cat.pagesLoaded, searching) {
        val now = catalog.state.value
        if (searching && gitHubConnected && now.hasNextPage && !now.loadingMore &&
            now.moreError == null && now.pagesLoaded < GitHubRepositoryCatalog.SEARCH_PAGE_LIMIT
        ) {
            catalog.loadNext()
        }
    }

    val failure = ghState.failure
    EntrySheetFrame(
        title = stringResource(R.string.repo_add_title),
        saveLabel = if (mode == MODE_PICK && chosen.isNotEmpty()) {
            stringResource(R.string.repo_add_n, chosen.size)
        } else {
            stringResource(R.string.entry_sheet_add)
        },
        hasChanges = trimmedManual.isNotEmpty() || chosen.isNotEmpty(),
        canSave = if (mode == MODE_PICK) {
            chosen.isNotEmpty()
        } else {
            trimmedManual.isNotEmpty() && manualProblem == null
        },
        busy = ghState.busy != null,
        errorMessage = failure?.let { describeGitHub(it, ghState.failureStep ?: GitHubStep.List) },
        onSave = {
            // 고르기에서 체크한 뒤 직접 입력으로 바꿔 넣어도 체크한 것을 버리지 않는다
            onAdd(if (mode == MODE_PICK) chosen else chosen + trimmedManual)
            true
        },
        onDismiss = onDismiss,
    ) {
        if (showsPick) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(
                    MODE_PICK to R.string.repo_mode_pick,
                    MODE_MANUAL to R.string.repo_mode_manual,
                ).forEachIndexed { index, (value, label) ->
                    SegmentedButton(
                        selected = mode == value,
                        onClick = { chosenMode = value },
                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                    ) { Text(stringResource(label)) }
                }
            }
        }
        if (mode == MODE_MANUAL) {
            ManualField(manualName, manualProblem) {
                manualName = it.singleLine(ProjectLimits.REPOSITORY_INPUT)
            }
        } else if (!gitHubConnected) {
            ConnectButton(ghState.busy == GitHubFlow.Connect, ghState.busy != null) {
                activity?.let { github.start(GitHubFlow.Connect, it) }
            }
        } else {
            PickList(
                cat = cat,
                catalog = catalog,
                granted = ghState.granted,
                added = added,
                chosen = chosen,
                remaining = remaining,
                query = query,
                onQuery = { query = it.singleLine(ProjectLimits.REPOSITORY_INPUT) },
                onToggle = { name ->
                    chosen = if (name in chosen) chosen - name else chosen + name
                },
                canGrant = canGrant,
                granting = ghState.busy == GitHubFlow.Grant,
                grantBusy = ghState.busy != null,
                onGrant = { activity?.let { github.start(GitHubFlow.Grant, it) } },
                onInstall = {
                    GitHubAuthorization.installUrl(BuildConfig.GITHUB_APP_NAME)
                        ?.let { context.openExternal(it) }
                },
            )
        }
    }
}

@Composable
private fun ManualField(value: String, problem: Int?, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.repo_manual_label)) },
            placeholder = { Text(stringResource(R.string.repo_manual_hint)) },
            prefix = { Text(stringResource(R.string.repo_manual_prefix)) },
            singleLine = true,
            isError = problem != null,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            colors = dearbyTextFieldColors(),
        )
        if (problem != null) {
            Text(
                stringResource(problem),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun ConnectButton(working: Boolean, disabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !disabled,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = TealFill, contentColor = OnTealFill),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (working) {
                CircularProgressIndicator(
                    Modifier.size(18.dp),
                    color = OnTealFill,
                    strokeWidth = 2.dp,
                )
            } else {
                GitHubMark(18.dp, tint = OnTealFill)
            }
            Text(
                stringResource(if (working) R.string.repo_connecting else R.string.repo_connect),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/** 고르기: 검색 칸(고정) 아래로 스크롤하는 목록. 목록은 가져온 비공개 · 조직 저장소가 맨 위, 공개 저장소가 그 아래다 */
@Composable
private fun ColumnScope.PickList(
    cat: CatalogState,
    catalog: GitHubRepositoryCatalog,
    granted: GrantedRepositories?,
    added: List<String>,
    chosen: List<String>,
    remaining: Int,
    query: String,
    onQuery: (String) -> Unit,
    onToggle: (String) -> Unit,
    canGrant: Boolean,
    granting: Boolean,
    grantBusy: Boolean,
    onGrant: () -> Unit,
    onInstall: () -> Unit,
) {
    val describe = rememberGitHubText()
    val scope = rememberCoroutineScope()
    val items = remember(cat.items, granted) {
        mergeRepositories(granted?.items.orEmpty(), cat.items)
    }
    val needle = query.trim().lowercase()
    val visible = if (needle.isEmpty()) {
        items
    } else {
        items.filter { it.fullName.lowercase().contains(needle) }
    }
    val loadingFirst = cat.loadingFirst || (!cat.isLoaded && cat.firstError == null)

    if (!loadingFirst && !(cat.firstError != null && items.isEmpty()) && items.isNotEmpty()) {
        TextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.repo_search)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Search,
            ),
            colors = dearbyTextFieldColors(),
        )
    }
    LazyColumn(
        Modifier.weight(1f, fill = false),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        when {
            loadingFirst -> item {
                val label = stringResource(R.string.repo_loading)
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.semantics { contentDescription = label })
                }
            }

            cat.firstError != null && items.isEmpty() -> item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        describe(
                            cat.firstError.toGitHubFailure(GitHubStep.List),
                            GitHubStep.List,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = { scope.launch { catalog.retryFirst() } }) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }

            items.isEmpty() -> item {
                Text(
                    stringResource(R.string.repo_none),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }

            else -> {
                item {
                    Text(
                        stringResource(R.string.repo_pick_header, remaining),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                items(visible, key = { it.fullName }) { repository ->
                    val isAdded = ProjectInput.isRepositoryAdded(repository.fullName, added)
                    val isChosen = repository.fullName in chosen
                    PickRow(
                        repository = repository,
                        added = isAdded,
                        chosen = isChosen,
                        enabled = !isAdded && (isChosen || chosen.size < remaining),
                        onToggle = { onToggle(repository.fullName) },
                    )
                }
                searchStatus(cat, query, visible.isEmpty())?.let { status ->
                    item {
                        Text(
                            stringResource(status),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
        }
        if (cat.hasNextPage) {
            item {
                Column {
                    val moreLabel =
                        if (cat.loadingMore) R.string.repo_more_loading else R.string.repo_more
                    TextButton(
                        onClick = { scope.launch { catalog.loadNext() } },
                        enabled = !cat.loadingMore,
                    ) { Text(stringResource(moreLabel)) }
                    cat.moreError?.let {
                        Text(
                            describe(it.toGitHubFailure(GitHubStep.List), GitHubStep.List),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        if (canGrant) {
            item { GrantSection(granted, granting, grantBusy, onGrant, onInstall) }
        }
    }
}

@Composable
private fun PickRow(
    repository: GitHubRepositorySummary,
    added: Boolean,
    chosen: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val details = listOfNotNull(
        stringResource(R.string.repo_already_added).takeIf { added },
        stringResource(R.string.repo_fork).takeIf { repository.fork },
        stringResource(R.string.repo_private).takeIf { repository.isPrivate },
    ).joinToString(" · ")
    ListItem(
        headlineContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    repository.fullName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (repository.isPrivate) {
                    Icon(
                        Icons.Outlined.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        modifier = Modifier.toggleable(
            value = chosen || added,
            enabled = enabled,
            role = Role.Checkbox,
            onValueChange = { onToggle() },
        ).semantics { if (added) stateDescription = details },
        supportingContent = details.takeIf { it.isNotEmpty() }?.let { { Text(it) } },
        leadingContent = {
            Checkbox(checked = chosen || added, onCheckedChange = null, enabled = enabled)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

private fun searchStatus(cat: CatalogState, query: String, noneVisible: Boolean): Int? {
    if (query.isBlank() || !noneVisible) return null
    if (cat.loadingMore) return R.string.repo_search_loading
    return if (cat.hasNextPage) R.string.repo_search_more else R.string.repo_search_none
}

@Composable
private fun GrantSection(
    granted: GrantedRepositories?,
    granting: Boolean,
    busy: Boolean,
    onGrant: () -> Unit,
    onInstall: () -> Unit,
) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onGrant, enabled = !busy) {
            GitHubMark(18.dp)
            Text(
                stringResource(
                    when {
                        granting -> R.string.repo_granting
                        granted == null -> R.string.repo_grant
                        else -> R.string.repo_regrant
                    },
                ),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (granted != null &&
            GitHubAuthorization.installUrl(BuildConfig.GITHUB_APP_NAME) != null
        ) {
            TextButton(onClick = onInstall) { Text(stringResource(R.string.repo_install)) }
        }
        granted?.let {
            Text(
                stringResource(
                    when {
                        it.truncated -> R.string.repo_grant_truncated
                        it.items.isEmpty() -> R.string.repo_grant_empty
                        else -> R.string.repo_grant_done
                    },
                    it.items.size,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
