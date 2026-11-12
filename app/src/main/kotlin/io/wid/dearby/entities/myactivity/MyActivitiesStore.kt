package io.wid.dearby.entities.myactivity

import io.wid.dearby.entities.activity.ActivityFailure
import io.wid.dearby.entities.activity.ActivityFeedState
import io.wid.dearby.entities.activity.toActivityFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 홈의 내 활동 묶음을 보이는 상태. [phase]는 공개 목록과 같은 단계라 홈이 세 묶음을 같은 방식으로 그린다 */
data class MyActivitiesState(
    val phase: ActivityFeedState.Phase = ActivityFeedState.Phase.Idle,
    val items: List<MyActivity> = emptyList(),
    /** 처음 받기가 실패했을 때의 까닭([phase]가 Failed일 때만) */
    val failure: ActivityFailure? = null,
)

/**
 * 홈의 내 활동 묶음. 한 쪽(5건)만 받는다. 홈이 보일 때마다 다시 받아 상세에서 바꾼 참여가 바로 맞는다.
 * 새로 고침이 실패해도 보이던 목록은 그대로 두고, 로그아웃하면 [clear]로 비운다.
 * 로그아웃 뒤에 늦게 오는 답이 상태를 되살리지 않게 세대 번호로 맞춘다. 상태는 [scope]의 한 스레드(메인)에서만 건드린다
 */
class MyActivitiesStore(private val api: MyActivityApi, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(MyActivitiesState())
    val state: StateFlow<MyActivitiesState> = _state.asStateFlow()

    private var generation = 0

    /** 다시 받는다. 실패했으면 false. 부른 쪽이 취소돼도 요청과 반영은 끝까지 간다 */
    suspend fun refresh(): Boolean {
        generation++
        val started = generation
        _state.update {
            if (it.phase !=
                ActivityFeedState.Phase.Loaded
            ) {
                it.copy(phase = ActivityFeedState.Phase.Loading)
            } else {
                it
            }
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
                    _state.value = MyActivitiesState(
                        phase = ActivityFeedState.Phase.Loaded,
                        items = page.items,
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
        _state.value = MyActivitiesState()
    }
}
