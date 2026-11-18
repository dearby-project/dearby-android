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

    /** 취소한 찜을 되돌리는 방법. [undo]는 다시 찜하고 목록의 제자리에 돌려놓는다(실패하면 false) */
    class Cancelled(val undo: suspend () -> Boolean)

    /**
     * 찜을 취소한다: 목록에서 먼저 빼고(밀어서 취소) 서버에 보낸다. 실패하면 제자리에 되돌리고 null을 돌려준다.
     * 됐으면 [Cancelled]를 돌려줘 화면이 "되돌리기"를 줄 수 있다
     */
    suspend fun cancel(activityId: String): Cancelled? {
        val removed = feed.remove(activityId) ?: return Cancelled { true }
        try {
            api.unbookmark(activityId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            feed.restore(removed.first, removed.second)
            return null
        }
        return Cancelled {
            try {
                api.bookmark(activityId)
                feed.restore(removed.first, removed.second)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
        }
    }
}
