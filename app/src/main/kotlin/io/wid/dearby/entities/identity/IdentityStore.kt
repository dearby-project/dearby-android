package io.wid.dearby.entities.identity

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface IdentitiesState {
    data object Loading : IdentitiesState

    data class Loaded(val items: List<Identity>) : IdentitiesState

    data object Failed : IdentitiesState
}

/**
 * 연결된 로그인 목록을 앱 안에서 나눠 쓴다. 이미 받은 목록은 다시 묻는 동안 그대로 보이고 묻지 못해도 지우지 않는다.
 * 로그아웃하면 [clear]하고, 그 뒤 늦게 도착한 응답은 버린다(앞 계정의 목록이 남지 않게)
 */
class IdentityStore(private val identities: IdentityApi) {
    private val _state = MutableStateFlow<IdentitiesState>(IdentitiesState.Loading)
    val state: StateFlow<IdentitiesState> = _state.asStateFlow()

    private var generation = 0

    /** 서버에 다시 묻는다. 목록을 새로 받았으면 true */
    suspend fun load(): Boolean {
        val mine = generation
        if (_state.value is IdentitiesState.Failed) _state.value = IdentitiesState.Loading
        val items = try {
            identities.list()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (mine != generation) return false
        if (items != null) {
            _state.value = IdentitiesState.Loaded(items)
        } else if (_state.value !is IdentitiesState.Loaded) {
            _state.value = IdentitiesState.Failed
        }
        return items != null
    }

    /** 연결을 끊고 목록에서 바로 뺀다. 서버 오류는 그대로 던진다 */
    suspend fun unlink(provider: String) {
        val mine = generation
        identities.unlink(provider)
        val now = _state.value
        if (mine == generation && now is IdentitiesState.Loaded) {
            _state.value = IdentitiesState.Loaded(now.items.filter { it.provider != provider })
        }
    }

    fun clear() {
        generation++
        _state.value = IdentitiesState.Loading
    }
}
