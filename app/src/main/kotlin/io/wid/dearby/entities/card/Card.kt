package io.wid.dearby.entities.card

import io.wid.dearby.entities.category.CategoryRef
import io.wid.dearby.entities.myactivity.Completion
import io.wid.dearby.entities.myactivity.PersonalRecord
import io.wid.dearby.entities.profile.Contact
import io.wid.dearby.entities.profile.CurrentJob
import io.wid.dearby.entities.profile.ProfileContent
import io.wid.dearby.entities.profile.ProfileLink
import io.wid.dearby.entities.profile.SocialLink
import io.wid.dearby.entities.project.Project
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// 명함 API(서버 card.md)와 명함 건네기 API(card-exchange.md)의 모양. 종류(kind · status · source)는 서버가 늘려도 깨지지 않게
// 문자열로 받는다. android.*를 쓰지 않는다

/** 한 사람이 둘 수 있는 명함 수(서버 card.md "만들기") */
const val CARD_LIMIT = 5

/** 명함 이름 글자 수(프로필의 닉네임과 같은 규칙) */
const val CARD_NAME_LIMIT = 30

/** 받은 명함의 메모 글자 수(card-exchange.md "고치기") */
const val CARD_MEMO_LIMIT = 300

/** 명함에 담은 항목 하나. [ref]는 여러 개일 수 있는 종류에서 어느 것인지이고 하나뿐인 종류는 null이다 */
@Serializable
data class CardItem(val kind: String, val ref: String? = null)

/** 항목의 종류(서버 card.md "항목"의 `kind`) */
object CardItemKind {
    const val REAL_NAME = "REAL_NAME"
    const val EMPLOYMENT_STATUS = "EMPLOYMENT_STATUS"
    const val CURRENT_JOB = "CURRENT_JOB"
    const val DESIRED_JOBS = "DESIRED_JOBS"
    const val JOB_SEEKING = "JOB_SEEKING"
    const val BIO = "BIO"
    const val SOCIAL_LINK = "SOCIAL_LINK"
    const val LINK = "LINK"
    const val CONTACT = "CONTACT"
    const val PARTICIPATING_ACTIVITIES = "PARTICIPATING_ACTIVITIES"
    const val PAST_ACTIVITIES = "PAST_ACTIVITIES"
    const val PROJECT = "PROJECT"
}

/** 내 명함. 이름과 id는 주인만 본다. [items]의 순서는 서버가 정한다 */
@Serializable
data class Card(
    val id: String,
    val name: String,
    @SerialName("default") val isDefault: Boolean = false,
    val items: List<CardItem> = emptyList(),
)

@Serializable
data class CardList(val items: List<Card> = emptyList())

/** 누구에게나 늘 보이는 것(핸들 · 닉네임 · 사진). 찍은 사람 · 받은 사람을 가리킬 때 온다 */
@Serializable
data class CardPerson(val handle: String, val name: String, val imageUrl: String? = null)

/** 일회용 교환 코드. [code]는 이 응답에 한 번만 나오고 [expiresAt]은 ISO 8601 시각이다 */
@Serializable
data class ExchangeCode(val code: String, val expiresAt: String)

/** 내가 가장 최근에 만든 코드의 상태(card-exchange.md "코드 상태"). `USED`일 때만 아래 칸이 채워진다 */
@Serializable
data class ExchangeCodeStatus(
    /** `ACTIVE` · `USED` · `EXPIRED` · `NONE` */
    val status: String,
    val expiresAt: String? = null,
    /** 찍어서 내 명함을 받은 사람. 그 사이 탈퇴했거나 가입하지 않은 사람(게스트)이면 null */
    val redeemedBy: CardPerson? = null,
    /** 가입하지 않은 사람(게스트)이 웹에서 받았다. 그 사람이 가입해 옮기면 false가 되고 [redeemedBy]가 온다 */
    val redeemedByGuest: Boolean = false,
    /**
     * 내가 그 사람에게서 받은 명함의 id. 그 사람이 "나도 명함 주기"를 하기 전이면 null이다. 전에 받은 적이 있는 사이면
     * 찍힌 순간부터 온다
     */
    val receivedCardId: String? = null,
    /** 내가 그 사람에게 건넨 명함의 id(거두기에 쓴다). 그 사람이 그 사이 뺐으면 null */
    val givenCardId: String? = null,
) {
    companion object {
        const val USED = "USED"
        const val ACTIVE = "ACTIVE"
    }
}

