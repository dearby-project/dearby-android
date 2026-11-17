package io.wid.dearby.entities.myactivity

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable

/** 담기 · 바꾸기 본문(participation.md "PUT /v1/my-activities/{activityId}"). 전체 바꾸기라 지금의 [trackIds]를 늘 함께 보낸다 */
@Serializable
private data class SaveBody(val saveType: SaveType, val trackIds: List<String>)

/** 로그인한 사용자의 내 활동(지원함 · 찜). 401이면 [ApiClient]가 refresh를 한 번 한다 */
class MyActivityApi(private val api: ApiClient) {
    /** 홈의 내 활동(지원 중 · 참가 중 카드): 참여 중 · 대기 중 · 선발 중만, 서버 상태 순(`sort=STATUS`) 앞의 20건. 찜 · 끝난 활동은 뺀다 */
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
    suspend fun history(): List<MyActivityItem> {
        val all = LinkedHashMap<String, MyActivityItem>()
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
            result.items.forEach { all.putIfAbsent(it.rowKey, it) }
            page++
        } while (result.items.size == HISTORY_PAGE_SIZE && all.size < result.totalCount)
        return all.values.toList()
    }

    /** 그 활동의 내 기록(캘린더에만 넣은 것 포함). 담지 않았으면 null(404 `MY_ACTIVITY_NOT_FOUND`) */
    suspend fun get(activityId: String): MyActivity? {
        require(isUuid(activityId))
        return try {
            api.get("/v1/my-activities/$activityId")
        } catch (e: ApiException) {
            if (e.status == 404) null else throw e
        }
    }

    /**
     * 담거나 담은 방식 · 고른 구분을 통째로 바꾼다(participation.md "담은 방식과 전이" · "고른 구분"). [saveType]은 서버 값 그대로 보낸다.
     * 응답의 trackIds는 묶음 순서다. 앱 참여 활동을 신청 없이 지원함으로 담으면 409 `USE_APPLICATION`, 신청한 기록의 방식을 바꾸면 409 `APPLICATION_EXISTS`
     */
    suspend fun put(activityId: String, saveType: SaveType, trackIds: List<String>): MyActivity {
        require(isUuid(activityId))
        return api.put("/v1/my-activities/$activityId", SaveBody(saveType, trackIds))
    }

    /** 내 활동에서 뺀다. 고른 구분과 단계 기록도 함께 지워진다. 담지 않았어도 성공(204)이다 */
    suspend fun delete(activityId: String) {
        require(isUuid(activityId))
        api.delete("/v1/my-activities/$activityId")
    }

    /**
     * 선발 단계에 내 결과를 남기거나 바꾼다(participation.md "PUT · DELETE /v1/stage-records/{scheduleId}"). 그 일정이 딸린 활동의
     * 내 활동을 돌려준다. 지원함이 아니면 409 `NOT_APPLIED`, 고른 구분에 없는 일정이면 409 `STAGE_NOT_IN_MY_SCHEDULES`
     */
    suspend fun recordStage(scheduleId: String, statusOptionId: String): MyActivity {
        require(isUuid(scheduleId))
        return api.put("/v1/stage-records/$scheduleId", StageRecordBody(statusOptionId))
    }

    /** 남긴 결과를 지워 대기로 되돌린다(기록이 없어도 200). 내 활동을 돌려준다 */
    suspend fun clearStage(scheduleId: String): MyActivity {
        require(isUuid(scheduleId))
        return api.decode(api.send("DELETE", "/v1/stage-records/$scheduleId"))
    }

    /**
     * 수집한 활동(`EXTERNAL`)에서 본인이 수료를 남기거나([on]) 지운다(participation.md "수료"). 내 활동을 돌려준다.
     * 참가자가 아니면 409 `NOT_PARTICIPANT`, 이벤트면 `NOT_PROGRAM`, 앱 참여 활동이면 `APP_JOIN_ACTIVITY`
     */
    suspend fun setCompletion(activityId: String, on: Boolean): MyActivity {
        require(isUuid(activityId))
        val path = "/v1/my-activities/$activityId/completion"
        return api.decode(api.send(if (on) "PUT" else "DELETE", path))
    }

    /**
     * "참여했어요"(participation.md "참여했어요"): 수집한 활동이면 참가 확정 + [completed]면 본인 수료, 호스트가 연 활동이면 호스트에게
     * 참여 확인 요청(`confirmationRequest`, `approvalStatus: PENDING`)이다. 내 활동을 돌려준다. 모집 중인 호스트 활동은 409 `USE_APPLICATION`,
     * 대기 중인 신청이 있으면 409 `APPLICATION_EXISTS`, 거절된 신청 · 요청이 있으면 409 `APPLICATION_REJECTED`, 이벤트에 수료는 409 `NOT_PROGRAM`
     */
    suspend fun attend(activityId: String, completed: Boolean): MyActivity {
        require(isUuid(activityId))
        return api.put("/v1/my-activities/$activityId/attendance", AttendanceBody(completed))
    }

    /** "참여했어요"를 거둔다(수집한 활동의 참가 확정과 본인 수료). 호스트 활동이면 409 `APP_JOIN_ACTIVITY`(요청은 [delete]로 뺀다) */
    suspend fun unattend(activityId: String): MyActivity {
        require(isUuid(activityId))
        return api.decode(api.send("DELETE", "/v1/my-activities/$activityId/attendance"))
    }

    companion object {
        const val PAGE_SIZE = 20
        const val HISTORY_PAGE_SIZE = 100
    }
}

@Serializable
private data class AttendanceBody(val completed: Boolean)

@Serializable
private data class StageRecordBody(val statusOptionId: String)
