package io.wid.dearby.entities.project

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** 세기 화면 상태: 소문자 이름 → 센 결과, 세는 중인 소문자 이름, 마지막 세기가 실패했으면 그 까닭 */
data class ContributionState(
    val results: Map<String, ContributionCount> = emptyMap(),
    val pending: Set<String> = emptySet(),
    val failure: Throwable? = null,
)

/**
 * 폼에서 센 GitHub 기여 수(서버 profile.md "GitHub 기여 수"). 저장소를 넣을 때와 다시 세기를 누를 때만 부른다(사용자마다 10분에 5번).
 * 서버가 센 숫자를 기록해 두었다가 프로젝트를 저장할 때 저장소에 붙이므로 결과는 화면에만 쓰고 저장 본문에는 넣지 않는다.
 * 부르는 중에 더 넣은 저장소는 큐에 두었다가 끝나면 이어서(10개씩) 센다. 실패하면 큐를 버리고 자동으로 다시 부르지 않는다.
 * 실패해도 저장은 막지 않는다: 저장하기 전에 [settled]로 세는 중인 요청을 잠깐 기다리면 숫자가 저장에 붙는다.
 * 한 스레드(메인)에서만 부른다. [request]는 한 번에 최대 10개의 이름을 받아 보낸 순서의 결과를 돌려준다
 */
class ContributionCounter(
    private val scope: CoroutineScope,
    private val request: suspend (List<String>) -> List<ContributionCount>,
) {
    private val _state = MutableStateFlow(ContributionState())
    val state: StateFlow<ContributionState> = _state.asStateFlow()

    private val queue = ArrayDeque<String>()
    private var running: Job? = null

    private fun key(fullName: String) = fullName.lowercase()

    /** 저장소를 넣을 때: 이 폼에서 아직 세지 않았고 세는 중도 아닌 이름만 */
    fun count(fullNames: List<String>) {
        val fresh = fullNames.distinctBy(::key).filter {
            key(it) !in _state.value.results && key(it) !in _state.value.pending
        }
        if (fresh.isEmpty()) return
        queue += fresh
        _state.value = _state.value.copy(pending = _state.value.pending + fresh.map(::key))
        pump()
    }

    /** 얻지 못한 칸이 있어 다시 센다(결과가 있어도 다시 부른다) */
    fun recount(fullNames: List<String>) {
        _state.value =
            _state.value.copy(results = _state.value.results - fullNames.map(::key).toSet())
        count(fullNames)
    }

    private fun pump() {
        if (running != null || queue.isEmpty()) return
        val batch = List(minOf(queue.size, MAX_BATCH)) { queue.removeFirst() }
        _state.value = _state.value.copy(failure = null)
        running = scope.launch {
            var failed = false
            try {
                val items = request(batch)
                _state.value = _state.value.copy(
                    results = _state.value.results + items.associateBy { key(it.fullName) },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
                _state.value = _state.value.copy(failure = e)
            } finally {
                val dropped = if (failed) queue.toList().also { queue.clear() } else emptyList()
                _state.value = _state.value.copy(
                    pending = _state.value.pending - (batch + dropped).map(::key).toSet(),
                )
                running = null
            }
            if (!failed) pump()
        }
    }

    /** 세는 중인 요청이 모두 끝나기를 [limitMillis]까지 기다린다(실패도 끝난 것). 넘으면 그냥 돌아온다: 서버 기록이 7일 남아 다음 저장에 붙는다 */
    suspend fun settled(limitMillis: Long) {
        withTimeoutOrNull(limitMillis) {
            while (true) (running ?: break).join()
        }
    }

    /** 시트가 닫힐 때: 아직 보내지 않은 것은 버리고 가는 중인 요청은 취소한다 */
    fun cancel() {
        _state.value = _state.value.copy(pending = _state.value.pending - queue.map(::key).toSet())
        queue.clear()
        running?.cancel()
    }

    /** 시트를 닫고 다시 열 때: 받아 둔 결과까지 모두 비운다 */
    fun reset() {
        cancel()
        _state.value = ContributionState()
    }

    private companion object {
        const val MAX_BATCH = 10
    }
}
