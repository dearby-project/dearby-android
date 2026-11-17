package io.wid.dearby.views.myactivity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.ActivityFailure
import io.wid.dearby.entities.activity.toActivityFailure
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.myactivity.MyActivityDay
import io.wid.dearby.entities.myactivity.StageQuestion
import io.wid.dearby.entities.myactivity.groupedByDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface MyActivityHistoryUiState {
    data object Loading : MyActivityHistoryUiState

    /** 날짜별로 묶은 참여 이력. 비어 있을 수 있다 */
    data class Loaded(val days: List<MyActivityDay>) : MyActivityHistoryUiState

    data class Failed(val failure: ActivityFailure) : MyActivityHistoryUiState
}

/**
 * 참여 이력(시안 ⑧-0) 하나를 불러온다. 화면이 보일 때마다 [refresh]로 다시 받아 상세에서 바꾼 참여가 바로 맞는다.
 * 받아 둔 이력은 새로 고침이 실패해도 그대로 두고, 처음 받기가 실패했을 때만 [MyActivityHistoryUiState.Failed]다.
 * 회전해도 받은 이력은 남는다
 */
class MyActivityHistoryViewModel(private val api: MyActivityApi) : ViewModel() {
    private val _uiState =
        MutableStateFlow<MyActivityHistoryUiState>(MyActivityHistoryUiState.Loading)
    val uiState: StateFlow<MyActivityHistoryUiState> = _uiState.asStateFlow()
    private var load: Job? = null

    fun refresh() {
        load?.cancel()
        load = viewModelScope.launch {
            if (_uiState.value is MyActivityHistoryUiState.Failed) {
                _uiState.value = MyActivityHistoryUiState.Loading
            }
            try {
                _uiState.value = MyActivityHistoryUiState.Loaded(api.history().groupedByDate())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_uiState.value !is MyActivityHistoryUiState.Loaded) {
                    _uiState.value = MyActivityHistoryUiState.Failed(e.toActivityFailure())
                }
            }
        }
    }

    /** 행 아래 선발 결과 질문의 답(true면 통과): 남기고 목록을 다시 받는다. 실패해도 조용하다(상세에서 다시 남길 수 있다) */
    fun answer(question: StageQuestion, passed: Boolean) {
        viewModelScope.launch {
            try {
                api.recordStage(
                    question.scheduleId,
                    if (passed) question.passedOptionId else question.failedOptionId,
                )
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 상세에서 다시 남긴다
            }
        }
    }
}
