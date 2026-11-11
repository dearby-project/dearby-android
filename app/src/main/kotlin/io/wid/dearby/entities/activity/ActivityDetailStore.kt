package io.wid.dearby.entities.activity

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface ActivityDetailState {
    data object Loading : ActivityDetailState

    data class Loaded(val activity: Activity) : ActivityDetailState

    /** 없는 활동(404)이거나 id 모양이 틀리다(400) */
    data object NotFound : ActivityDetailState

    data class Failed(val failure: ActivityFailure) : ActivityDetailState
}

/**
 * 활동 상세(`GET /v1/activities/{id}`, 로그인 없이)를 id별로 앱 안에서 나눠 쓴다. 화면이 회전해도 다시 묻기 전까지 보이던 것이 남고,
 * 이미 받은 활동은 다시 묻는 동안 · 묻지 못해도 그대로 둔다. 가장 오래 쓰지 않은 것부터 [LIMIT]개만 남긴다.
 * 요청은 [scope]에서 하고 기다리는 쪽이 취소돼도 반영한다. id별 세대 번호로 늦게 온 옛 답을 버린다
 */
class ActivityDetailStore(private val activities: ActivityApi, private val scope: CoroutineScope) {
    private val _states = MutableStateFlow<Map<String, ActivityDetailState>>(emptyMap())
    val states: StateFlow<Map<String, ActivityDetailState>> = _states.asStateFlow()

    private val generations = HashMap<String, Int>()

    suspend fun load(id: String) {
        if (!isUuidId(id)) {
            put(id, ActivityDetailState.NotFound)
            return
        }
        val started = (generations[id] ?: 0) + 1
        generations[id] = started
        if (_states.value[id] !is ActivityDetailState.Loaded) put(id, ActivityDetailState.Loading)
        scope.async {
            val result = try {
                Result.success(activities.get(id))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            if (started != generations[id]) return@async
            result.fold(
                onSuccess = { put(id, ActivityDetailState.Loaded(it)) },
                onFailure = { error ->
                    when (val failure = error.toActivityFailure()) {
                        ActivityFailure.NotFound -> put(id, ActivityDetailState.NotFound)

                        // 보이던 활동을 둔다
                        else -> if (_states.value[id] !is ActivityDetailState.Loaded) {
                            put(id, ActivityDetailState.Failed(failure))
                        }
                    }
                },
            )
        }.await()
    }

    // 넣거나 고친 것을 맨 뒤로 보내고 한도를 넘으면 앞에서부터 버린다
    private fun put(id: String, state: ActivityDetailState) {
        _states.update { current ->
            val next = LinkedHashMap(current)
            next.remove(id)
            next[id] = state
            while (next.size > LIMIT) {
                val oldest = next.keys.first()
                next.remove(oldest)
                generations.remove(oldest)
            }
            next
        }
    }

    private fun isUuidId(id: String) = io.wid.dearby.shared.lib.isUuid(id)

    companion object {
        const val LIMIT = 20
    }
}
