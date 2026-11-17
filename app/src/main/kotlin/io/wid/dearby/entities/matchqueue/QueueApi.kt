package io.wid.dearby.entities.matchqueue

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable

@Serializable
private data class SignalBody(val activityId: String, val kind: String, val tagId: String? = null)

/**
 * 맞춤 대기열(서버 recommendation.md, 모두 로그인). 대기열은 오늘(서울) 묶음이고 [queue]는 그 묶음을 이어 주며,
 * [refill]은 다음 묶음을 붙인 묶음 전체를 준다(몇 번이든 받을 수 있다)
 */
class QueueApi(private val api: ApiClient) {
    suspend fun queue(): QueueBundle = api.get("/v1/discover/queue")

    suspend fun refill(): QueueBundle = api.post("/v1/discover/queue/refill")

    suspend fun signal(activityId: String, signal: QueueSignal, tagId: String? = null) {
        require(isUuid(activityId))
        api.postNoContent(
            "/v1/me/recommendation-signals",
            SignalBody(activityId, signal.code, tagId),
        )
    }

    /** 반응을 되돌린다(관심 취소는 [QueueSignal.LIKE]). 없어도 204다 */
    suspend fun undo(activityId: String, signal: QueueSignal) {
        require(isUuid(activityId))
        api.send(
            "DELETE",
            "/v1/me/recommendation-signals",
            query = mapOf("activityId" to activityId, "kind" to signal.code),
        )
    }
}
