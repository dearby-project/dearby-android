package io.wid.dearby.entities.card

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

// 모든 칸의 기본값이 null이어야 한다: ApiClient의 Json은 기본값과 같은 칸을 쓰지 않아(encodeDefaults = false) 뺀 칸은 "그대로"다

@Serializable
private data class CardBody(
    val name: String? = null,
    val items: List<CardItem>? = null,
    @SerialName("default") val isDefault: Boolean? = null,
)

@Serializable
private data class CodeBody(val cardId: String? = null, val activityId: String? = null)

@Serializable
private data class ExchangeBody(val code: String)

@Serializable
private data class GiveBody(val cardId: String)

@Serializable
private data class ClaimBody(val code: String)

@Serializable
private data class ClaimResult(val receivedCardIds: List<String> = emptyList())

// 코틀린 null은 본문에서 빠지므로(= 그대로) 만난 활동을 떼려면 JsonNull을 싣는다
@Serializable
private data class ReceivedPatch(val memo: String? = null, val activityId: JsonElement? = null)

/**
 * 서버 card.md · card-exchange.md의 API. 모두 로그인한 사용자용이고 프로필이 없으면 404 `PROFILE_NOT_FOUND`다.
 * id는 경로에 넣기 전에 UUID 모양인지 본다(조각에 `/` 등이 들어가지 않게)
 */
class CardApi(private val api: ApiClient) {
    /** 내 명함 목록: 기본 명함이 맨 앞이고 나머지는 만든 순서다. 하나도 없으면 서버가 빈 기본 명함을 만들어 준다 */
    suspend fun mine(): List<Card> = api.get<CardList>("/v1/cards/me").items

    /** 건넬 때 먼저 골라 둘 명함: 그 활동에서 마지막으로 건넨 명함 → 어디서든 마지막으로 건넨 명함 → 기본 명함 */
    suspend fun suggested(activityId: String?): Card = api.get(
        "/v1/cards/suggested",
        query = activityId?.let { mapOf("activityId" to it) } ?: emptyMap(),
    )

    /** 명함을 만든다. 이미 5장이면 409 `CARD_LIMIT_REACHED` */
    suspend fun create(name: String, items: List<CardItem>, isDefault: Boolean): Card =
        api.post("/v1/cards", CardBody(name, items, isDefault.takeIf { it }))

    /** 보낸 칸만 바꾼다. [items]는 통째로 바뀐다. 기본 명함으로 정하려면 [isDefault]에 true를 보낸다 */
    suspend fun update(
        cardId: String,
        name: String? = null,
        items: List<CardItem>? = null,
        isDefault: Boolean? = null,
    ): Card {
        require(isUuid(cardId))
        return api.patch("/v1/cards/$cardId", CardBody(name, items, isDefault))
    }

    /**
     * 명함을 지운다. 건넨 기록이 있으면 받은 사람들에게 무엇을 보일지 함께 정한다: [moveTo](내 다른 명함으로 바꾼다)나
     * [revoke](거둔다). 둘 다 없는데 건넨 기록이 있으면 409 `CARD_IN_USE`, 기본 명함이면 409 `DEFAULT_CARD_REQUIRED`
     */
    suspend fun delete(cardId: String, moveTo: String? = null, revoke: Boolean = false) {
        require(isUuid(cardId) && (moveTo == null || isUuid(moveTo)))
        val query = buildMap {
            if (moveTo != null) put("moveTo", moveTo)
            if (revoke) put("revoke", "true")
        }
        api.send("DELETE", "/v1/cards/$cardId", query = query)
    }

    /** 일회용 코드를 만든다(60초, 한 번). 앞서 만든 안 쓴 코드는 그 자리에서 못 쓰게 된다 */
    suspend fun createCode(cardId: String?, activityId: String?): ExchangeCode =
        api.post("/v1/card-exchange-codes", CodeBody(cardId, activityId))

    suspend fun codeStatus(): ExchangeCodeStatus = api.get("/v1/card-exchange-codes/current")

