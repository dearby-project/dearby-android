package io.wid.dearby.features.editproject

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import io.wid.dearby.entities.project.ProjectSaveFailure
import io.wid.dearby.entities.project.RelatedApp
import io.wid.dearby.entities.project.Repository
import io.wid.dearby.entities.project.YearMonth
import io.wid.dearby.entities.project.toGitHubFailure
import io.wid.dearby.shared.lib.singleLine
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// 초안은 회전 · 프로세스 재생성에도 남기려고 JSON 문자열로 저장한다. 기본값도 적어 복원 때 값이 달라지지 않게 한다
private val DraftJson = Json { encodeDefaults = true }

private const val OPENED = "opened"
private const val ORIGINAL_ID = "originalId"
private const val BASELINE = "baseline"
private const val DRAFT = "draft"

// 저장 전에 세는 중인 기여 수 요청을 기다리는 상한(넘으면 그냥 저장한다. 센 숫자는 서버가 7일 기록해 다음 저장에 붙는다)
private const val COUNT_WAIT_MILLIS = 8_000L

data class ProjectSheetUiState(
    val editing: Boolean,
    val hasChanges: Boolean,
    val canSave: Boolean,
    /** 저장 · 지우기가 실패한 까닭(문장은 화면이 만든다). 폼을 고치면 지워진다 */
    val failure: ProjectSaveFailure?,
)

/**
 * 프로젝트 시트의 초안 · 기준 · 기여 수 세기 · 저장 · 지우기. 시트는 프로필 수정 화면 안에서 조건부로 그려져 이 모델이 시트보다 오래
 * 사므로, 시트를 열 때 [open]이 연 때의 프로젝트로 채우고(이미 열려 있으면 그대로) 닫힐 때 [reset]이 모두 비운다. 연 때의 프로젝트 id와
 * 기준 · 초안은 [SavedStateHandle]에 두어 회전 · 프로세스 재생성에도 남긴다
 */
