package io.wid.dearby.entities.project

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface MyProjectsState {
    /** 보일 내용이 없이 묻는 중이거나 아직 묻지 않았다 */
    data object Loading : MyProjectsState

    data class Loaded(val projects: List<Project>) : MyProjectsState

    data object Failed : MyProjectsState
}

/**
 * 내 프로젝트 목록을 앱 안에서 나눠 쓴다. 이미 받은 목록은 다시 묻는 동안 그대로 보이고 묻지 못해도 지우지 않는다.
 * 로그아웃하면 앞 계정의 목록이 남지 않도록 [clear]한다
 */
class MyProjectsStore(private val projects: ProjectApi) {
    private val _state = MutableStateFlow<MyProjectsState>(MyProjectsState.Loading)
    val state: StateFlow<MyProjectsState> = _state.asStateFlow()

    // [clear]하면 올린다. 요청을 보낼 때의 값과 달라졌으면 그 응답은 앞 계정의 것이라 버린다
    private var generation = 0

    suspend fun load() {
        val mine = generation
        if (_state.value is MyProjectsState.Failed) _state.value = MyProjectsState.Loading
        val fresh = try {
            MyProjectsState.Loaded(projects.mine())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (_state.value is MyProjectsState.Loaded) return
            MyProjectsState.Failed
        }
        if (mine == generation) _state.value = fresh
    }

    fun clear() {
        generation++
        _state.value = MyProjectsState.Loading
    }
}
