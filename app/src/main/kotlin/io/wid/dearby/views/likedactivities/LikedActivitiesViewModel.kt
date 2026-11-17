package io.wid.dearby.views.likedactivities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.ActivityFeedStore
import io.wid.dearby.entities.matchqueue.QueueApi

/** 내 프로필의 "관심 표시한 활동": 서버 순서(최근에 관심 표시한 순) 그대로 쪽을 이어 받는 목록 하나 */
class LikedActivitiesViewModel(api: QueueApi) : ViewModel() {
    val feed = ActivityFeedStore(
        fetchPage = { cursor, size -> api.liked(cursor, size) },
        status = null,
        scope = viewModelScope,
    )
}
