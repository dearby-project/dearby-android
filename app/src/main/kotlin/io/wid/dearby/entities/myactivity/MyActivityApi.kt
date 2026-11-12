package io.wid.dearby.entities.myactivity

import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.shared.api.ApiClient
import kotlinx.serialization.Serializable

/** 내 활동 한 건에서 홈이 쓰는 칸만(서버 participation.md "내 활동(응답 하나)"). 행은 `activity` 요약으로 그린다 */
@Serializable
data class MyActivity(val activityId: String, val activity: ActivitySummary)

@Serializable
data class MyActivityPage(val items: List<MyActivity>, val totalCount: Int)

/** 로그인한 사용자의 내 활동(지원함 · 찜). 401이면 [ApiClient]가 refresh를 한 번 한다 */
class MyActivityApi(private val api: ApiClient) {
    /** 홈의 내 활동 묶음(iOS와 같게): 참여 중 · 대기 중 · 선발 중만, 서버 상태 순(`sort=STATUS`) 앞의 5건. 찜 · 끝난 활동은 뺀다 */
    suspend fun forHome(): MyActivityPage = api.get(
        "/v1/my-activities",
        query = mapOf(
            "status" to "PARTICIPATING,WAITING,SELECTING",
            "sort" to "STATUS",
            "page" to "0",
            "size" to PAGE_SIZE.toString(),
        ),
    )

    companion object {
        const val PAGE_SIZE = 5
    }
}
