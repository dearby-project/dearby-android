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

/** 내 프로필 탭의 활동 섹션을 보이는 상태. [phase]는 공개 목록과 같은 단계다 */
data class ProfileActivitiesState(
    val phase: ActivityFeedState.Phase = ActivityFeedState.Phase.Idle,
    val activities: ProfileActivities = ProfileActivities(),
    /** 처음 받기가 실패했을 때의 까닭([phase]가 Failed일 때만) */
    val failure: ActivityFailure? = null,
)

/**
 * 내 프로필 탭의 활동 섹션 둘. 탭이 보일 때마다 [refresh]로 다시 받고, 새로 고침이 실패해도 보이던 목록은 그대로 두며,
 * 로그아웃하면 [clear]로 비운다. 늦게 오는 답이 상태를 되살리지 않는 규칙은 [MyActivitiesStore]와 같다(세대 번호).
 * 상태는 [scope]의 한 스레드(메인)에서만 건드린다
 */
class ProfileActivitiesStore(private val api: MyActivityApi, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(ProfileActivitiesState())
    val state: StateFlow<ProfileActivitiesState> = _state.asStateFlow()

    private var generation = 0

    /** 다시 받는다. 부른 쪽이 취소돼도 요청과 반영은 끝까지 간다 */
    suspend fun refresh() {
        generation++
        val started = generation
        _state.update {
            if (it.phase != ActivityFeedState.Phase.Loaded) {
                it.copy(phase = ActivityFeedState.Phase.Loading)
            } else {
                it
            }
        }
        scope.async {
            val result = try {
                Result.success(api.forProfile())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            if (started != generation) return@async
            result.fold(
                onSuccess = {
                    _state.value = ProfileActivitiesState(ActivityFeedState.Phase.Loaded, it)
                },
                onFailure = { error ->
                    _state.update {
                        if (it.phase == ActivityFeedState.Phase.Loaded) {
                            it
                        } else {
                            it.copy(
                                phase = ActivityFeedState.Phase.Failed,
                                failure = error.toActivityFailure(),
                            )
                        }
                    }
                },
            )
        }.await()
    }

    /** 로그아웃: 앞 계정의 활동이 남지 않게 비운다 */
    fun clear() {
        generation++
        _state.value = ProfileActivitiesState()
    }
}
