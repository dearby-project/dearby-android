package io.wid.dearby.views.bookmarkedactivities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.ActivityFeedStore
import io.wid.dearby.entities.matchqueue.QueueApi
import kotlinx.coroutines.CancellationException

/** 내 프로필의 "찜한 활동": 서버 순서(찜한 때의 최근 순) 그대로 쪽을 이어 받는 목록 하나와 찜 취소 */
class BookmarkedActivitiesViewModel(private val api: QueueApi) : ViewModel() {
    val feed = ActivityFeedStore(
        fetchPage = { cursor, size -> api.bookmarked(cursor, size) },
        status = null,
        scope = viewModelScope,
    )

    /** 찜을 취소한다: 목록에서 먼저 빼고(밀어서 취소) 서버에 보낸다. 실패하면 제자리에 되돌리고 false를 돌려준다 */
    suspend fun cancel(activityId: String): Boolean {
        val removed = feed.remove(activityId) ?: return true
        return try {
            api.unbookmark(activityId)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            feed.restore(removed.first, removed.second)
            false
        }
    }
}
