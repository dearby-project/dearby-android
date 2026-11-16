package io.wid.dearby.entities.contactshare

import io.wid.dearby.entities.profile.Contact
import io.wid.dearby.entities.profile.CurrentJob
import io.wid.dearby.entities.profile.ProfileContent
import io.wid.dearby.entities.profile.ProfileLink
import io.wid.dearby.entities.profile.SocialLink
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable

// 참가자 목록에서 공유(서버 contact-share.md, 계약 02 "참가자 목록에서 공유")

/** 활동의 연락처 공유(호스트가 켰는지, 목록이 닫히는 날) */
@Serializable
data class ActivityContactShare(val enabled: Boolean = false, val closesOn: String? = null)

/**
 * 내 공유 상태: [participant]면 확정된 참가자, [shown]이면 목록에 나 보이기를 켰다. [asked]면 "처음 들어가면 묻기"를 이미 물었다
 * (켜기 · 끄기 · 나중에 모두 서버에 남는다, 기기를 바꿔도 다시 묻지 않는다)
 */
@Serializable
data class MyContactShare(
    val enabled: Boolean = false,
    val participant: Boolean = false,
    val shown: Boolean = false,
    val closesOn: String? = null,
    val closed: Boolean = false,
    val asked: Boolean = false,
) {
    /** 처음 들어가면 물을지(서버 contact-share.md): 켰고 확정된 참가자이고 닫히지 않았고 보이지도 묻지도 않았다 */
    val shouldAsk: Boolean get() = enabled && participant && !closed && !shown && !asked
}

@Serializable
private data class AskedBody(val asked: Boolean = true)

/**
 * 목록 한 줄: 늘 보이는 것(핸들 · 닉네임 · 사진)과 주고받은 기록. [selfRecorded]면 참가가 본인 기록(바깥 신청 활동)이다.
 * [givenCardId]가 있으면 내가 지금 건넨 명함([givenCardName]은 그 명함의 이름, 나에게만 온다), [receivedCardId]가 있으면
 * 그 사람에게서 받은 명함. 직업 · 소개는 공개 프로필 요약이라(서버 #265) 줄마다 프로필을 따로 부르지 않는다.
 * 소셜 링크 · 링크 · 연락처는 싣지 않아 비어 있다
 */
@Serializable
data class Participant(
    override val handle: String,
    override val name: String,
    override val imageUrl: String? = null,
    val selfRecorded: Boolean = false,
    val givenCardId: String? = null,
    val receivedCardId: String? = null,
    override val bio: String? = null,
    override val employmentStatus: String? = null,
    override val currentJobs: List<CurrentJob> = emptyList(),
    override val jobSeeking: Boolean = false,
    val givenCardName: String? = null,
    override val socialLinks: List<SocialLink> = emptyList(),
    override val links: List<ProfileLink> = emptyList(),
    override val contacts: List<Contact> = emptyList(),
) : ProfileContent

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

    /** "나중에"처럼 켜지도 끄지도 않고 닫았다: 물었다고 남긴다(`PATCH …/contact-share {asked: true}`) */
    suspend fun markAsked(activityId: String): MyContactShare {
        require(isUuid(activityId))
        return api.patch("/v1/my-activities/$activityId/contact-share", AskedBody())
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
