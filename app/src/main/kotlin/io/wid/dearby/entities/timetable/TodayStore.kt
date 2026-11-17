package io.wid.dearby.entities.timetable

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 홈의 "오늘" 카드(`GET /v1/timetables/me/today`). 오늘 걸친 칸이 없으면 빈 목록이라 홈은 카드도 "오늘 시간표" 단추도 두지 않는다.
 * 받지 못하면 보이던 카드를 그대로 둔다. 로그아웃하면 비운다. 받을 때마다 · 비울 때(null) [onLoaded]로 알린다(행사 진행 중 알림)
 */
class TodayStore(
    private val api: TimetableApi,
    private val scope: CoroutineScope,
    private val onLoaded: (TodayCards?) -> Unit = {},
) {
    private val _cards = MutableStateFlow<List<TodayCard>>(emptyList())
    val cards: StateFlow<List<TodayCard>> = _cards.asStateFlow()

    fun refresh() {
        scope.launch {
            try {
                val today = api.today()
                _cards.value = today.cards
                onLoaded(today)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 보이던 카드를 둔다
            }
        }
    }

    fun clear() {
        _cards.value = emptyList()
        onLoaded(null)
    }
}
