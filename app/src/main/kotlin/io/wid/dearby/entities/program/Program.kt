package io.wid.dearby.entities.program

import kotlinx.serialization.Serializable

// 프로그램 API의 모양(서버 program.md "프로그램"). 활동 응답의 `program`이 이 모양 그대로 실린다.
// 열거 값(kind · mode)은 서버가 늘려도 목록 전체가 깨지지 않게 문자열로 받는다

/** 커버 · 로고 이미지. 크기는 저해상도 이미지를 가릴 때 쓴다 */
@Serializable
data class ProgramImage(val url: String, val width: Int? = null, val height: Int? = null)

@Serializable
data class ProgramTag(val id: String, val name: String)

/** 조직 요약 다섯 칸(서버 organization.md "요약") */
@Serializable
data class OrganizationSummary(
    val id: String,
    val name: String,
    val logoUrl: String? = null,
    val brandColor: String? = null,
    val initial: String? = null,
)

/**
 * 프로그램을 여는 조직. [logoUrl]은 "보여 줄 로고"다(없으면 상위 조직의 것이 이어진다, organization.md "로고 이어 쓰기").
 * [ancestors]는 상위 조직 사슬(최상위가 맨 앞)이고 최상위 조직이면 비어 있다
 */
@Serializable
data class ProgramOrganization(
    val id: String,
    val name: String,
    val logoUrl: String? = null,
    val brandColor: String? = null,
    /** 로고가 없을 때 썸네일에 쓰는 한 글자 */
    val initial: String? = null,
    val ancestors: List<OrganizationSummary> = emptyList(),
)

/**
 * 조직 없이 사용자가 직접 연 프로그램의 주최(서버 직접 개설). [type]은 `ORGANIZATION` · `USER`.
 * 서버가 모양을 확정하기 전이라 이름 말고는 모두 없어도 읽는다
 */
@Serializable
data class ProgramHost(
    val type: String? = null,
    val name: String? = null,
    val logoUrl: String? = null,
    val brandColor: String? = null,
    val initial: String? = null,
)

/** 프로그램의 활동 개수: 지금 모집 중 · 모집 예정 · 그 밖(지난 3년) */
@Serializable
data class ActivityCounts(val open: Int, val upcoming: Int, val closed: Int)

@Serializable
data class Program(
    val id: String,
    val name: String,
    /** `BOOTCAMP` · `CONFERENCE` 같은 종류. 글은 [ProgramKind] */
    val kind: String,
    /** 종류가 속한 목록: `PROGRAM` · `EVENT` */
    val mode: String? = null,
    /** 한 줄 설명 */
    val description: String? = null,
    /** 브랜드 색 `#RRGGBB` */
    val brandColor: String? = null,
    val cover: ProgramImage? = null,
    val logo: ProgramImage? = null,
    val websiteUrl: String? = null,
    val tags: List<ProgramTag> = emptyList(),
    /** 사용자가 직접 연 프로그램은 조직이 없어 null이고 [host]가 대신한다 */
    val organization: ProgramOrganization? = null,
    val host: ProgramHost? = null,
    /** 활동 개수(프로그램 화면의 개수 줄). 응답에 없으면 null */
    val activityCounts: ActivityCounts? = null,
    /** 최근 활동 날짜 `yyyy-MM-dd`. 활동이 없으면 null */
    val latestActivityDate: String? = null,
)

/** 주최 이름: 조직, 없으면 직접 연 사용자. 둘 다 없으면 null */
val Program.hostName: String?
    get() = (organization?.name ?: host?.name)?.takeIf { it.isNotBlank() }
