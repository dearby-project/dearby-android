package io.wid.dearby.entities.myactivity

import io.wid.dearby.shared.api.ApiClient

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

    /** 내 프로필 탭의 활동 섹션 둘(시안 ㉗-a). 프로필이 없어도 부를 수 있다(빈 두 목록) */
    suspend fun forProfile(): ProfileActivities = api.get("/v1/profiles/me/activities")

    /**
     * 참여 이력(시안 ⑧-0): 담은 활동 전부(끝난 활동 · 찜 포함)를 서버 날짜순(`sort=DATE`, 과거가 위)으로, 쪽을 모두 이어 받는다.
     * 한 사용자가 담는 활동은 수십 건이라 보통 한 번이다. 쪽 사이에 분이 바뀌어 겹친 활동은 먼저 받은 쪽만 둔다
     */
    suspend fun history(): List<MyActivity> {
        val all = LinkedHashMap<String, MyActivity>()
        var page = 0
        do {
            val result: MyActivityPage = api.get(
                "/v1/my-activities",
                query = mapOf(
                    "sort" to "DATE",
                    "page" to page.toString(),
                    "size" to HISTORY_PAGE_SIZE.toString(),
                ),
            )
            result.items.forEach { all.putIfAbsent(it.activityId, it) }
            page++
        } while (result.items.size == HISTORY_PAGE_SIZE && all.size < result.totalCount)
        return all.values.toList()
    }

    companion object {
        const val PAGE_SIZE = 5
        const val HISTORY_PAGE_SIZE = 100
    }
}