    /** 내 안 쓴 코드를 못 쓰게 한다(QR 화면을 닫을 때). 끌 것이 없어도 성공이다 */
    suspend fun revokeCode() = api.delete("/v1/card-exchange-codes/current")

    /**
     * QR에서 읽은 [code]로 QR을 띄운 사람의 명함을 받고 방금 받은 명함을 돌려준다. 내 명함은 건네지지 않는다(나도 명함 주기는
     * [give]). 못 쓰는 코드는 400 `CARD_EXCHANGE_CODE_INVALID`, 내 코드는 400 `CARD_EXCHANGE_SELF`,
     * 횟수 제한은 429 `CARD_EXCHANGE_RATE_LIMITED`, 프로필이 없으면 404 `PROFILE_NOT_FOUND`(코드는 쓰이지 않은 채 남는다)
     */
    suspend fun exchange(code: String): ReceivedCard =
        api.post("/v1/card-exchanges", ExchangeBody(code))

    /**
     * 나도 명함 주기: 받은 명함([receivedId])을 건넨 사람에게 내 명함을 건넨다. [cardId]가 null이면 본문 없이 보내 서버가
     * 먼저 골라 둘 명함을 쓴다. 이미 건넨 상태면 [cardId]로 바꾸고(null이면 그대로) 받은 명함을 돌려준다(`givenCard`가 채워진다)
     */
    suspend fun give(receivedId: String, cardId: String?): ReceivedCard {
        require(isUuid(receivedId) && (cardId == null || isUuid(cardId)))
        val path = "/v1/received-cards/$receivedId/given-card"
        return if (cardId == null) api.put(path) else api.put(path, GiveBody(cardId))
    }

    /**
     * 웹에서 가입하지 않은 채 받아 둔 명함을 이 계정의 받은 명함으로 옮기고 옮긴 받은 명함의 id를 돌려준다(이관 코드 [code]는
     * 본문에만 싣는다). 코드를 쓸 수 없으면 400 `GUEST_CLAIM_INVALID`, 프로필이 없으면 404 `PROFILE_NOT_FOUND`(코드는 남는다)
     */
    suspend fun claimGuest(code: String): List<String> =
        api.post<ClaimBody, ClaimResult>("/v1/guest/claims", ClaimBody(code)).receivedCardIds

    /** 연락처함: 최근에 처음 만난 순 */
    suspend fun received(): List<ReceivedCard> =
        api.get<ReceivedCardList>("/v1/received-cards").items

    suspend fun received(id: String): ReceivedCard {
        require(isUuid(id))
        return api.get("/v1/received-cards/$id")
    }

    /** 메모를 바꾼다(빈 문자열이면 비운다) */
    suspend fun setMemo(id: String, memo: String): ReceivedCard {
        require(isUuid(id))
        return api.patch("/v1/received-cards/$id", ReceivedPatch(memo = memo))
    }

    /** 만난 활동을 붙이거나([activityId]) 뗀다(null). 내가 참가한 활동이 아니면 400 `MET_ACTIVITY_NOT_PARTICIPATED` */
    suspend fun setMetActivity(id: String, activityId: String?): ReceivedCard {
        require(isUuid(id))
        val value = activityId?.let(::JsonPrimitive) ?: JsonNull
        return api.patch("/v1/received-cards/$id", ReceivedPatch(activityId = value))
    }

    /** 받은 명함을 뺀다. 메모도 함께 사라지고 되살릴 수 없다 */
    suspend fun removeReceived(id: String) {
        require(isUuid(id))
        api.delete("/v1/received-cards/$id")
    }

    /** 건넨 명함 목록(거둔 기록은 `cardId`가 null) */
    suspend fun given(): List<GivenCard> = api.get<GivenCardList>("/v1/given-cards").items

    /** 건넨 명함을 거둔다. 상대에게는 공개 프로필만 보이고 알리지 않는다 */
    suspend fun revokeGiven(id: String) {
        require(isUuid(id))
        api.delete("/v1/given-cards/$id")
    }
}
