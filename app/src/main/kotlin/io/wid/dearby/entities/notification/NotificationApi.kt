package io.wid.dearby.entities.notification

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.FeedPage
import kotlinx.serialization.Serializable

@Serializable
private data class ReadBody(val read: Boolean)

@Serializable
private data class SettingsPatch(
    val newRecruitment: Boolean? = null,
    val stageQuestion: Boolean? = null,
    val eventInProgress: Boolean? = null,
)

@Serializable
private data class PushTokenBody(val token: String, val platform: String)

@Serializable
private data class PushTokenResponse(val id: String)

/** 내 알림 · 알림 설정 · 기기 토큰(서버 notification.md). 모두 로그인 사용자용이다 */
class NotificationApi(private val api: ApiClient) {
    /** 최신순 한 쪽(`page` 0부터) */
    suspend fun page(page: Int, size: Int = PAGE_SIZE): FeedPage<AppNotification> {
        val body: NotificationPage = api.get(
            "/v1/notifications/me",
            mapOf("page" to page.toString(), "size" to size.toString()),
        )
        return FeedPage(body.items, body.totalCount)
    }

    suspend fun unreadCount(): Int =
        api.get<UnreadCount>("/v1/notifications/me/unread-count").unreadCount

    /** 하나 읽음(이미 읽었으면 그대로 204) */
    suspend fun markRead(id: String) {
        api.send("PATCH", "/v1/notifications/$id", body = readTrue)
    }

    /** 안 읽은 내 알림을 모두 읽음으로 */
    suspend fun markAllRead() {
        api.send("PATCH", "/v1/notifications/me", body = readTrue)
    }

    suspend fun settings(): NotificationSettings = api.get("/v1/notification-settings/me")

    /** 준 칸만 바꾸고 바꾼 뒤의 설정을 돌려준다 */
    suspend fun updateSettings(
        newRecruitment: Boolean? = null,
        stageQuestion: Boolean? = null,
        eventInProgress: Boolean? = null,
    ): NotificationSettings = api.patch(
        "/v1/notification-settings/me",
        SettingsPatch(newRecruitment, stageQuestion, eventInProgress),
    )

    /**
     * 이 기기의 FCM 등록 토큰을 올린다(같은 토큰이면 덮어쓰기, 다른 계정이 올린 토큰이면 이 계정으로 옮긴다). 돌려받은 id로 지운다.
     * 서버의 푸시가 꺼져 있으면 503 `PROVIDER_DISABLED`다. 토큰 값은 로그에 남기지 않는다
     */
    suspend fun registerPushToken(token: String): String =
        api.post<PushTokenBody, PushTokenResponse>(
            "/v1/push-tokens",
            PushTokenBody(token, "ANDROID"),
        ).id

    /** 늘 204(이미 지웠거나 다른 계정으로 옮겨 간 토큰이어도) */
    suspend fun deletePushToken(id: String) {
        api.delete("/v1/push-tokens/$id")
    }

    // 기본값이 없는 칸이라 직렬화에서 빠지지 않는다(이 클라이언트의 Json은 기본값을 싣지 않는다)
    private val readTrue = api.json.encodeToString(ReadBody(read = true))

    companion object {
        const val PAGE_SIZE = 20
    }
}
