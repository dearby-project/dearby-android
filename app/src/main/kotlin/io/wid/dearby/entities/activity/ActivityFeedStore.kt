package io.wid.dearby.entities.activity

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

/** 공개 활동 목록 하나를 보이는 상태 */
data class ActivityFeedState(
    val phase: Phase = Phase.Idle,
    val items: List<ActivitySummary> = emptyList(),
    val more: More = More.Idle,
    /** 다음 쪽이 있을 수 있다(받은 쪽이 꽉 찼다) */
    val hasMore: Boolean = false,
    /** 처음 받기가 실패했을 때의 까닭([phase]가 [Phase.Failed]일 때만) */
    val failure: ActivityFailure? = null,
) {
    enum class Phase {
        /** 아직 묻지 않았다 */
        Idle,

        /** 처음 받는 중(보이는 목록이 없다) */
        Loading,

        Loaded,

        /** 처음 받기가 실패했다(보이던 목록이 있으면 실패해도 [Loaded]로 둔다) */
        Failed,
    }

    enum class More {
        Idle,
        Loading,

        /** 이어 받기가 실패했다. 자동으로 다시 하지 않고 사용자가 누르면 다시 한다 */
        Failed,
    }
}

/**
 * 공개 활동 목록 하나(`GET /v1/activities?recruitmentStatus=`, 로그인 없이). 홈의 "지원할 수 있는 활동"(Open)과
 * "모집 예정인 활동"(Upcoming)이 하나씩 가진다. 서버 순서를 그대로 두고 쪽(`page` 0부터, 20개)을 이어 붙인다. iOS `ActivityFeedStore`와 같은 규칙이다.
 *
 * * 새로 고침과 이어 받기는 세대 번호로 맞춘다: 새로 고침이 시작되면 늦게 오는 이전 답(이어 받기 포함)은 버린다
 * * 요청은 이 스토어의 [scope]에서 하고 기다리는 쪽이 취소돼도 끝까지 간다(당겨서 새로 고침이나 화면 전환이 요청을 끊지 않게)
 * * 보이던 목록은 새로 고침이 실패해도 그대로 둔다
 * * 쪽을 넘기는 사이 분이 바뀌면 활동이 다른 묶음으로 옮겨 겹칠 수 있다(서버 문서)고 해서 id로 중복을 거른다.
 *   더 있는지는 `totalCount`가 아니라 받은 쪽이 꽉 찼는지로 정한다(중복을 거르면 개수가 어긋난다)
 *
 * 상태와 세대 번호는 [scope]의 한 스레드(메인)에서만 건드린다
 */
