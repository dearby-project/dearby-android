package io.wid.dearby.views.organization

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.ActivityFailure
import io.wid.dearby.entities.activity.toActivityFailure
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.organization.OrganizationSummary
import io.wid.dearby.entities.program.ActivityCounts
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

/** 조직 머리(`GET /v1/organizations/{id}`)를 받은 상태 */
sealed interface OrganizationHead {
    data object Loading : OrganizationHead

    data class Loaded(val organization: Organization) : OrganizationHead

    /** 없거나 미확인인 조직(404)이거나 id 모양이 틀리다(400) */
    data object NotFound : OrganizationHead

    data class Failed(val failure: ActivityFailure) : OrganizationHead
}

data class OrganizationUiState(
    val head: OrganizationHead = OrganizationHead.Loading,
    /** 그 조직에 바로 딸린 프로그램(최근 활동 순) */
    val programs: PagedFeed.State<Program> = PagedFeed.State(),
    /** 개수 줄의 모집 중 · 지난 활동. 첫 쪽이 올 때까지 null이다(프로그램 전부의 합이고 쪽의 합이 아니다) */
    val counts: ActivityCounts? = null,
    /** 바로 아래 하위 조직 */
    val children: PagedFeed.State<OrganizationSummary> = PagedFeed.State(),
    val refreshing: Boolean = false,
)

/**
 * 조직 화면(시안 ⑦) 하나를 불러온다. 머리 · 프로그램 · 하위 조직은 로그인 없이 병렬로 받고, 두 목록은 서버 순서 그대로 20개씩 이어 받는다.
 * 받은 것이 있으면 새로 고침이 실패해도 그대로 둔다. 회전해도 받은 것은 남는다
 */
class OrganizationViewModel(
    private val organizationId: String,
    private val organizations: OrganizationApi,
    programs: ProgramApi,
) : ViewModel() {
    private val head = MutableStateFlow<OrganizationHead>(OrganizationHead.Loading)
    private val counts = MutableStateFlow<ActivityCounts?>(null)
    private val refreshing = MutableStateFlow(false)
    private val programFeed = PagedFeed(
        scope = viewModelScope,
        pageSize = ProgramApi.PAGE_SIZE,
        key = Program::id,
    ) { page ->
        val received = programs.organizationPrograms(organizationId, page)
        counts.value = received.activityCounts
        FeedPage(received.items, received.totalCount)
    }
    private val childFeed = PagedFeed(
        scope = viewModelScope,
        pageSize = OrganizationApi.PAGE_SIZE,
        key = OrganizationSummary::id,
    ) { page ->
        val received = organizations.children(organizationId, page)
        FeedPage(received.items, received.totalCount)
    }

    val uiState: StateFlow<OrganizationUiState> = combine(
        head,
        programFeed.state,
        counts,
        childFeed.state,
        refreshing,
        ::OrganizationUiState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OrganizationUiState())

    init {
        if (isUuid(organizationId)) {
            loadHead()
            programFeed.refresh()
            childFeed.refresh()
        } else {
            head.value = OrganizationHead.NotFound
        }
    }

    fun retryHead() {
        loadHead()
    }

    fun retryPrograms() {
        programFeed.refresh()
    }

    fun loadMorePrograms() = programFeed.loadMore()

    fun retryLoadMorePrograms() = programFeed.retryLoadMore()

    fun retryChildren() {
        childFeed.refresh()
    }

    fun loadMoreChildren() = childFeed.loadMore()

    fun retryLoadMoreChildren() = childFeed.retryLoadMore()

    /** 아래로 당겨 머리 · 프로그램 · 하위 조직을 다시 받는다 */
    fun refresh() {
        if (refreshing.value || !isUuid(organizationId)) return
        refreshing.value = true
        val jobs = listOf(loadHead(), programFeed.refresh(), childFeed.refresh())
        viewModelScope.launch {
            try {
                jobs.joinAll()
            } finally {
                refreshing.value = false
            }
        }
    }

    private fun loadHead(): Job = viewModelScope.launch {
        if (head.value !is OrganizationHead.Loaded) head.value = OrganizationHead.Loading
        try {
            head.value = OrganizationHead.Loaded(organizations.get(organizationId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val failure = e.toActivityFailure()
            // 보이던 머리는 그대로 둔다
            if (head.value !is OrganizationHead.Loaded) {
                head.value = if (failure == ActivityFailure.NotFound) {
                    OrganizationHead.NotFound
                } else {
                    OrganizationHead.Failed(failure)
                }
            }
        }
    }
}
