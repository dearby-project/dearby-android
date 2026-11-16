package io.wid.dearby.entities.affiliation

import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.OffsetDateTime

// 소속 인증과 동아리 등록 요청(서버 affiliation.md, 계약 02 "조직"의 "소속" · "동아리")

/**
 * 기관 이메일로 인증한 소속 하나. 회원과 조직마다 하나이고 1년마다 다시 인증한다(계약 [미정 D-19]). 기한이 지나면 [expired]가
 * true이고 소속이 아니다(지우지는 않고 다시 인증하면 이어진다). 주소는 저장하지 않고 [emailDomain]만 둔다
 */
@Serializable
data class Affiliation(
    val id: String,
    val organization: Organization,
    val emailDomain: String,
    val verifiedAt: String,
    val expiresAt: String,
    val expired: Boolean = false,
) {
    val expiresInstant: Instant? get() = runCatching {
        OffsetDateTime.parse(expiresAt).toInstant()
    }.getOrNull()
}

/** 동아리의 소속: 그 동아리 프로그램에 참가 중이거나 수료한 기록마다 하나([activity]는 "○○ 동아리 26기" 같은 회차) */
@Serializable
data class ClubAffiliation(
    val organization: Organization,
    val activity: ActivitySummary,
    /** 수집한 활동의 본인 기록으로 생긴 소속("본인이 기록함") */
    val selfRecorded: Boolean = false,
)

@Serializable
data class MyAffiliations(
    val verified: List<Affiliation> = emptyList(),
    val clubs: List<ClubAffiliation> = emptyList(),
)

/** 동아리 등록 요청. [status]는 `PENDING`(확인 중) · `APPROVED`(등록됨, [organizationId]가 그 동아리) · `REJECTED`([reason]) */
@Serializable
data class ClubRequest(
    val id: String,
    val name: String,
    val description: String? = null,
    val officialUrl: String,
    val parentOrganizationId: String? = null,
    val status: String,
    val organizationId: String? = null,
    val reason: String? = null,
    val createdAt: String,
    val decidedAt: String? = null,
) {
    val pending: Boolean get() = status == "PENDING"
    val approved: Boolean get() = status == "APPROVED"
    val rejected: Boolean get() = status == "REJECTED"
}

@Serializable
internal data class ClubRequestList(val items: List<ClubRequest> = emptyList())

@Serializable
internal data class AffiliationBody(val organizationId: String, val idToken: String)

@Serializable
internal data class ClubRequestBody(
    val name: String,
    val description: String? = null,
    val officialUrl: String,
    val parentOrganizationId: String? = null,
)

/** 동아리 등록 요청의 입력 규칙(서버 affiliation.md "동아리 등록 요청"): 이름 한 줄 100자, 소개 1000자(선택), 공식 링크 https 500자 */
object ClubRequestRules {
    const val NAME_MAX = 100
    const val DESCRIPTION_MAX = 1000
    const val URL_MAX = 500

    fun validUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.length in 9..URL_MAX && trimmed.startsWith("https://") &&
            !trimmed.any(Char::isWhitespace)
    }

    fun validParent(id: String?): Boolean = id == null || isUuid(id)
}
