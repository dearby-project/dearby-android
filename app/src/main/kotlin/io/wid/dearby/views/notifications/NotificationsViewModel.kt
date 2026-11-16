package io.wid.dearby.views.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.notification.AppNotification
import io.wid.dearby.entities.notification.NotificationApi
import io.wid.dearby.entities.notification.NotificationStore
import io.wid.dearby.shared.lib.PagedFeed
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 알림 목록(서버 notification.md "목록"): 최신순 쪽 넘김, id로 겹친 것 거르기. 읽음은 누른 줄만 한다(목록을 연다고 모두 읽지 않는다).
 * 누른 줄은 서버 답을 기다리지 않고 바로 읽은 모양으로 바꾼다([readHere])
 */
class NotificationsViewModel(api: NotificationApi, private val store: NotificationStore) :
    ViewModel() {
    val feed = PagedFeed<AppNotification>(viewModelScope, NotificationApi.PAGE_SIZE, { it.id }) {
        api.page(it)
    }

    private val _readHere = MutableStateFlow<Set<String>>(emptySet())

    /** 이 화면에서 읽음으로 바꾼 알림 */
    val readHere: StateFlow<Set<String>> = _readHere.asStateFlow()

    private val _allRead = MutableStateFlow(false)
    val allRead: StateFlow<Boolean> = _allRead.asStateFlow()

    init {
        feed.refresh()
    }

    fun refresh(): Job {
        _readHere.value = emptySet()
        _allRead.value = false
        store.refreshUnread()
        return feed.refresh()
    }

    /** 줄을 눌렀다: 안 읽었으면 읽음으로 */
    fun open(item: AppNotification) {
        val unread = item.unread && item.id !in _readHere.value && !_allRead.value
        if (unread) {
            _readHere.update { it + item.id }
            store.markRead(item.id)
        }
    }

    /** 모두 읽음. 실패하면 false */
    suspend fun markAllRead(): Boolean {
        val ok = store.markAllRead()
        if (ok) _allRead.value = true
        return ok
    }
}
