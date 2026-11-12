package io.wid.dearby.views.program

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.ActivityApi
import io.wid.dearby.entities.activity.ActivityFailure
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.toActivityFailure
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramApi
import io.wid.dearby.shared.lib.FeedPage
import io.wid.dearby.shared.lib.PagedFeed
import io.wid.dearby.shared.lib.isUuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/** 프로그램 머리(`GET /v1/programs/{id}`)를 받은 상태 */
sealed interface ProgramHead {
    data object Loading : ProgramHead

    data class Loaded(val program: Program) : ProgramHead

    /** 없는 프로그램(404)이거나 id 모양이 틀리다(400) */
    data object NotFound : ProgramHead

    data class Failed(val failure: ActivityFailure) : ProgramHead
}

data class ProgramUiState(
    val head: ProgramHead = ProgramHead.Loading,
    /** 프로그램의 활동(`GET /v1/activities?programId=`): 서버가 모집 중 → 모집 예정 → 지난 활동 순으로 이어 준다 */
    val activities: PagedFeed.State<ActivitySummary> = PagedFeed.State(),
    val refreshing: Boolean = false,
)

/**
 * 프로그램 화면(시안 ⑤ ⑥) 하나를 불러온다. 머리와 활동은 로그인 없이 병렬로 받고, 활동은 서버 순서 그대로 100개씩 이어 받는다.
 * 받은 것이 있으면 새로 고침이 실패해도 그대로 둔다. 회전해도 받은 것은 남는다
 */
class ProgramViewModel(
    private val programId: String,
    private val programs: ProgramApi,
    activities: ActivityApi,
) : ViewModel() {
    private val head = MutableStateFlow<ProgramHead>(ProgramHead.Loading)
    private val refreshing = MutableStateFlow(false)
    private val feed = PagedFeed(
        scope = viewModelScope,
        pageSize = ACTIVITY_PAGE_SIZE,
        key = ActivitySummary::id,
    ) { page ->
        val received = activities.page(
            page = page,
            size = ACTIVITY_PAGE_SIZE,
            programId = programId,
        )
        FeedPage(received.items, received.totalCount)
    }

    val uiState: StateFlow<ProgramUiState> =
        combine(head, feed.state, refreshing, ::ProgramUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgramUiState())

    init {
        if (isUuid(programId)) {
            loadHead()
            feed.refresh()
        } else {
            head.value = ProgramHead.NotFound
        }
    }

    fun retryHead() {
        loadHead()
    }

    fun loadMoreActivities() = feed.loadMore()

    fun retryLoadMoreActivities() = feed.retryLoadMore()

    fun retryActivities() {
        feed.refresh()
    }

    /** 아래로 당겨 머리와 활동을 다시 받는다 */
    fun refresh() {
        if (refreshing.value || !isUuid(programId)) return
        refreshing.value = true
        val jobs = listOf(loadHead(), feed.refresh())
        viewModelScope.launch {
            try {
                jobs.joinAll()
            } finally {
                refreshing.value = false
            }
        }
    }

    private fun loadHead(): Job = viewModelScope.launch {
        if (head.value !is ProgramHead.Loaded) head.value = ProgramHead.Loading
        try {
            head.value = ProgramHead.Loaded(programs.get(programId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val failure = e.toActivityFailure()
            // 보이던 머리는 그대로 둔다
            if (head.value !is ProgramHead.Loaded) {
                head.value = if (failure == ActivityFailure.NotFound) {
                    ProgramHead.NotFound
                } else {
                    ProgramHead.Failed(failure)
                }
            }
        }
    }

    private companion object {
        const val ACTIVITY_PAGE_SIZE = 100
    }
}
