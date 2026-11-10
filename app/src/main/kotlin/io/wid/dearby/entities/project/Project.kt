package io.wid.dearby.entities.project

import kotlinx.serialization.Serializable

// 프로젝트 API의 모양(서버 project.md "프로젝트"). 열거 값은 서버가 늘려도 깨지지 않게 문자열로 받는다

/** 관련 앱. iconUrl은 App Store에서 찾은 앱에만 있다(없으면 이름 첫 글자). name은 찾지 못한 앱을 위해 null일 수 있다 */
@Serializable
data class RelatedApp(
    /** APP_STORE · GOOGLE_PLAY · WEB */
    val appLinkType: String,
    /** IOS · ANDROID · WEB */
    val appPlatform: String,
    val url: String,
    val name: String? = null,
    val iconUrl: String? = null,
    val developer: String? = null,
    val released: Boolean? = null,
    /** LINK · PLAY_CONSOLE · APP_STORE_CONNECT */
    val appSource: String? = null,
)

/**
 * GitHub 저장소. repositoryRole(OWNER · CONTRIBUTOR)은 서버가 GitHub 기록으로 정하고, 정하지 못했으면 null이다.
 * verified는 서버가 그 역할을 확인했을 때만 true. 기여 수는 주인이 연결한 GitHub 계정이 한 커밋 · 이슈 · PR 수이고 세지 않았으면 null이다
 */
@Serializable
data class Repository(
    val fullName: String,
    val repositoryRole: String? = null,
    val verified: Boolean = false,
    val commitCount: Int? = null,
    val issueCount: Int? = null,
    val pullRequestCount: Int? = null,
    val countedAt: String? = null,
)

/** 프로젝트. from · to는 "2025-03" 모양의 연 · 월이고 to가 null이면 진행 중이다 */
@Serializable
data class Project(
    val id: String,
    val name: String,
    val from: String,
    val to: String? = null,
    val relatedApps: List<RelatedApp> = emptyList(),
    val gitHubRepositories: List<Repository> = emptyList(),
)

/** 연 · 월 한 칸. 서버의 "2025-03" 모양과 오간다. 비교는 시간 순서다 */
@Serializable
data class YearMonth(val year: Int, val month: Int) : Comparable<YearMonth> {
    /** 서버 모양 `2025-03`. 서버는 java.time.YearMonth로 읽으므로 연은 네 자리, 월은 두 자리다 */
    val apiValue: String get() = String.format(java.util.Locale.ROOT, "%04d-%02d", year, month)

    /** 화면 글: `2025년 3월` */
    val label: String get() = "${year}년 ${month}월"

    override fun compareTo(other: YearMonth): Int =
        compareValuesBy(this, other, YearMonth::year, YearMonth::month)

    companion object {
        /** 읽을 수 없는 값은 null */
        fun parse(value: String?): YearMonth? {
            val parts = value?.split('-')?.takeIf { it.size == 2 } ?: return null
            val year = parts[0].toIntOrNull() ?: return null
            val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
            return YearMonth(year, month)
        }

        fun current(now: java.time.YearMonth = java.time.YearMonth.now()) =
            YearMonth(now.year, now.monthValue)
    }
}

/** 작업 기간: "2025년 3월 ~ 진행 중", 같은 해면 끝의 연도를 뺀다("2025년 9월 ~ 11월"). 연 · 월을 읽을 수 없으면 읽은 그대로 보인다 */
fun period(from: String, to: String?): String {
    val start = YearMonth.parse(from) ?: return from
    if (to == null) return "${start.label} ~ 진행 중"
    if (to == from) return start.label
    val end = YearMonth.parse(to) ?: return start.label
    val endLabel = if (end.year == start.year) "${end.month}월" else end.label
    return "${start.label} ~ $endLabel"
}
