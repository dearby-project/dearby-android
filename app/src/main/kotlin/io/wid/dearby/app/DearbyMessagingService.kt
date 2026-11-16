package io.wid.dearby.app

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import io.wid.dearby.features.push.PushNotifications

/**
 * FCM 받기(서버 notification.md "Android"): 모든 알림이 data 메시지라 앱이 그린다. 새 토큰이 오면 다시 올리고, 알림이 오면
 * 시스템 알림을 띄운 뒤 종 배지의 수를 새로 받는다. 시험 알림(`TEST`)도 같은 길로 그린다
 */
class DearbyMessagingService : FirebaseMessagingService() {
    private val graph get() = (application as DearbyApplication).graph

    override fun onNewToken(token: String) {
        // 토큰 값은 넘기지 않는다: 올릴 때 FCM에서 다시 받는다(로그 · 저장소에 남기지 않는다)
        graph.syncPush()
    }

    override fun onMessageReceived(message: RemoteMessage) {
        PushNotifications.show(this, message.data)
        if (message.data["type"] != "TEST") graph.notifications.refreshUnread()
    }
}
