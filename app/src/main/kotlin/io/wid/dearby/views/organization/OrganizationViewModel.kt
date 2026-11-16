package io.wid.dearby.views.organization

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.program.ActivityCounts
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramApi
import io.wid.dearby.shared.lib.DetailState
import io.wid.dearby.shared.lib.FeedPage
import io.wid.dearby.shared.lib.PagedFeed
import io.wid.dearby.shared.lib.isUuid
import io.wid.dearby.shared.lib.load
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

data class OrganizationUiState(
    val head: DetailState<Organization> = DetailState.Loading,
    /** 그 조직에 바로 딸린 프로그램(최근 활동 순) */
    val programs: PagedFeed.State<Program> = PagedFeed.State(),
    /** 개수 줄의 모집 중 · 지난 활동. 첫 쪽이 올 때까지 null이다(프로그램 전부의 합이고 쪽의 합이 아니다) */
    val counts: ActivityCounts? = null,
    /** 바로 아래 하위 조직 */
    val children: PagedFeed.State<Organization> = PagedFeed.State(),
    val refreshing: Boolean = false,
    /** 이 조직과 하위 조직에 소속 회원이 등록한 프로그램(등록 순) */
    val registered: DetailState<List<Program>> = DetailState.Loading,
)

/**
 * 조직 화면(시안 ⑦) 하나를 불러온다. 머리 · 프로그램 · 하위 조직은 로그인 없이 병렬로 받고, 두 목록은 서버 순서 그대로 20개씩 이어 받는다.
 * 받은 것이 있으면 새로 고침이 실패해도 그대로 둔다. 회전해도 받은 것은 남는다
 */
class OrganizationViewModel(
    private val organizationId: String,
    private val organizations: OrganizationApi,
    private val programs: ProgramApi,
) : ViewModel() {
    private val head = MutableStateFlow<DetailState<Organization>>(DetailState.Loading)
    private val counts = MutableStateFlow<ActivityCounts?>(null)
    private val refreshing = MutableStateFlow(false)
    private val registered = MutableStateFlow<DetailState<List<Program>>>(DetailState.Loading)
    val programFeed = PagedFeed(
        scope = viewModelScope,
        pageSize = ProgramApi.PAGE_SIZE,
        key = Program::id,
    ) { page ->
        val received = programs.organizationPrograms(organizationId, page)
        counts.value = received.activityCounts
        FeedPage(received.items, received.totalCount)
    }
    val childFeed = PagedFeed(
        scope = viewModelScope,
        pageSize = OrganizationApi.PAGE_SIZE,
        key = Organization::id,
    ) { page ->
        val received = organizations.children(organizationId, page)
        FeedPage(received.items, received.totalCount)
    }

    val uiState: StateFlow<OrganizationUiState> = combine(
        combine(
            head,
            programFeed.state,
            counts,
            childFeed.state,
            refreshing,
            ::OrganizationUiState,
        ),
        registered,
    ) { state, registered ->
        state.copy(registered = registered)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OrganizationUiState())

    init {
        if (isUuid(organizationId)) {
            loadHead()
            programFeed.refresh()
            childFeed.refresh()
            loadRegistered()
        } else {
            head.value = DetailState.NotFound
        }
    }

    fun loadHead(): Job = viewModelScope.launch { head.load { organizations.get(organizationId) } }

    fun loadRegistered(): Job = viewModelScope.launch {
        registered.load { programs.registeredPrograms(organizationId) }
    }

    /** 아래로 당겨 머리 · 프로그램 · 하위 조직을 다시 받는다 */
    fun refresh() {
        if (refreshing.value || !isUuid(organizationId)) return
        refreshing.value = true
        val jobs = listOf(loadHead(), programFeed.refresh(), childFeed.refresh(), loadRegistered())
        viewModelScope.launch {
            try {
                jobs.joinAll()
            } finally {
                refreshing.value = false
            }
        }
    }
}
