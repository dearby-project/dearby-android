package io.wid.dearby.shared.lib

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 쪽 하나. [totalCount]는 쪽과 관계없는 전체 수다 */
data class FeedPage<T>(val items: List<T>, val totalCount: Int)

/**
 * 서버가 순서를 정한 목록 하나를 쪽(`page` 0부터)으로 이어 받는다. 순서는 서버 그대로 두고, 쪽 사이에 항목이 옮겨 겹칠 수 있어
 * [key]로 중복을 거른다. 더 있는지는 받은 수와 [FeedPage.totalCount]로 정한다(받은 쪽이 비면 더 없는 것으로 본다).
 *
 * * 처음 받기가 실패하면 [Phase.Failed], 이미 받은 목록이 있으면 새로 고침이 실패해도 그대로 둔다
 * * 이어 받기가 실패하면 [More.Failed]로 두고 자동으로 다시 하지 않는다(사용자가 눌러 [loadMore]를 부른다)
 * * 새로 고침이 시작되면 늦게 오는 이전 답은 버린다(세대 번호)
 *
 * 요청은 [scope]에서 하고 기다리는 쪽이 취소돼도 끝까지 간다. 상태는 [scope]의 한 스레드(메인)에서만 건드린다
 */
class PagedFeed<T>(
    private val scope: CoroutineScope,
    private val pageSize: Int,
    private val key: (T) -> Any,
    private val fetch: suspend (page: Int) -> FeedPage<T>,
) {
    enum class Phase { Loading, Loaded, Failed }

    enum class More { Idle, Loading, Failed }

    data class State<T>(
        val phase: Phase = Phase.Loading,
        val items: List<T> = emptyList(),
        val totalCount: Int = 0,
        val more: More = More.Idle,
        /** 처음 받기가 실패한 까닭([phase]가 [Phase.Failed]일 때만) */
        val error: Throwable? = null,
    ) {
        val hasMore: Boolean get() = items.size < totalCount
    }

    private val _state = MutableStateFlow(State<T>())
    val state: StateFlow<State<T>> = _state.asStateFlow()
    private var generation = 0

    /** 처음부터 다시 받는다. 받은 목록이 있으면 받는 동안 그대로 둔다 */
    fun refresh(): Job {
        val started = ++generation
        _state.update {
            if (it.phase == Phase.Loaded) {
                it.copy(more = More.Idle)
            } else {
                State(phase = Phase.Loading)
            }
        }
        return scope.launch {
            val result = attempt(0)
            if (started != generation) return@launch
            result.fold(
                onSuccess = { page ->
                    _state.value = State(
                        phase = Phase.Loaded,
                        items = page.items.distinctBy(key),
                        totalCount = page.totalCount,
                    )
                },
                onFailure = { error ->
                    _state.update {
                        if (it.phase == Phase.Loaded) it else State(Phase.Failed, error = error)
                    }
                },
            )
        }
    }

    /** 목록 끝에서 다음 쪽을 이어 받는다. 받는 중이거나 실패 표시가 남아 있거나 더 없으면 하지 않는다 */
    fun loadMore() {
        val current = _state.value
        if (current.phase != Phase.Loaded || !current.hasMore || current.more != More.Idle) return
        _state.update { it.copy(more = More.Loading) }
        val started = generation
        scope.launch {
            val result = attempt(current.items.size / pageSize)
            if (started != generation) return@launch
            result.fold(
                onSuccess = { page ->
                    _state.update {
                        val seen = it.items.mapTo(HashSet(), key)
                        val added = page.items.filter { item -> seen.add(key(item)) }
                        it.copy(
                            items = it.items + added,
                            // 받은 쪽이 비었으면 그 사이 줄어든 것이라 더 없는 것으로 본다
                            totalCount =
                            if (page.items.isEmpty()) it.items.size else page.totalCount,
                            more = More.Idle,
                        )
                    }
                },
                onFailure = { _state.update { it.copy(more = More.Failed) } },
            )
        }
    }

    /** 이어 받기 실패 줄을 눌렀을 때 */
    fun retryLoadMore() {
        if (_state.value.more != More.Failed) return
        _state.update { it.copy(more = More.Idle) }
        loadMore()
    }

    private suspend fun attempt(page: Int): Result<FeedPage<T>> = try {
        Result.success(fetch(page))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
