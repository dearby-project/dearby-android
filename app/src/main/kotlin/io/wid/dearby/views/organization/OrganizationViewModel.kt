package io.wid.dearby.views.organization

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.DiscoverApi
import io.wid.dearby.entities.activity.DiscoverPage
import io.wid.dearby.entities.follow.FollowApi
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.program.ActivityCounts
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramApi
import io.wid.dearby.entities.region.RegionFilter
import io.wid.dearby.entities.region.RegionQuery
import io.wid.dearby.features.follow.FollowFields
import io.wid.dearby.features.follow.FollowOutcome
import io.wid.dearby.features.follow.toggleFollow
import io.wid.dearby.shared.lib.DetailState
import io.wid.dearby.shared.lib.FeedPage
import io.wid.dearby.shared.lib.PagedFeed
import io.wid.dearby.shared.lib.isUuid
import io.wid.dearby.shared.lib.load
import kotlinx.coroutines.CancellationException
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
    /** 팔로우 단추를 누른 요청이 가는 중(그동안 다시 누르지 못한다) */
    val followBusy: Boolean = false,
    /** "주변 활동": 이 조직의 좌표에서 반경 10km 안의 활동 처음 몇 줄(가까운 순). 받는 중 · 실패 · 조직 위치를 모를 때 · 없을 때는 비어 그리지 않는다 */
    val nearby: List<ActivitySummary> = emptyList(),
    /** "주변 활동"에 보인 줄보다 더 있다("모두"로 전체를 연다) */
    val nearbyMore: Boolean = false,
)

/**
 * 조직 화면(시안 ⑦) 하나를 불러온다. 머리 · 프로그램 · 하위 조직은 로그인 없이 병렬로 받고, 두 목록은 서버 순서 그대로 20개씩 이어 받는다.
 * 받은 것이 있으면 새로 고침이 실패해도 그대로 둔다. 회전해도 받은 것은 남는다
 */
class OrganizationViewModel(
    private val organizationId: String,
    private val organizations: OrganizationApi,
    private val discover: DiscoverApi,
    private val programs: ProgramApi,
    private val follows: FollowApi,
    private val requireSignIn: suspend () -> Boolean,
) : ViewModel() {
    private val head = MutableStateFlow<DetailState<Organization>>(DetailState.Loading)
    private val counts = MutableStateFlow<ActivityCounts?>(null)
    private val refreshing = MutableStateFlow(false)
    private val registered = MutableStateFlow<DetailState<List<Program>>>(DetailState.Loading)
    private val followBusy = MutableStateFlow(false)
    private val nearby = MutableStateFlow<DiscoverPage?>(null)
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
        followBusy,
        nearby,
    ) { state, registered, busy, near ->
        state.copy(
            registered = registered,
            followBusy = busy,
            nearby = near?.items.orEmpty(),
            nearbyMore =
            near != null && (near.totalCount > near.items.size || near.nextCursor != null),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OrganizationUiState())

    init {
        if (isUuid(organizationId)) {
            loadHead()
            programFeed.refresh()
            childFeed.refresh()
            loadRegistered()
            loadNearby()
        } else {
            head.value = DetailState.NotFound
        }
    }

    fun loadHead(): Job = viewModelScope.launch { head.load { organizations.get(organizationId) } }

    /**
     * 주변 활동: 좌표를 모르는 조직이면 서버가 400 `ORGANIZATION_LOCATION_UNKNOWN`으로 답하고, 그때와 그 밖의 실패 · 빈 목록에서는
     * 묶음을 그리지 않는다(계약 "조직 페이지")
     */
    fun loadNearby(): Job = viewModelScope.launch {
        nearby.value = try {
            discover.activitiesIn(
                RegionQuery(RegionFilter.Organization(organizationId)),
                size = DiscoverApi.PREVIEW_SIZE,
                includePast = false,
            ).takeIf { it.items.isNotEmpty() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun loadRegistered(): Job = viewModelScope.launch {
        registered.load { programs.registeredPrograms(organizationId) }
    }

    /** 로그인하거나 로그아웃했다: 머리의 `following`을 다시 받는다(팔로우 단추를 누르는 중이면 그 흐름이 직접 받는다) */
    fun onSessionChanged() {
        if (!followBusy.value) loadHead()
    }

    /**
     * 팔로우 단추: 누르면 바로 바꾸고 실패하면 되돌린다(로그인하지 않았으면 로그인부터). 실패하면 [onFailed]를 부른다(취소하지 못했으면 true)
     */
    fun toggleFollow(onFailed: (unfollow: Boolean) -> Unit) {
        if (followBusy.value) return
        followBusy.value = true
        viewModelScope.launch {
            try {
                val outcome = head.toggleFollow(
                    requireSignIn = requireSignIn,
                    reload = { organizations.get(organizationId) },
                    fields = { FollowFields(it.followerCount, it.following) },
                    withFields = { organization, f ->
                        organization.copy(followerCount = f.followerCount, following = f.following)
                    },
                    follow = { follows.followOrganization(organizationId) },
                    unfollow = { follows.unfollowOrganization(organizationId) },
                )
                when (outcome) {
                    FollowOutcome.FollowFailed -> onFailed(false)
                    FollowOutcome.UnfollowFailed -> onFailed(true)
                    else -> Unit
                }
            } finally {
                followBusy.value = false
            }
        }
    }

    /** 아래로 당겨 머리 · 프로그램 · 하위 조직을 다시 받는다 */
    fun refresh() {
        if (refreshing.value || !isUuid(organizationId)) return
        refreshing.value = true
        val jobs = listOf(
            loadHead(),
            programFeed.refresh(),
            childFeed.refresh(),
            loadRegistered(),
            loadNearby(),
        )
        viewModelScope.launch {
            try {
                jobs.joinAll()
            } finally {
                refreshing.value = false
            }
        }
    }
}