class ProjectSheetViewModel(
    private val saved: SavedStateHandle,
    private val projects: MyProjectsStore,
    api: ProjectApi,
    private val github: GitHubController,
) : ViewModel() {
    // 시트가 저장 중 다른 곳에서 지워져도 비지 않게 연 때의 id를 쥔다(null이면 만들기)
    private val originalId =
        MutableStateFlow(saved.get<String>(ORIGINAL_ID)?.takeIf(String::isNotEmpty))
    private val baseline = MutableStateFlow(read(BASELINE) ?: ProjectDraft())
    private val counter = ContributionCounter(viewModelScope) { api.contributions(it) }
    private val draftState = MutableStateFlow(read(DRAFT) ?: baseline.value)
    private val failure = MutableStateFlow<ProjectSaveFailure?>(null)

    // 입력 칸 값은 연산자를 거치지 않고 StateFlow 그대로 내보낸다
    val draft: StateFlow<ProjectDraft> = draftState.asStateFlow()
    val counts: StateFlow<ContributionState> = counter.state
    val uiState: StateFlow<ProjectSheetUiState> = combine(
        draftState,
        counter.state,
        failure,
        baseline,
        originalId,
        ::derive,
    ).stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        derive(
            draftState.value,
            counter.state.value,
            failure.value,
            baseline.value,
            originalId.value,
        ),
    )

    init {
        // 기여 수를 세다 GitHub가 끊겨 있다고 답했다(다른 곳에서 끊음): 프로필을 다시 받아 연결 여부를 맞춘다
        viewModelScope.launch {
            counter.state.map { it.failure }.distinctUntilChanged().collect {
                if (it?.toGitHubFailure(GitHubStep.Count) == GitHubFailure.NotConnected) {
                    github.noteDisconnected()
                }
            }
        }
    }

    /** 시트를 열 때 연 때의 프로젝트(null이면 만들기)로 채운다. 이미 열려 있으면(회전 · 프로세스 재생성) 그대로 둔다 */
    fun open(original: Project?) {
        // 시트가 닫기를 거치지 않고 빠졌으면 OPENED가 남는다: 다른 프로젝트를 열 때는 새로 채운다
        if (saved.get<Boolean>(OPENED) == true &&
            saved.get<String>(ORIGINAL_ID) == original?.id.orEmpty()
        ) {
            return
        }
        val opened = original?.let(ProjectDraft::of) ?: ProjectDraft()
        saved[OPENED] = true
        saved[ORIGINAL_ID] = original?.id.orEmpty()
        saved[BASELINE] = DraftJson.encodeToString(opened)
        saved[DRAFT] = DraftJson.encodeToString(opened)
        originalId.value = original?.id
        baseline.value = opened
        draftState.value = opened
        failure.value = null
    }

    /** 시트가 닫힌다: 열 때 채운 값 · 세던 기여 수 · GitHub 권한 받기를 모두 비운다 */
    fun reset() {
        saved[OPENED] = false
        counter.reset()
        github.resetGrant()
        failure.value = null
    }

    fun onNameChange(name: String) = edit { it.copy(name = name.singleLine(ProjectLimits.NAME)) }

    fun onInProgressChange(inProgress: Boolean) = edit {
        it.copy(to = if (inProgress) null else maxOf(it.from, YearMonth.current()))
    }

    fun onFromPicked(from: YearMonth) = edit { it.copy(from = from) }

    fun onToPicked(to: YearMonth) = edit { it.copy(to = to) }

    fun onAppAdded(app: RelatedApp) = edit { it.copy(relatedApps = it.relatedApps + app) }

    fun onAppRemoved(url: String) = edit {
        it.copy(relatedApps = it.relatedApps.filterNot { app -> app.url == url })
    }

    fun onRepositoryRemoved(fullName: String) = edit {
        it.copy(repositories = it.repositories.filterNot { repo -> repo.fullName == fullName })
    }

    /** 이미 넣은 것은 거르고 남는 칸만큼 넣는다. GitHub가 연결돼 있으면 넣은 저장소의 기여 수를 센다 */
    fun onRepositoriesAdded(names: List<String>, gitHubConnected: Boolean) {
        val current = draftState.value
        val added = current.repositories.map { it.fullName }
        val fresh = names.distinctBy { it.lowercase() }
            .filter { !ProjectInput.isRepositoryAdded(it, added) }
        val room = (ProjectLimits.ITEMS - current.repositories.size).coerceAtLeast(0)
        val taken = fresh.take(room)
        edit { it.copy(repositories = it.repositories + taken.map(::Repository)) }
        if (gitHubConnected) counter.count(taken)
    }

    fun recount(fullNames: List<String>) = counter.recount(fullNames)

    // 저장 · 지우기 요청. 화면(EntrySheetFrame 스코프)이 아니라 모델 스코프에서 돌려 회전해도 끊기지 않는다
    private var inFlight: Deferred<Boolean>? = null

    /** 저장한다. 세는 중이면 끝나기를 기다린다: 서버가 센 기록이 있어야 저장할 때 숫자가 붙는다(실패해도 저장한다) */
    suspend fun submit(): Boolean = request {
        val toSave = draftState.value
        counter.settled(COUNT_WAIT_MILLIS)
        projects.runProjectSave({ failure.value = it }) {
            failure.value = null
            save(toSave, originalId.value)
        }
    }

    suspend fun remove(): Boolean = request {
        projects.runProjectSave({ failure.value = it }) {
            failure.value = null
            originalId.value?.let { delete(it) }
        }
    }

    /** 화면이 다시 만들어졌을 때 가는 중이던 요청이 있으면 끝나기를 기다려 성공 여부를 돌려준다(없으면 null) */
    suspend fun awaitInFlight(): Boolean? = inFlight?.await()

    // 가는 중에 다시 부르면 두 번째 요청은 보내지 않고 false다(중복 생성을 막는다)
    private suspend fun request(block: suspend () -> Boolean): Boolean {
        if (inFlight != null) return false
        val work = viewModelScope.async { block() }
        inFlight = work
        work.invokeOnCompletion { inFlight = null }
        return work.await()
    }

    /** 컴포지션에서 빠졌다(닫기 · 로그아웃 등): 세던 요청을 멈춘다. 받은 결과는 남는다 */
    fun stopCounting() = counter.cancel()

    private fun edit(change: (ProjectDraft) -> ProjectDraft) {
        val next = change(draftState.value)
        saved[DRAFT] = DraftJson.encodeToString(next)
        draftState.value = next
        failure.value = null
    }

    private fun read(key: String): ProjectDraft? = saved.get<String>(key)?.let {
        runCatching { DraftJson.decodeFromString<ProjectDraft>(it) }.getOrNull()
    }

    private fun derive(
        draft: ProjectDraft,
        counts: ContributionState,
        failure: ProjectSaveFailure?,
        baseline: ProjectDraft,
        originalId: String?,
    ): ProjectSheetUiState {
        val editing = originalId != null
        val hasChanges = draft != baseline ||
            draft.repositories.any { counts.results[it.fullName.lowercase()]?.hasAnyCount == true }
        return ProjectSheetUiState(
            editing = editing,
            hasChanges = hasChanges,
            canSave = draft.isValid && (hasChanges || !editing),
            failure = failure,
        )
    }
}
