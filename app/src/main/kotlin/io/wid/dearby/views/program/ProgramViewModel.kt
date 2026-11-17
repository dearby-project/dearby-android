package io.wid.dearby.views.program

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.ActivityApi
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.follow.FollowApi
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramApi
import io.wid.dearby.features.follow.FollowFields
import io.wid.dearby.features.follow.FollowOutcome
import io.wid.dearby.features.follow.toggleFollow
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

data class ProgramUiState(
    val head: DetailState<Program> = DetailState.Loading,
    /** 프로그램의 활동(`GET /v1/activities?programId=`): 서버가 모집 중 → 모집 예정 → 지난 활동 순으로 이어 준다 */
    val activities: PagedFeed.State<ActivitySummary> = PagedFeed.State(),
    val refreshing: Boolean = false,
    /** 팔로우 단추를 누른 요청이 가는 중(그동안 다시 누르지 못한다) */
    val followBusy: Boolean = false,
)

/**
 * 프로그램 화면(시안 ⑤ ⑥) 하나를 불러온다. 머리와 활동은 로그인 없이 병렬로 받고, 활동은 서버 순서 그대로 100개씩 이어 받는다.
 * 받은 것이 있으면 새로 고침이 실패해도 그대로 둔다. 회전해도 받은 것은 남는다
 */
class ProgramViewModel(
    private val programId: String,
    private val programs: ProgramApi,
    activities: ActivityApi,
    private val follows: FollowApi,
    private val requireSignIn: suspend () -> Boolean,
) : ViewModel() {
    private val head = MutableStateFlow<DetailState<Program>>(DetailState.Loading)
    private val refreshing = MutableStateFlow(false)
    private val followBusy = MutableStateFlow(false)
    val activityFeed = PagedFeed(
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
        combine(head, activityFeed.state, refreshing, followBusy, ::ProgramUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgramUiState())

    init {
        if (isUuid(programId)) {
            loadHead()
            activityFeed.refresh()
        } else {
            head.value = DetailState.NotFound
        }
    }

    fun loadHead(): Job = viewModelScope.launch { head.load { programs.get(programId) } }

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
                    reload = { programs.get(programId) },
                    fields = { FollowFields(it.followerCount, it.following) },
                    withFields = { program, f ->
                        program.copy(followerCount = f.followerCount, following = f.following)
                    },
                    follow = { follows.followProgram(programId) },
                    unfollow = { follows.unfollowProgram(programId) },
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

    /** 아래로 당겨 머리와 활동을 다시 받는다 */
    fun refresh() {
        if (refreshing.value || !isUuid(programId)) return
        refreshing.value = true
        val jobs = listOf(loadHead(), activityFeed.refresh())
        viewModelScope.launch {
            try {
                jobs.joinAll()
            } finally {
                refreshing.value = false
            }
        }
    }

    private companion object {
        const val ACTIVITY_PAGE_SIZE = 100
    }
}
