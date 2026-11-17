package io.wid.dearby.entities.matchqueue

import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.isUuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class QueueLoad { Idle, Loading, Failed, Loaded }

/**
 * 맞춤 대기열의 앱 안 상태. [items]는 서버의 오늘 묶음이고, [generation]은 묶음을 새로 받을 때마다 늘어
 * 화면이 "반응하지 않은 첫 카드"에서 다시 열게 한다. [entered]는 진입 화면을 이미 지났는지다
 */
data class MatchQueueState(
    val load: QueueLoad = QueueLoad.Idle,
    val date: String = "",
    val items: List<QueueItem> = emptyList(),
    val personalized: Boolean = true,
    val entered: Boolean = false,
    val generation: Int = 0,
    /** 다음 묶음을 받았는데 고를 것이 하나도 없었는지 */
    val exhausted: Boolean = false,
    val refilling: Boolean = false,
    val refillFailed: Boolean = false,
) {
    val total: Int get() = items.size

    /** 본 수: 반응을 남긴 카드 수 */
    val seen: Int get() = items.count { it.seen }

    /** 이어 보기의 시작: 반응하지 않은 첫 카드, 없으면 끝 화면(`total`) */
    val start: Int get() = items.indexOfFirst { !it.seen }.let { if (it < 0) items.size else it }

    /** 오늘 아직 아무 반응이 없고 이번에 처음 들어오면 진입 화면 */
    val intro: Boolean get() = !entered && items.isNotEmpty() && seen == 0

    /** 홈 카드의 겹친 썸네일: 커버가 있는 카드 앞에서부터 세 장 */
    val covers: List<QueueItem> get() = items.filter { it.program.cover != null }.take(COVERS)

    private companion object {
        const val COVERS = 3
    }
}

/**
 * 서버 맞춤 대기열을 앱 안에서 나눠 쓴다. 반응은 기다리지 않고 받아 둔 묶음을 바로 고치고 서버에 남긴다
 * (찜이 실패하면 되돌리고, 카드 빼기가 실패하면 묶음을 다시 받는다). 로그아웃하면 [clear]한다
 */
class MatchQueueStore(private val api: QueueApi, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(MatchQueueState())
    val state: StateFlow<MatchQueueState> = _state.asStateFlow()

    private var epoch = 0

    /** 묶음을 받는다. 이미 오늘 것을 받았으면 그대로 두고([force]면 다시 받는다), 받아 둔 묶음은 받는 동안 그대로 보인다 */
    fun load(force: Boolean = false) {
        val current = _state.value
        if (current.load == QueueLoad.Loading) return
        if (!force && current.load == QueueLoad.Loaded && current.date == today()) return
        val mine = epoch
        if (current.load != QueueLoad.Loaded) _state.update { it.copy(load = QueueLoad.Loading) }
        scope.launch {
            val bundle = try {
                api.queue()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (mine != epoch) return@launch
            _state.update {
                if (bundle == null) {
                    if (it.load == QueueLoad.Loaded) it else it.copy(load = QueueLoad.Failed)
                } else {
                    it.opened(bundle, it.date == bundle.date && it.entered)
                }
            }
        }
    }

    private fun MatchQueueState.opened(bundle: QueueBundle, entered: Boolean) = copy(
        load = QueueLoad.Loaded,
        date = bundle.date,
        items = bundle.items,
        personalized = bundle.personalized,
        entered = entered,
        generation = generation + 1,
        exhausted = false,
        refillFailed = false,
    )

    private fun today(): String = LocalDate.now(SeoulZone).toString()

    /** 진입 화면의 "첫 카드 보기" */
    fun start() = _state.update { it.copy(entered = true, generation = it.generation + 1) }

    /** 끝 화면의 "더 받기": 다음 묶음을 붙인 묶음 전체를 받아 반응하지 않은 첫 카드부터 연다 */
    fun refill() {
        if (_state.value.refilling) return
        val mine = epoch
        _state.update { it.copy(refilling = true, refillFailed = false) }
        scope.launch {
            val bundle = try {
                api.refill()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (mine != epoch) return@launch
            _state.update {
                if (bundle == null) {
                    it.copy(refilling = false, refillFailed = true)
                } else {
                    it.opened(bundle, true).copy(
                        refilling = false,
                        // 응답의 seen == totalCount이면 고를 것이 하나도 없다
                        exhausted = bundle.items.none { item -> !item.seen },
                    )
                }
            }
        }
    }

    /**
     * 카드에 반응을 남긴다. 묶음을 바로 고친다: 빼는 반응은 카드(시리즈 숨기기는 같은 시리즈 카드 모두)를 빼고,
     * 그 밖에 본 것으로 세는 반응은 카드를 본 것으로 한다. 서버에는 기다리지 않고 보낸다
     */
    fun react(itemId: String, signal: QueueSignal, tagId: String? = null) {
        val item = _state.value.items.firstOrNull { it.id == itemId } ?: return
        if (!isUuid(itemId)) return
        val mine = epoch
        _state.update { s ->
            val items = when {
                signal.removes -> s.items.filterNot {
                    it.id == itemId ||
                        (signal == QueueSignal.HIDE_PROGRAM && it.program.id == item.program.id)
                }

                signal == QueueSignal.BOOKMARK ->
                    s.items.map {
                        if (it.id ==
                            itemId
                        ) {
                            it.copy(bookmarked = true, seen = true)
                        } else {
                            it
                        }
                    }

                signal.counts ->
                    s.items.map { if (it.id == itemId) it.copy(seen = true) else it }

                else -> s.items
            }
            s.copy(items = items)
        }
        scope.launch {
            try {
                if (signal == QueueSignal.BOOKMARK) {
                    api.bookmark(itemId)
                } else {
                    api.signal(itemId, signal, tagId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (mine != epoch) return@launch
                when {
                    signal == QueueSignal.BOOKMARK -> setBookmarked(
                        itemId,
                        item.bookmarked,
                        item.seen,
                    )

                    signal.removes -> load(force = true)
                }
            }
        }
    }

    /** 찜을 취소한다(`DELETE /v1/bookmarks/{activityId}`). 실패하면 찜 표시를 되돌린다 */
    fun unbookmark(itemId: String) {
        val item = _state.value.items.firstOrNull { it.id == itemId } ?: return
        val mine = epoch
        setBookmarked(itemId, false, null)
        scope.launch {
            try {
                api.unbookmark(itemId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (mine == epoch) setBookmarked(itemId, item.bookmarked, item.seen)
            }
        }
    }

    private fun setBookmarked(itemId: String, bookmarked: Boolean, seen: Boolean?) =
        _state.update { s ->
            s.copy(
                items = s.items.map {
                    if (it.id ==
                        itemId
                    ) {
                        it.copy(bookmarked = bookmarked, seen = seen ?: it.seen)
                    } else {
                        it
                    }
                },
            )
        }

    /** 로그아웃: 앞 계정의 묶음이 남지 않게 비우고 늦게 오는 응답을 버린다 */
    fun clear() {
        epoch++
        _state.value = MatchQueueState()
    }
}
