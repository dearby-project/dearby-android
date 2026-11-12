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
 * [key]로 중복을 거른다. 다음 쪽 번호는 직접 세고, 더 있는지는 받은 쪽이 꽉 찼는지로 정한다(중복을 거르면 받은 수와
 * [FeedPage.totalCount]가 어긋나 같은 쪽을 되풀이해 받게 된다. 전체 수는 보여 주는 용도다).
 *
 * * 처음 받기가 실패하면 [Phase.Failed], 이미 받은 목록이 있으면 새로 고침이 실패해도 그대로 둔다
 * * 이어 받기가 실패하면 [More.Failed]로 두고 자동으로 다시 하지 않는다(사용자가 눌러 [loadMore]를 다시 부른다)
 * * 새로 고침이 시작되면 늦게 오는 이전 답은 버린다(세대 번호). 새로 고치는 동안에는 이어 받지 않는다
 *   (그 사이 시작한 이어 받기가 새 목록 뒤에 엉뚱한 쪽을 붙이지 않게)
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
        /** 다음에 받을 쪽 번호 */
        val nextPage: Int = 0,
        /** 다음 쪽이 있을 수 있다(받은 쪽이 꽉 찼다) */
        val hasMore: Boolean = false,
        val more: More = More.Idle,
        /** 처음 받기가 실패한 까닭([phase]가 [Phase.Failed]일 때만) */
        val error: Throwable? = null,
    )

    private val _state = MutableStateFlow(State<T>())
    val state: StateFlow<State<T>> = _state.asStateFlow()
    private var generation = 0
    private var refreshing = false

    /** 처음부터 다시 받는다. 받은 목록이 있으면 받는 동안 그대로 둔다 */
    fun refresh(): Job {
        val started = ++generation
        refreshing = true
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
            refreshing = false
            result.fold(
                onSuccess = { page ->
                    _state.value = State(
                        phase = Phase.Loaded,
                        items = page.items.distinctBy(key),
                        totalCount = page.totalCount,
                        nextPage = 1,
                        hasMore = page.items.size >= pageSize,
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

    /** 목록 끝에서 다음 쪽을 이어 받는다. 받는 중이거나 더 없으면 하지 않는다(이어 받기가 실패한 뒤에는 다시 한다) */
    fun loadMore() {
        val current = _state.value
        if (refreshing || current.phase != Phase.Loaded || !current.hasMore ||
            current.more == More.Loading
        ) {
            return
        }
        _state.update { it.copy(more = More.Loading) }
        val started = generation
        scope.launch {
            val result = attempt(current.nextPage)
            if (started != generation) return@launch
            result.fold(
                onSuccess = { page ->
                    _state.update {
                        val seen = it.items.mapTo(HashSet(), key)
                        val added = page.items.filter { item -> seen.add(key(item)) }
                        it.copy(
                            items = it.items + added,
                            totalCount = page.totalCount,
                            nextPage = current.nextPage + 1,
                            hasMore = page.items.size >= pageSize,
                            more = More.Idle,
                        )
                    }
                },
                onFailure = { _state.update { it.copy(more = More.Failed) } },
            )
        }
    }

    private suspend fun attempt(page: Int): Result<FeedPage<T>> = try {
        Result.success(fetch(page))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
