package io.wid.dearby.entities.matchqueue

import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.DiscoverPage
import io.wid.dearby.entities.program.Program
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable

/** `GET /v1/me/liked-activities`의 항목: 대기열 항목과 같은 칸에 `likedAt`이 더해진다(화면은 `activity`만 쓴다) */
@Serializable
private data class LikedItem(
    val activity: ActivitySummary,
    val program: Program? = null,
    val fields: List<QueueField> = emptyList(),
    val likedAt: String? = null,
)

@Serializable
private data class LikedResponse(
    val items: List<LikedItem> = emptyList(),
    val nextCursor: String? = null,
    val totalCount: Int = 0,
)

@Serializable
private data class SignalBody(val activityId: String, val kind: String, val tagId: String? = null)

/**
 * 맞춤 대기열(서버 recommendation.md, 모두 로그인). 대기열은 오늘(서울) 묶음이고 [queue]는 그 묶음을 이어 주며,
 * [refill]은 다음 묶음을 붙인 묶음 전체를 준다(몇 번이든 받을 수 있다)
 */
class QueueApi(private val api: ApiClient) {
    suspend fun queue(): QueueBundle = api.get("/v1/discover/queue")

    suspend fun refill(): QueueBundle = api.post("/v1/discover/queue/refill")

    /**
     * 내 프로필의 "관심 표시한 활동"(서버 recommendation.md): `LIKE`를 남긴 활동을 최근 순으로, 쪽을 [cursor]로 이어 받는다.
     * 활동 목록과 같은 쪽 모양([DiscoverPage])으로 돌려줘 같은 목록 부품을 쓴다
     */
    suspend fun liked(cursor: String?, size: Int): DiscoverPage {
        val query = buildMap {
            put("size", size.toString())
            cursor?.let { put("cursor", it) }
        }
        val page = api.get<LikedResponse>("/v1/me/liked-activities", query = query)
        return DiscoverPage(page.items.map { it.activity }, page.nextCursor, page.totalCount)
    }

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
