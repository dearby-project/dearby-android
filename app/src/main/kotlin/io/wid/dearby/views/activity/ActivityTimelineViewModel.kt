package io.wid.dearby.views.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.ActivityApi
import io.wid.dearby.entities.activity.ActivityTimeline
import io.wid.dearby.entities.activity.RememberedTracks
import io.wid.dearby.entities.session.SessionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

/** 타임라인 카드의 상태. 받지 못하면 [Unavailable]이고 화면은 지금의 일정 묶음으로 되돌아간다 */
sealed interface TimelineState {
    data object Loading : TimelineState

    data class Loaded(val timeline: ActivityTimeline) : TimelineState

    data object Unavailable : TimelineState
}

/**
 * 활동 상세의 타임라인과 트랙 고르기(`GET /v1/activities/{id}/timeline?trackIds=`, 계약 "트랙을 골라야 일정이 보입니다").
 * 어느 트랙으로 받는지(웹 `use-timeline.ts` · iOS `ActivityTimelineStore`와 같다):
 * - 이 화면에서 고른 트랙이 있으면 그것(고르면 기기에 기억한다)
 * - 로그인했으면 먼저 내 참가 기록의 구분으로(`trackIds`를 빼고) 받고, 담지 않은 활동이면 기기에 기억한 트랙으로 다시 받는다
 * - 로그인하지 않았으면 기기에 기억한 트랙
 *
 * 보이던 타임라인은 다시 받는 동안과 실패해도 그대로 둔다. 처음부터 받지 못하면(404 · 네트워크) [TimelineState.Unavailable]
 */
class ActivityTimelineViewModel(
    private val activityId: String,
    private val api: ActivityApi,
    private val session: StateFlow<SessionState>,
    private val memory: RememberedTracks,
) : ViewModel() {
    private val _state = MutableStateFlow<TimelineState>(TimelineState.Loading)
    val state: StateFlow<TimelineState> = _state.asStateFlow()
    private var picked: List<String>? = null
    private var generation = 0

    init {
        // 로그인 · 로그아웃하면 내 구분 · 진행 상태가 달라진다
        viewModelScope.launch {
            session.distinctUntilChangedBy { it is SessionState.SignedIn }.collect { load() }
        }
    }

    fun refresh() {
        viewModelScope.launch { load() }
    }

    /** 고르기 시트에서 골랐다: 기기에 기억하고 그 트랙으로 다시 받는다 */
    fun pick(trackIds: List<String>) {
        memory.remember(activityId, trackIds)
        picked = trackIds
        refresh()
    }

    private suspend fun load() {
        val started = ++generation
        val remembered = memory.read(activityId)
        val signedIn = session.value is SessionState.SignedIn
        var result = fetch(picked ?: if (signedIn) null else remembered)
        // 로그인했지만 담지 않은 활동: 내 구분이 없으니 기기에 기억한 트랙으로 본다
        val first = result.getOrNull()
        if (signedIn && picked == null && remembered != null && first != null &&
            first.trackChoice.myTrackIds == null
        ) {
            result = fetch(remembered)
        }
        if (started != generation) return
        result.fold(
            onSuccess = { _state.value = TimelineState.Loaded(it) },
            onFailure = {
                if (_state.value !is TimelineState.Loaded) _state.value = TimelineState.Unavailable
            },
        )
    }

    private suspend fun fetch(trackIds: List<String>?): Result<ActivityTimeline> = try {
        Result.success(api.timeline(activityId, trackIds))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
