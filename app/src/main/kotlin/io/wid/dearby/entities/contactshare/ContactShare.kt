package io.wid.dearby.entities.contactshare

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable

// 참가자 목록에서 공유(서버 contact-share.md, 계약 02 "참가자 목록에서 공유")

/** 활동의 연락처 공유(호스트가 켰는지, 목록이 닫히는 날) */
@Serializable
data class ActivityContactShare(val enabled: Boolean = false, val closesOn: String? = null)

/** 내 공유 상태: [participant]면 확정된 참가자, [shown]이면 목록에 나 보이기를 켰다 */
@Serializable
data class MyContactShare(
    val enabled: Boolean = false,
    val participant: Boolean = false,
    val shown: Boolean = false,
    val closesOn: String? = null,
    val closed: Boolean = false,
)

/**
 * 목록 한 줄: 늘 보이는 것(핸들 · 닉네임 · 사진)과 주고받은 기록. [selfRecorded]면 참가가 본인 기록(바깥 신청 활동)이다.
 * [givenCardId]가 있으면 내가 지금 건넨 명함, [receivedCardId]가 있으면 그 사람에게서 받은 명함
 */
@Serializable
data class Participant(
    val handle: String,
    val name: String,
    val imageUrl: String? = null,
    val selfRecorded: Boolean = false,
    val givenCardId: String? = null,
    val receivedCardId: String? = null,
)

@Serializable
data class ParticipantList(val items: List<Participant> = emptyList(), val totalCount: Int = 0)

@Serializable
private data class GiftBody(val handle: String, val cardId: String? = null)

class ContactShareApi(private val api: ApiClient) {
    suspend fun activity(activityId: String): ActivityContactShare {
        require(isUuid(activityId))
        return api.get("/v1/activities/$activityId/contact-share", authenticated = false)
    }

    suspend fun mine(activityId: String): MyContactShare {
        require(isUuid(activityId))
        return api.get("/v1/my-activities/$activityId/contact-share")
    }

    /** 목록에 나 보이기를 켜거나([on]) 끈다 */
    suspend fun setShown(activityId: String, on: Boolean): MyContactShare {
        require(isUuid(activityId))
        return api.decode(
            api.send(if (on) "PUT" else "DELETE", "/v1/my-activities/$activityId/contact-share"),
        )
    }

    /** 나도 켰어야 본다(409 `CONTACT_SHARE_OFF`) */
    suspend fun list(activityId: String): List<Participant> {
        require(isUuid(activityId))
        return api.get<ParticipantList>("/v1/activities/$activityId/contact-list").items
    }

    /** 목록의 [handle]에게 명함을 건넨다([cardId]가 없으면 먼저 골라 둘 명함). 그 사람의 목록 한 줄을 돌려준다 */
    suspend fun give(activityId: String, handle: String, cardId: String?): Participant {
        require(isUuid(activityId))
        return api.post("/v1/activities/$activityId/card-gifts", GiftBody(handle, cardId))
    }
}