class ActivityFeedStore(
    private val activities: ActivityApi,
    val status: RecruitmentStatus,
    private val scope: CoroutineScope,
    private val now: () -> Instant = Instant::now,
) {
    private val _state = MutableStateFlow(ActivityFeedState())
    val state: StateFlow<ActivityFeedState> = _state.asStateFlow()

    private var generation = 0
    private var nextPage = 0
    private var refreshing = false
    private var loadedAt: Instant? = null

    /** 보이는 목록에서 id로 찾는다(상세가 목록의 요약으로 머리를 먼저 그린다) */
    fun find(id: String): ActivitySummary? = _state.value.items.firstOrNull { it.id == id }

    /** 화면이 나타날 때: 처음이거나 실패했거나 오래됐을 때만 받는다(상세에서 돌아올 때마다 목록 순서가 바뀌지 않게) */
    suspend fun loadIfNeeded() {
        if (refreshing) return
        val s = _state.value
        when (s.phase) {
            ActivityFeedState.Phase.Loading -> return

            ActivityFeedState.Phase.Idle, ActivityFeedState.Phase.Failed -> Unit

            ActivityFeedState.Phase.Loaded -> {
                val at = loadedAt ?: return
                if (Duration.between(at, now()) <= STALE_AFTER) return
            }
        }
        refresh()
    }

    /**
     * 처음부터 다시 받는다. 실패했으면 false(다른 새로 고침이 이어받아 이 답을 버린 경우는 true).
     * 부른 쪽이 취소돼도 요청과 반영은 끝까지 간다
     */
    suspend fun refresh(): Boolean {
        generation++
        val started = generation
        refreshing = true
        _state.update {
            it.copy(
                more = ActivityFeedState.More.Idle,
                phase = if (it.items.isEmpty()) ActivityFeedState.Phase.Loading else it.phase,
            )
        }
        return scope.async {
            val result = fetch(0)
            if (started != generation) return@async true
            refreshing = false
            result.fold(
                onSuccess = { page ->
                    nextPage = 1
                    loadedAt = now()
                    _state.value = ActivityFeedState(
                        phase = ActivityFeedState.Phase.Loaded,
                        items = unique(page.items, emptySet()),
                        hasMore = page.items.size >= ActivityApi.PAGE_SIZE,
                    )
                    true
                },
                onFailure = { error ->
                    // 보이던 목록은 그대로 둔다
                    _state.update {
                        if (it.items.isEmpty()) {
                            it.copy(
                                phase = ActivityFeedState.Phase.Failed,
                                failure = error.toActivityFailure(),
                            )
                        } else {
                            it
                        }
                    }
                    false
                },
            )
        }.await()
    }

    /**
     * 목록 끝에 닿으면 다음 쪽을 이어 받는다. 새로 고침 중이거나 이미 받는 중이거나 실패 표시가 남아 있으면 하지 않는다.
     * 받은 쪽이 전부 이미 있는 활동이면(쪽 사이에서 옮겨 겹침) 새 행이 안 생겨 끝 행이 다시 나타나지 않으니 바로 다음 쪽을 이어 받는다
     */
    fun loadMore() {
        val s = _state.value
        if (s.phase != ActivityFeedState.Phase.Loaded || !s.hasMore ||
            s.more != ActivityFeedState.More.Idle || refreshing
        ) {
            return
        }
        _state.update { it.copy(more = ActivityFeedState.More.Loading) }
        val started = generation
        scope.launch {
            repeat(MAX_PAGES_PER_LOAD_MORE) {
                val page = nextPage
                val result = fetch(page)
                if (started != generation) return@launch
                val received = result.getOrNull()
                if (received == null) {
                    _state.update { it.copy(more = ActivityFeedState.More.Failed) }
                    return@launch
                }
                val seen = _state.value.items.mapTo(HashSet()) { it.id }
                val added = unique(received.items, seen)
                nextPage = page + 1
                val hasMore = received.items.size >= ActivityApi.PAGE_SIZE
                _state.update {
                    it.copy(
                        items = it.items + added,
                        hasMore = hasMore,
                        more = if (added.isNotEmpty() || !hasMore) {
                            ActivityFeedState.More.Idle
                        } else {
                            it.more
                        },
                    )
                }
                if (added.isNotEmpty() || !hasMore) return@launch
            }
            _state.update { it.copy(more = ActivityFeedState.More.Idle) }
        }
    }

    /** 이어 받기 실패 줄을 눌렀을 때 */
    fun retryLoadMore() {
        if (_state.value.more != ActivityFeedState.More.Failed) return
        _state.update { it.copy(more = ActivityFeedState.More.Idle) }
        loadMore()
    }

    private fun unique(
        items: List<ActivitySummary>,
        excluding: Set<String>,
    ): List<ActivitySummary> {
        val seen = HashSet(excluding)
        return items.filter { seen.add(it.id) }
    }

    private suspend fun fetch(page: Int): Result<ActivityPage> = try {
        Result.success(activities.page(status, page))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    companion object {
        /** 이만큼 지나면 화면이 다시 나타날 때 새로 받는다 */
        val STALE_AFTER: Duration = Duration.ofMinutes(5)

        /** 한 번의 이어 받기가 새 행 없이 넘길 수 있는 쪽 수 */
        const val MAX_PAGES_PER_LOAD_MORE = 3
    }
}
