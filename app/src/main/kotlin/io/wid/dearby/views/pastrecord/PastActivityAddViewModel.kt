package io.wid.dearby.views.pastrecord

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.ActivityApi
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.myactivity.ApprovalStatus
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.myactivity.MyActivityStatus
import io.wid.dearby.entities.pastrecord.PastRecordApi
import io.wid.dearby.entities.pastrecord.PastRequest
import io.wid.dearby.shared.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/** 검색 결과 한 줄에 붙는 내 기록의 상태(그 활동에 "참여했어요"를 누른 결과) */
sealed interface Attendance {
    /** 요청을 보내는 중 */
    data object Busy : Attendance

    /** 참가 확정으로 기록됨. [collected]면 본인 기록이라 거둘 수 있고, 아니면 호스트가 확인했다 */
    data class Recorded(val completed: Boolean, val collected: Boolean) : Attendance

    /** 호스트가 연 활동에 낸 참여 확인 요청. [rejected]면 호스트가 거절했다 */
    data class Confirming(val rejected: Boolean) : Attendance
}

/** 한 번 보이고 사라지는 안내(스낵바). 글은 화면이 정한다 */
enum class PastNotice { UseApplication, Exists, Rejected, NotProgram, Network, Failed }

sealed interface SearchPhase {
    data object Idle : SearchPhase

    data object Loading : SearchPhase

    data class Loaded(val items: List<ActivitySummary>) : SearchPhase

    data class Failed(val error: Throwable) : SearchPhase
}

sealed interface RequestsPhase {
    data object Loading : RequestsPhase

    data class Loaded(val items: List<PastRequest>) : RequestsPhase

    data class Failed(val error: Throwable) : RequestsPhase
}

data class PastActivityAddState(
    val query: String = "",
    val search: SearchPhase = SearchPhase.Idle,
    val attendance: Map<String, Attendance> = emptyMap(),
    val requests: RequestsPhase = RequestsPhase.Loading,
    val notice: PastNotice? = null,
)

/**
 * 지난 활동 추가 화면(계약 05 "지난 활동 추가"): 끝난 활동 · 지난 기수까지 이름으로 찾고(`includeEnded=true`) 줄마다 "참여했어요"를
 * 남기며, 내가 이미 남긴 기록을 줄에 보이고 내가 적은 등록 요청의 상태를 불러온다. 회전해도 검색어와 결과는 남는다
 */
class PastActivityAddViewModel(
    private val activities: ActivityApi,
    private val mine: MyActivityApi,
    private val past: PastRecordApi,
) : ViewModel() {
    private val _state = MutableStateFlow(PastActivityAddState())
    val state: StateFlow<PastActivityAddState> = _state.asStateFlow()
    private var searching: Job? = null

    init {
        loadAttendance()
        refreshRequests()
    }

    // 이미 남긴 기록(참가 확정 · 확인 요청)을 줄에 보이려고 내 활동을 한 번 받는다. 실패해도 검색은 된다(누르면 서버가 같게 답한다)
    private fun loadAttendance() {
        viewModelScope.launch {
            val found = try {
                mine.history().filterIsInstance<MyActivity>()
                    .mapNotNull { item -> item.attendance()?.let { item.activityId to it } }
                    .toMap()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return@launch
            }
            _state.update { it.copy(attendance = found + it.attendance) }
        }
    }

    fun refreshRequests() {
        viewModelScope.launch {
            try {
                val items = past.mine()
                _state.update { it.copy(requests = RequestsPhase.Loaded(items)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    // 받아 둔 목록은 새로 고침이 실패해도 그대로 둔다
                    if (it.requests is RequestsPhase.Loaded) {
                        it
                    } else {
                        it.copy(
                            requests = RequestsPhase.Failed(e),
                        )
                    }
                }
            }
        }
    }

    fun onQueryChange(text: String) {
        _state.update { it.copy(query = text) }
        searching?.cancel()
        val query = text.trim().take(QUERY_MAX)
        if (query.isEmpty()) {
            _state.update { it.copy(search = SearchPhase.Idle) }
            return
        }
        _state.update { it.copy(search = SearchPhase.Loading) }
        searching = viewModelScope.launch {
            delay(DEBOUNCE_MS)
            search(query)
        }
    }

    fun retrySearch() = onQueryChange(_state.value.query)

    private suspend fun search(query: String) {
        try {
            val page = activities.search(query, includeEnded = true)
            _state.update { it.copy(search = SearchPhase.Loaded(page.items)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(search = SearchPhase.Failed(e)) }
        }
    }

    /** "참여했어요". 수집한 활동이면 참가 확정(+ 본인 수료), 호스트가 연 활동이면 확인 요청이 된다 */
    fun attend(activityId: String, completed: Boolean) {
        if (_state.value.attendance[activityId] == Attendance.Busy) return
        setAttendance(activityId, Attendance.Busy)
        viewModelScope.launch {
            try {
                val record = mine.attend(activityId, completed)
                setAttendance(activityId, record.attendance())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setAttendance(activityId, null)
                notify(e.toNotice())
            }
        }
    }

    /** 거둔다: 본인 기록(참가 확정 · 수료)은 `DELETE …/attendance`, 호스트에게 낸 확인 요청은 내 활동에서 빼서 취소한다 */
    fun withdraw(activityId: String) {
        val current = _state.value.attendance[activityId]
        if (current == null || current == Attendance.Busy) return
        setAttendance(activityId, Attendance.Busy)
        viewModelScope.launch {
            try {
                if (current is Attendance.Confirming) {
                    mine.delete(activityId)
                    setAttendance(activityId, null)
                } else {
                    val record = mine.unattend(activityId)
                    setAttendance(activityId, record.attendance())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setAttendance(activityId, current)
                notify(e.toNotice())
            }
        }
    }

    fun noticeShown() = _state.update { it.copy(notice = null) }

    private fun notify(notice: PastNotice) = _state.update { it.copy(notice = notice) }

    private fun setAttendance(activityId: String, value: Attendance?) = _state.update {
        it.copy(
            attendance = if (value ==
                null
            ) {
                it.attendance - activityId
            } else {
                it.attendance + (activityId to value)
            },
        )
    }

    private fun Throwable.toNotice(): PastNotice = when {
        this is IOException -> PastNotice.Network
        this is ApiException && code == "USE_APPLICATION" -> PastNotice.UseApplication
        this is ApiException && code == "APPLICATION_EXISTS" -> PastNotice.Exists
        this is ApiException && code == "APPLICATION_REJECTED" -> PastNotice.Rejected
        this is ApiException && code == "NOT_PROGRAM" -> PastNotice.NotProgram
        else -> PastNotice.Failed
    }

    private companion object {
        const val QUERY_MAX = 100
        const val DEBOUNCE_MS = 300L
    }
}

/** 내 기록이 "참여했어요"의 결과인지: 참여 확인 요청이거나 참가 확정(본인 기록 · 호스트가 확인한 신청)이다. 아니면 null */
internal fun MyActivity.attendance(): Attendance? = when {
    status == MyActivityStatus.AwaitingConfirmation -> Attendance.Confirming(false)

    confirmationRequest && approvalStatus == ApprovalStatus.Rejected -> Attendance.Confirming(true)

    attendedAt != null || (confirmationRequest && approvalStatus == ApprovalStatus.Approved) ->
        Attendance.Recorded(
            completed = completion != null,
            collected = attendedAt != null && !confirmationRequest,
        )

    else -> null
}
