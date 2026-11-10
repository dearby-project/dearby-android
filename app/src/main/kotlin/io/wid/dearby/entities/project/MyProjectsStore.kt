package io.wid.dearby.entities.project

import io.wid.dearby.shared.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

sealed interface MyProjectsState {
    /** 보일 내용이 없이 묻는 중이거나 아직 묻지 않았다 */
    data object Loading : MyProjectsState

    data class Loaded(val projects: List<Project>) : MyProjectsState

    data object Failed : MyProjectsState
}

/**
 * 내 프로젝트 목록을 앱 안에서 나눠 쓰고(내 프로필 탭 · 프로젝트 상세 · 프로필 수정) 만들기 · 고치기 · 지우기를 보낸다.
 * 이미 받은 목록은 다시 묻는 동안 그대로 보이고 묻지 못해도 지우지 않는다. 로그아웃하면 앞 계정의 목록이 남지 않도록 [clear]한다.
 *
 * 저장 · 지우기는 한 번에 하나만 보낸다(가는 중이면 [ProjectUpdateBusyException], 화면도 [updating] 동안 줄 · 단추를 막는다).
 * 보낸 뒤 호출한 쪽이 사라져(회전) 취소돼도 응답은 반영한다: 서버는 이미 바뀌었다. 응답은 보낼 때와 세대가 같을 때만
 * 반영하고(그 사이 로그아웃했으면 버린다), 반영하면 먼저 시작한 묻기의 늦은 옛 응답이 새 목록을 덮지 못하게 세대를 올린다
 */
class MyProjectsStore(private val projects: ProjectApi) {
    private val _state = MutableStateFlow<MyProjectsState>(MyProjectsState.Loading)
    val state: StateFlow<MyProjectsState> = _state.asStateFlow()

    private val _updating = MutableStateFlow(false)

    /** 만들기 · 고치기 · 지우기가 가는 중 */
    val updating: StateFlow<Boolean> = _updating.asStateFlow()

    // [clear]하거나 저장 · 지우기가 반영될 때 올린다. 요청을 보낼 때의 값과 달라졌으면 그 응답은 낡은 것이다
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

    /** [id]의 프로젝트. 목록을 아직 받지 못했거나 없으면 null */
    fun find(id: String): Project? =
        (_state.value as? MyProjectsState.Loaded)?.projects?.firstOrNull { it.id == id }

    /**
     * 프로젝트를 만든다([replacing]이 null, 목록 맨 뒤에 붙는다) 또는 폼 통째로 고친다. 서버 오류는 그대로 던진다.
     * 목록을 아직 받지 못했으면 반영하는 대신 다시 받는다
     */
    suspend fun save(draft: ProjectDraft, replacing: String?) {
        acquire()
        try {
            val body = draft.body()
            val mine = generation
            withContext(NonCancellable) {
                val saved = if (replacing == null) {
                    projects.create(body)
                } else {
                    projects.update(replacing, body)
                }
                if (mine == generation) {
                    generation++
                    val current = _state.value
                    if (current is MyProjectsState.Loaded) {
                        val index = current.projects.indexOfFirst { it.id == saved.id }
                        _state.value = MyProjectsState.Loaded(
                            if (index >= 0) {
                                current.projects.toMutableList().also { it[index] = saved }
                            } else {
                                current.projects + saved
                            },
                        )
                    } else {
                        load()
                    }
                }
            }
        } finally {
            _updating.value = false
        }
    }

    /** 프로젝트를 지운다. 이미 없으면(404) 지운 것으로 본다 */
    suspend fun delete(id: String) {
        acquire()
        try {
            val mine = generation
            withContext(NonCancellable) {
                try {
                    projects.delete(id)
                } catch (e: ApiException) {
                    if (e.status != 404) throw e
                }
                if (mine == generation) {
                    generation++
                    val current = _state.value
                    if (current is MyProjectsState.Loaded) {
                        _state.value =
                            MyProjectsState.Loaded(current.projects.filter { it.id != id })
                    } else {
                        load()
                    }
                }
            }
        } finally {
            _updating.value = false
        }
    }

    private fun acquire() {
        if (!_updating.compareAndSet(false, true)) throw ProjectUpdateBusyException()
    }

    fun clear() {
        generation++
        _state.value = MyProjectsState.Loading
    }
}
