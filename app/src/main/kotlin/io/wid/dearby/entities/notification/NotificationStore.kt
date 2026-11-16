package io.wid.dearby.entities.notification

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 종 배지의 안 읽은 수(`GET /v1/notifications/me/unread-count`)와 읽음 처리. 목록 화면 · 시스템 알림 누르기 · 홈의 종이 함께 쓴다.
 * 로그아웃하면 0으로 비운다. 받지 못하면 보이던 수를 그대로 둔다(배지가 깜빡이지 않게)
 */
class NotificationStore(private val api: NotificationApi, private val scope: CoroutineScope) {
    private val _unread = MutableStateFlow(0)
    val unread: StateFlow<Int> = _unread.asStateFlow()

    fun refreshUnread() {
        scope.launch {
            try {
                _unread.value = api.unreadCount()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 보이던 수를 둔다
            }
        }
    }

    /**
     * 하나를 읽음으로(목록 줄 · 시스템 알림을 눌렀을 때). [wasUnread]면 배지를 바로 하나 줄이고, 실패해도 되돌리지 않는다
     * (다음에 수를 받을 때 맞는다)
     */
    fun markRead(id: String, wasUnread: Boolean = true) {
        if (wasUnread) _unread.update { (it - 1).coerceAtLeast(0) }
        scope.launch {
            try {
                api.markRead(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 다음 새로 고침에서 맞춘다
            }
            refreshUnread()
        }
    }

    /** 모두 읽음. 성공하면 true */
    suspend fun markAllRead(): Boolean = try {
        api.markAllRead()
        _unread.value = 0
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    fun clear() {
        _unread.value = 0
    }
}
