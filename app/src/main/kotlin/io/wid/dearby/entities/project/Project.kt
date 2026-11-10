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

/** 작업 기간: "2025년 3월 ~ 진행 중", 같은 해면 끝의 연도를 뺀다("2025년 9월 ~ 11월"). 연 · 월을 읽을 수 없으면 읽은 그대로 보인다 */
fun period(from: String, to: String?): String {
    val start = yearMonth(from) ?: return from
    val startLabel = "${start.first}년 ${start.second}월"
    if (to == null) return "$startLabel ~ 진행 중"
    if (to == from) return startLabel
    val end = yearMonth(to) ?: return startLabel
    val endLabel = if (end.first ==
        start.first
    ) {
        "${end.second}월"
    } else {
        "${end.first}년 ${end.second}월"
    }
    return "$startLabel ~ $endLabel"
}

private fun yearMonth(value: String): Pair<Int, Int>? {
    val (year, month) = value.split('-').takeIf { it.size == 2 } ?: return null
    return (year.toIntOrNull() ?: return null) to (month.toIntOrNull() ?: return null)
}
