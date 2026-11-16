package io.wid.dearby.entities.profile

import io.wid.dearby.entities.category.CategoryRef
import io.wid.dearby.entities.organization.Organization
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// 프로필 API의 모양(서버 profile.md "내 프로필" · "다른 사람 프로필"). 종류(type)는 서버가 종류를 늘려도 깨지지 않게
// 문자열로 받고, 아는 종류만 ProfileLinks가 화면 항목으로 바꾼다. 비운 선택 항목은 null이다

/** 소셜 링크. 사용자 이름(username)만 오고 주소는 앱이 붙인다. Notion만 username 대신 페이지 주소(url)가 온다 */
@Serializable
data class SocialLink(
    val type: String,
    val username: String? = null,
    val url: String? = null,
    /** 교환 전 프로필에 보일지. 다른 사람 프로필에는 오지 않는다 */
    @SerialName("public") val isPublic: Boolean = false,
)

/** 사용자가 넣은 링크(개인 사이트 · 블로그). 제목이 없으면 주소의 호스트를 이름으로 쓴다 */
@Serializable
data class ProfileLink(
    val url: String,
    val title: String? = null,
    @SerialName("public") val isPublic: Boolean = false,
)

/**
 * 연락처. value는 이메일 주소 · 전화번호(받은 그대로) · 사용자 이름 · LINE ID · WhatsApp 번호(숫자만)이고,
 * externalId는 디스코드 사용자 id(프로필 주소에 쓴다)이며 다른 종류는 null이다. verified는 이메일 · 전화만 true · false다
 * (인증을 거친 값만 true. 서버는 요청 본문의 verified를 보지 않는다)
 */
@Serializable
data class Contact(
    val type: String,
    val value: String? = null,
    val externalId: String? = null,
    @SerialName("public") val isPublic: Boolean = false,
    val verified: Boolean? = null,
)

/**
 * 현직업 한 건(서버 profile.md "직업"). [job]은 학생처럼 직무가 없으면, [rank]는 직급을 고르지 않았으면 null이다.
 * 조직 이름은 언어를 나누지 않고, 직무 · 직급 이름은 요청의 Accept-Language로 서버가 고른 글이다
 */
@Serializable
data class CurrentJob(
    val organization: Organization,
    val job: CategoryRef? = null,
    val rank: CategoryRef? = null,
)

/** 내 프로필과 다른 사람 프로필이 함께 가진 칸. 머리 화면이 둘을 같은 모양으로 그린다. [imageUrl]은 사진의 공개 주소(없으면 null) */
interface ProfileContent {
    val handle: String
    val name: String

    /** `EMPLOYED` · `STUDENT` · `UNEMPLOYED` · `FREELANCE`. 서버가 늘려도 깨지지 않게 문자열로 받고, 비웠거나 비공개면 null */
    val employmentStatus: String?

    /** 고른 순서. 다른 사람 프로필은 주인이 직업을 공개로 켠 때만 채워진다 */
    val currentJobs: List<CurrentJob>

    /** 구직 중(지금 상태와 따로 켜는 칸). 늘 불리언이고, 배포 전 서버처럼 칸이 없거나 주인이 직업을 비공개로 두면 false다 */
    val jobSeeking: Boolean
    val bio: String?
    val imageUrl: String?
    val socialLinks: List<SocialLink>
    val links: List<ProfileLink>
    val contacts: List<Contact>
}

/** 내 프로필(GET /v1/profiles/me): 모든 항목과 공개 여부, 프로필을 만든 시각(joinedAt, ISO 8601) */
@Serializable
data class MyProfile(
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
    /**
     * 희망 직무(편집은 아직 없다). 직업 공개는 지금 상태 · 현직업 · 희망 직무가 모두 비면 서버가 늘 끄므로,
     * 공개 스위치를 켜고 끌 수 있는지 가르는 데만 읽는다
     */
    val desiredJobs: List<CategoryRef> = emptyList(),
    val jobPublic: Boolean = false,
    val bioPublic: Boolean = false,
    val joinedAt: String? = null,
    /** 실명(본명). 본인만 보고, 명함에 담아 건넸을 때만 그 명함을 받은 사람에게 보인다. 없으면 null */
    val realName: String? = null,
) : ProfileContent

/** 다른 사람 프로필(GET /v1/profiles/{handle}): 핸들 · 이름과 주인이 공개로 켠 항목만 온다. 가입일은 오지 않는다 */
@Serializable
data class PublicProfile(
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
) : ProfileContent
