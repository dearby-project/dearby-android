package io.wid.dearby.entities.myactivity

import io.wid.dearby.entities.activity.ActivityFeedState
import io.wid.dearby.entities.activity.ActivityFeedStore
import io.wid.dearby.entities.activity.toActivityFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Duration
import java.time.Instant

/**
 * 홈의 내 활동 묶음. 상태 모양은 공개 목록과 같은 [ActivityFeedState]라 홈이 세 묶음을 같은 방식으로 그린다.
 * 한 쪽(100건)만 받는다. 새로 고침이 실패해도 보이던 목록은 그대로 두고, 로그아웃하면 [clear]로 비운다.
 * 로그아웃 뒤에 늦게 오는 답이 상태를 되살리지 않게 세대 번호로 맞춘다. 상태는 [scope]의 한 스레드(메인)에서만 건드린다
 */
class MyActivitiesStore(private val api: MyActivityApi, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(ActivityFeedState())
    val state: StateFlow<ActivityFeedState> = _state.asStateFlow()

    private var generation = 0

    private var loadedAt: Instant? = null

    /** 화면이 나타날 때: 처음이거나 실패했거나 오래됐을 때만 받는다(받는 중이면 다시 부르지 않는다) */
    suspend fun loadIfNeeded() {
        when (_state.value.phase) {
            ActivityFeedState.Phase.Loading -> return

            ActivityFeedState.Phase.Idle, ActivityFeedState.Phase.Failed -> Unit

            ActivityFeedState.Phase.Loaded -> {
                val at = loadedAt ?: return
                if (Duration.between(at, Instant.now()) <= ActivityFeedStore.STALE_AFTER) return
            }
        }
        refresh()
    }

    /** 다시 받는다. 실패했으면 false. 부른 쪽이 취소돼도 요청과 반영은 끝까지 간다 */
    suspend fun refresh(): Boolean {
        generation++
        val started = generation
        _state.update {
            if (it.items.isEmpty()) it.copy(phase = ActivityFeedState.Phase.Loading) else it
        }
        return scope.async {
            val result = try {
                Result.success(api.forHome())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            if (started != generation) return@async true
            result.fold(
                onSuccess = { page ->
                    loadedAt = Instant.now()
                    _state.value = ActivityFeedState(
                        phase = ActivityFeedState.Phase.Loaded,
                        items = page.items.map { it.activity },
                    )
                    true
                },
                onFailure = { error ->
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

    /** 로그아웃: 앞 계정의 내 활동이 남지 않게 비운다 */
    fun clear() {
        generation++
        loadedAt = null
        _state.value = ActivityFeedState()
    }
}
