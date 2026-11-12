package io.wid.dearby.entities.matchqueue

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 진입 화면(㉒-0) → 프로그램 카드(㉒) → 다 봤을 때(㉒-b) */
enum class QueueStage { Intro, Cards, End }

/**
 * 맞춤 대기열의 화면 안 상태. [index]는 지금 카드의 자리(0부터), [seen]은 오늘 본 카드 수(지금 카드까지 센다),
 * [entered]는 진입 화면을 이미 지났는지다(보다 말고 다시 들어오면 카드로 바로 간다)
 */
data class MatchQueueState(
    val programs: List<QueueProgram> = QueueSample.programs,
    val index: Int = QueueSample.SEEN - 1,
    val seen: Int = QueueSample.SEEN,
    val entered: Boolean = false,
) {
    val total: Int get() = programs.size

    /** 다 봤으면 끝 화면, 처음이면 진입 화면, 보다 말았으면 카드 */
    val stage: QueueStage
        get() = when {
            index >= total -> QueueStage.End
            !entered -> QueueStage.Intro
            else -> QueueStage.Cards
        }

    /** 지금 카드. 다 봤으면 null */
    val program: QueueProgram? get() = programs.getOrNull(index)

    /** 홈 카드의 겹친 썸네일: 커버가 있는 프로그램 앞에서부터 세 장 */
    val covers: List<QueueProgram> get() = programs.filter { it.cover != null }.take(COVERS)

    /** 진입 화면의 카드 더미: 지금 볼 카드가 맨 위, 이어서 남은 카드, 이미 본 카드 */
    val stack: List<QueueProgram> get() = programs.drop(index) + programs.take(index)

    private companion object {
        const val COVERS = 3
    }
}

/** 서버 API가 생기기 전까지 [QueueSample]로 움직이고, 앱을 다시 켜면 처음으로 돌아간다 */
class MatchQueueStore {
    private val _state = MutableStateFlow(MatchQueueState())
    val state: StateFlow<MatchQueueState> = _state.asStateFlow()

    /** 진입 화면의 "첫 카드 보기" */
    fun start() = _state.update { it.copy(entered = true, seen = maxOf(it.seen, it.index + 1)) }

    /**
     * [from]번째 카드에서 다음 카드로. 마지막 장을 넘기면 끝 화면.
     * 이미 넘어간 카드의 늦은 호출(연타 · 겹친 애니메이션 끝)은 무시해 카드를 두 장 건너뛰지 않게 한다
     */
    fun next(from: Int) = _state.update {
        if (it.index != from) return@update it
        val next = it.index + 1
        if (next >=
            it.total
        ) {
            it.copy(index = next)
        } else {
            it.copy(
                index = next,
                seen = maxOf(
                    it.seen,
                    next + 1,
                ),
            )
        }
    }

    /** 끝 화면의 "더 받기". 새 분량을 줄 서버가 없어 예시 분량을 처음부터 다시 돈다 */
    fun refill() = _state.update { it.copy(index = 0, seen = 1, entered = true) }
}
