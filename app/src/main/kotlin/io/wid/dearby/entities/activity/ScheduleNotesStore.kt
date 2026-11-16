package io.wid.dearby.entities.activity

import io.wid.dearby.shared.lib.isUuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 내 시간표 · 홈의 오늘이 칸마다 "바뀐 일정" · "취소" · "보강" · "쉬는 날"을 읽는 재료(활동 id별 [ScheduleNotes]).
 * 시간표 칸 응답(`blocks`)에는 회차가 바뀌었는지 · 취소된 회차 · 쉬는 날이 없어(서버 timetable.md) 칸의 활동을 한 번씩 받아
 * 일정의 회차 예외 · 보강과 쉬는 날을 맞춰 본다. 활동은 상세와 같은 [ActivityDetailStore]를 쓰고 쉬는 날은 따로 받는다.
 * 받지 못한 활동은 비워 둔다(표시 없이 칸만 보인다). 공개 조회라 로그아웃해도 비우지 않는다
 */
class ScheduleNotesStore(
    private val details: ActivityDetailStore,
    private val api: ActivityApi,
    private val scope: CoroutineScope,
) {
    private val _notes = MutableStateFlow<Map<String, ScheduleNotes>>(emptyMap())
    val notes: StateFlow<Map<String, ScheduleNotes>> = _notes.asStateFlow()

    /** 이 활동들을 (다시) 받는다. 이미 받은 것도 새로 받아 바뀐 것을 맞춘다 */
    fun refresh(activityIds: Collection<String>) {
        activityIds.distinct().filter(::isUuid).forEach { id ->
            scope.launch {
                try {
                    val holidays = scope.async { runCatching { api.holidays(id) }.getOrNull() }
                    details.load(id)
                    val activity = (details.states.value[id] as? ActivityDetailState.Loaded)
                        ?.activity ?: return@launch
                    val known = _notes.value[id]?.holidays.orEmpty()
                    val notes = ScheduleNotes(activity, holidays.await() ?: known)
                    _notes.update { it + (id to notes) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // 표시 없이 둔다
                }
            }
        }
    }
}