/** 만난 활동 · 명함에 담긴 활동의 요약. 활동 요약의 다른 칸은 읽지 않는다(화면은 이름만 쓴다) */
@Serializable
data class CardActivity(val id: String, val name: String, val program: CardProgram? = null)

@Serializable
data class CardProgram(val name: String? = null)

/**
 * 명함에 담긴 활동 기록의 한 줄. [selfRecorded]는 주최 측이 승인한 신청이 아니라 본인이 남긴 기록이다.
 * [completion]은 수료 표시(서버 #266, 내 활동의 수료와 같은 모양)이고 수료가 아니면 null이다.
 * 목록에 없는 지난 활동의 개인 기록(`kind: PERSONAL`)은 [activity]가 null이고 값은 [personal]에 있다(서버 card-exchange.md)
 */
@Serializable
data class CardActivityEntry(
    val activity: CardActivity? = null,
    val selfRecorded: Boolean = false,
    val completion: Completion? = null,
    val kind: String = "ACTIVITY",
    val personal: PersonalRecord? = null,
)

/**
 * 건넨 사람의 지금 프로필에서 나에게 보이는 것(card-exchange.md "받은 사람에게 보이는 것"). 받지 못한 항목은 비어 있는 것과
 * 구분되지 않는다. 목록의 한 줄은 핸들 · 닉네임 · 사진 · 실명 · 지금 상태 · 현직업만 채워져 온다
 */
@Serializable
data class ReceivedProfile(
    override val handle: String,
    override val name: String,
    override val employmentStatus: String? = null,
    override val currentJobs: List<CurrentJob> = emptyList(),
    override val jobSeeking: Boolean = false,
    override val bio: String? = null,
    override val socialLinks: List<SocialLink> = emptyList(),
    override val links: List<ProfileLink> = emptyList(),
    override val contacts: List<Contact> = emptyList(),
    override val imageUrl: String? = null,
    val desiredJobs: List<CategoryRef> = emptyList(),
    val realName: String? = null,
    val participatingActivities: List<CardActivityEntry> = emptyList(),
    val pastActivities: List<CardActivityEntry> = emptyList(),
    val projects: List<Project> = emptyList(),
) : ProfileContent

/**
 * 받은 명함(연락처함의 한 줄이자 하나 보기). [id]는 건넨 기록의 id이고 [metAt]은 처음 교환한 시각(ISO 8601)이다.
 * [activity]는 만난 활동(없으면 null), [memo]는 내 메모, [givenCard]는 내가 이 사람에게 지금 건넨 내 명함이다
 * (건넨 적이 없거나 거뒀으면 null: 화면은 "나도 명함 주기"를 보인다)
 */
@Serializable
data class ReceivedCard(
    val id: String,
    val metAt: String,
    val source: String? = null,
    val activity: CardActivity? = null,
    val memo: String? = null,
    val givenCard: GivenCardRef? = null,
    val profile: ReceivedProfile,
)

/**
 * 받은 명함에 함께 오는, 내가 그 사람에게 건넨 내 명함. [id]는 건넨 기록의 id(바꾸기 · 거두기에 쓴다)이고
 * [cardId] · [cardName]은 내 명함의 id와 이름이다(나에게만 온다)
 */
@Serializable
data class GivenCardRef(
    val id: String,
    val cardId: String? = null,
    val cardName: String? = null,
    val givenAt: String? = null,
)

@Serializable
data class ReceivedCardList(val items: List<ReceivedCard> = emptyList())

/**
 * 건넨 명함. [cardId]가 null이면 거둔 것이다. 가입하지 않은 사람(게스트)이 받았으면 [receiver]가 null이고 [guest]가 true다
 * (그 사람이 가입해 옮기면 같은 id로 [receiver]가 채워진다)
 */
@Serializable
data class GivenCard(
    val id: String,
    val receiver: CardPerson? = null,
    val guest: Boolean = false,
    val cardId: String? = null,
)

@Serializable
data class GivenCardList(val items: List<GivenCard> = emptyList())
