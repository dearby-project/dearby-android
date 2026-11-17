package io.wid.dearby.entities.pastrecord

import io.wid.dearby.entities.myactivity.PersonalActivity
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid

/**
 * 지난 활동 등록 요청(서버 participation.md "등록 요청과 개인 기록"). 로그인이 필요하다. 요청을 적으면 개인 기록이 내 활동 · 프로필 ·
 * 명함에 바로 섞여 나온다. 고치기는 활동에 이어지지 않은 내 요청만이다(이어졌으면 409 `PAST_ACTIVITY_LINKED`, 없으면 404)
 */
class PastRecordApi(private val api: ApiClient) {
    /** 요청을 적는다. 이름 · 조직이 없거나 기간 · 링크가 틀리면 400, 이벤트 종류에 수료는 400 `completed`다 */
    suspend fun create(draft: PastRecordDraft): PersonalActivity =
        api.post("/v1/past-activity-requests", draft.toBody())

    /** 내 요청(이어진 것 · 반려된 것까지, 최근에 적은 순) */
    suspend fun mine(): List<PastRequest> =
        api.get<PastRequestPage>("/v1/past-activity-requests/me").items

    /** 고친다(같은 본문, 통째로). 상태는 그대로다 */
    suspend fun update(id: String, draft: PastRecordDraft): PersonalActivity {
        require(isUuid(id))
        return api.put("/v1/past-activity-requests/$id", draft.toBody())
    }

    /** 지운다(없어도 204). 이어진 요청을 지워도 그 활동의 참가 기록은 남는다 */
    suspend fun delete(id: String) {
        require(isUuid(id))
        api.delete("/v1/past-activity-requests/$id")
    }
}
