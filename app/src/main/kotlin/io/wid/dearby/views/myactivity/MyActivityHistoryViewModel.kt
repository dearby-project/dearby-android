package io.wid.dearby.views.myactivity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.ActivityFailure
import io.wid.dearby.entities.activity.toActivityFailure
import io.wid.dearby.entities.assignment.AssignmentApi
import io.wid.dearby.entities.myactivity.ActivityTasks
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.myactivity.MyActivityItem
import io.wid.dearby.entities.myactivity.MyActivityStatus
import io.wid.dearby.entities.myactivity.StageQuestion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant

sealed interface MyActivityHistoryUiState {
    data object Loading : MyActivityHistoryUiState

    /** 받은 참여 이력(서버 순서). 날짜 묶음은 남은 시간이 흐르는 화면이 지금 시각으로 묶는다. 비어 있을 수 있다 */
    data class Loaded(
        val items: List<MyActivityItem>,
        /** 참가 중 활동의 과제(활동 id별). 마감이 줄의 날짜일 수 있어 같이 받는다 */
        val tasks: Map<String, ActivityTasks> = emptyMap(),
    ) : MyActivityHistoryUiState

    data class Failed(val failure: ActivityFailure) : MyActivityHistoryUiState
}

/**
 * 참여 이력(시안 ⑧-0) 하나를 불러온다. 화면이 보일 때마다 [refresh]로 다시 받아 상세에서 바꾼 참여가 바로 맞는다.
 * 받아 둔 이력은 새로 고침이 실패해도 그대로 두고, 처음 받기가 실패했을 때만 [MyActivityHistoryUiState.Failed]다.
 * 회전해도 받은 이력은 남는다
 */
class MyActivityHistoryViewModel(
    private val api: MyActivityApi,
    private val assignments: AssignmentApi,
) : ViewModel() {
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
                val items = api.history()
                val previous = (_uiState.value as? MyActivityHistoryUiState.Loaded)?.tasks.orEmpty()
                _uiState.value = MyActivityHistoryUiState.Loaded(items, previous)
                _uiState.value = MyActivityHistoryUiState.Loaded(items, loadTasks(items))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_uiState.value !is MyActivityHistoryUiState.Loaded) {
                    _uiState.value = MyActivityHistoryUiState.Failed(e.toActivityFailure())
                }
            }
        }
    }

    // 참가 중 활동마다 과제를 받는다(웹이 줄의 날짜를 같은 자료로 고른다). 받지 못한 활동은 빠진다
    private suspend fun loadTasks(items: List<MyActivityItem>): Map<String, ActivityTasks> =
        coroutineScope {
            val now = Instant.now()
            items.filterIsInstance<MyActivity>()
                .filter { it.status == MyActivityStatus.Participating }
                .map { item ->
                    async {
                        ActivityTasks.load(assignments, item.activityId, now)?.let {
                            item.activityId to
                                it
                        }
                    }
                }
                .awaitAll().filterNotNull().toMap()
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
