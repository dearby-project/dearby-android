package io.wid.dearby.features.editproject

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.project.CatalogState
import io.wid.dearby.entities.project.GitHubRepositoryCatalog
import io.wid.dearby.entities.project.GitHubStep
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.entities.project.ProjectLimits
import io.wid.dearby.entities.project.isDisconnected
import io.wid.dearby.entities.project.toGitHubFailure
import io.wid.dearby.shared.lib.singleLine
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val MANUAL_NAME = "manualName"
private const val QUERY = "query"
private const val CHOSEN = "chosen"

/**
 * 저장소 추가 시트의 입력(직접 입력 · 검색 · 고른 것)과 공개 저장소 목록. 입력은 [SavedStateHandle]에 두어 프로세스가 다시 만들어져도
 * 남기고(고른 이름은 줄바꿈으로 이은 문자열), 목록은 모델이 쥐어 회전해도 다시 받지 않는다. 시트는 프로젝트 시트 안에서 조건부로 그려져
 * 이 모델이 시트보다 오래 사므로, 시트가 닫힐 때([reset]) 입력과 목록, 받던 요청을 비운다
 */
class RepositoryAddViewModel(
    private val saved: SavedStateHandle,
    api: ProjectApi,
    private val github: GitHubController,
) : ViewModel() {
    private val running = mutableSetOf<Job>()
    private val catalog = GitHubRepositoryCatalog { api.publicRepositories(it) }
    private val chosenState = MutableStateFlow(
        saved.get<String>(CHOSEN)?.split('\n')?.filter(String::isNotEmpty).orEmpty(),
    )

    // 입력 칸 값은 연산자를 거치지 않고 StateFlow 그대로 내보낸다
    val manualName: StateFlow<String> = saved.getStateFlow(MANUAL_NAME, "")
    val query: StateFlow<String> = saved.getStateFlow(QUERY, "")
    val chosen: StateFlow<List<String>> = chosenState.asStateFlow()
    val catalogState: StateFlow<CatalogState> = catalog.state

    init {
        // 지난번 실패가 남아 있으면 지우고 시작한다
        github.failureShown()
        // 다른 곳에서 GitHub를 끊었다: 프로필을 다시 받아 버튼이 "연결하고 가져오기"가 되게 한다
        viewModelScope.launch {
            catalog.state.map { it.firstError }.distinctUntilChanged().collect {
                if (it?.toGitHubFailure(GitHubStep.List)?.isDisconnected() == true) {
                    github.noteDisconnected()
                }
            }
        }
    }

    fun onManualNameChange(text: String) {
        saved[MANUAL_NAME] = text.singleLine(ProjectLimits.REPOSITORY_INPUT)
    }

    fun onQueryChange(text: String) {
        saved[QUERY] = text.singleLine(ProjectLimits.REPOSITORY_INPUT)
    }

    fun onToggle(fullName: String) {
        val now = chosenState.value
        val next = if (fullName in now) now - fullName else now + fullName
        saved[CHOSEN] = next.joinToString("\n")
        chosenState.value = next
    }

    fun loadFirst() = track { catalog.loadFirst() }

    fun retryFirst() = track { catalog.retryFirst() }

    fun loadNext() = track { catalog.loadNext() }

    fun reset() {
        running.toList().forEach(Job::cancel)
        saved[MANUAL_NAME] = ""
        saved[QUERY] = ""
        saved[CHOSEN] = ""
        chosenState.value = emptyList()
        catalog.reset()
        github.failureShown()
    }

    // 받던 요청을 [reset]에서 멈출 수 있게 쥔다
    private fun track(block: suspend () -> Unit) {
        val job = viewModelScope.launch { block() }
        running += job
        job.invokeOnCompletion { running -= job }
    }
}
