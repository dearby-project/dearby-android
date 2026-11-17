package io.wid.dearby.entities.program

import io.wid.dearby.entities.organization.Organization
import kotlinx.serialization.Serializable

// 프로그램 API의 모양(서버 program.md "프로그램"). 활동 응답의 `program`이 이 모양 그대로 실린다.
// 열거 값(kind · mode)은 서버가 늘려도 목록 전체가 깨지지 않게 문자열로 받는다

/** 커버 · 로고 이미지. 크기는 저해상도 이미지를 가릴 때 쓴다 */
@Serializable
data class ProgramImage(val url: String, val width: Int? = null, val height: Int? = null)

@Serializable
data class ProgramTag(val id: String, val name: String)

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
    /** 소개 세 칸(이런 분께 추천해요 · 미리 알면 좋아요 · 얻어 가는 것). 화면이 아직 그리지 않는다(시안에 칸이 없다) */
    val recommendedFor: List<String> = emptyList(),
    val goodToKnow: List<String> = emptyList(),
    val takeaways: List<String> = emptyList(),
    /** 브랜드 색 `#RRGGBB` */
    val brandColor: String? = null,
    val cover: ProgramImage? = null,
    val logo: ProgramImage? = null,
    val websiteUrl: String? = null,
    val tags: List<ProgramTag> = emptyList(),
    /** 사용자가 직접 연 프로그램은 조직이 없어 null이고 [host]가 대신한다 */
    val organization: Organization? = null,
    val host: ProgramHost? = null,
    /** 활동 개수(프로그램 화면의 개수 줄). 응답에 없으면 null */
    val activityCounts: ActivityCounts? = null,
    /** 최근 활동 날짜 `yyyy-MM-dd`. 활동이 없으면 null */
    val latestActivityDate: String? = null,
    /** 프로그램 한 건(`GET /v1/programs/{id}`)에만 온다: 팔로워 수(서버 follow.md). 그 밖의 응답에는 없어 0이다 */
    val followerCount: Int = 0,
    /** 프로그램 한 건에만 온다: 내가 팔로우했는지. 비로그인이거나 한 건이 아니면 null */
    val following: Boolean? = null,
)

/** 프로그램 이름 검색의 한 쪽(쓰는 칸만) */
@Serializable
data class ProgramSearchPage(val items: List<Program> = emptyList())

/** 주최 이름: 조직, 없으면 직접 연 사용자. 둘 다 없으면 null */
val Program.hostName: String?
    get() = (organization?.name ?: host?.name)?.takeIf { it.isNotBlank() }

/**
 * `GET /v1/organizations/{id}/programs`의 한 쪽. [totalCount]는 그 조직에 바로 딸린 프로그램 수이고,
 * [activityCounts]는 그 프로그램 전부의 활동 개수 합이다(쪽의 합이 아니다)
 */
@Serializable
data class ProgramPage(
    val items: List<Program>,
    val totalCount: Int,
    val activityCounts: ActivityCounts,
)
