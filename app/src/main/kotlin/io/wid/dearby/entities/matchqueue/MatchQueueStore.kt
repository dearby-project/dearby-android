package io.wid.dearby.entities.matchqueue

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 맞춤 대기열의 화면 안 상태. [seen]은 오늘 본 카드 수(지금 보는 카드까지 센다) */
data class MatchQueueState(
    val programs: List<QueueProgram> = QueueSample.programs,
    val seen: Int = QueueSample.SEEN,
) {
    val total: Int get() = programs.size

    /** 홈 카드의 겹친 썸네일: 커버가 있는 프로그램 앞에서부터 세 장 */
    val covers: List<QueueProgram> get() = programs.filter { it.cover != null }.take(COVERS)

    private companion object {
        const val COVERS = 3
    }
}

/** 서버 API가 생기기 전까지 [QueueSample]로 움직이고, 앱을 다시 켜면 처음으로 돌아간다 */
class MatchQueueStore {
    private val _state = MutableStateFlow(MatchQueueState())
    val state: StateFlow<MatchQueueState> = _state.asStateFlow()
}
