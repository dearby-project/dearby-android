package io.wid.dearby.entities.project

import kotlinx.serialization.Serializable

// 프로젝트 만들기 · 고치기(서버 project.md "만들기·고치기 본문")의 폼 값, 요청 본문, 입력 규칙. android.*를 쓰지 않는다.
// 고치기도 폼 하나를 통째로 보낸다(본문에서 빠진 관련 앱 · 저장소는 서버가 지운다).
// 역할 · 확인 · 기여 수 · 출처는 서버가 정하므로 보내지 않는다. 아이콘 업로드(`iconUploadId`)는 만들지 않았다:
// 칸을 빼면 저장한 아이콘이 그대로이고 null을 보내면 지워지므로 이 본문에는 아예 없다

/** 서버 규칙의 상한(서버 project.md) */
object ProjectLimits {
    const val NAME = 100
    const val APP_NAME = 200
    const val APP_URL = 1000

    /** 한 사용자의 프로젝트 */
    const val PROJECTS = 20

    /** 한 프로젝트의 관련 앱 · 저장소 */
    const val ITEMS = 10

    /** 직접 넣는 저장소 이름 입력 길이(`소유자/저장소`는 140자 안) */
    const val REPOSITORY_INPUT = 140
}

/** 프로젝트 만들기 · 고치기 본문. `to`가 null이면 키를 보내지 않는다(= 진행 중, ApiClient의 Json은 기본값을 쓰지 않는다) */
@Serializable
data class ProjectBody(
    val name: String,
    val from: String,
    val to: String? = null,
    val relatedApps: List<App> = emptyList(),
    val gitHubRepositories: List<Repo> = emptyList(),
) {
    /** `name`은 Google Play · 웹과 App Store에서 찾지 못한 앱에 필수다. 고치기에서도 저장된 이름을 늘 보낸다 */
    @Serializable
    data class App(val url: String, val name: String)

    @Serializable
    data class Repo(val fullName: String)
}

/**
 * 프로젝트 시트의 입력 값. 회전 · 프로세스 재생성에도 남기려고 직렬화한다.
 * 관련 앱과 저장소는 서버 응답 모양을 그대로 들고, 새로 넣은 것은 서버가 정할 칸이 비어 있다
 */
@Serializable
data class ProjectDraft(
    val name: String = "",
    val from: YearMonth = YearMonth.current(),
    /** null이면 진행 중 */
    val to: YearMonth? = null,
    val relatedApps: List<RelatedApp> = emptyList(),
    val repositories: List<Repository> = emptyList(),
) {
    val trimmedName: String get() = name.trim()

    /** 끝이 시작보다 앞서 있다(서버: 같은 달은 되고 앞서면 400) */
    val isBackwards: Boolean get() = to?.let { it < from } == true

    val isValid: Boolean get() = trimmedName.isNotEmpty() && !isBackwards

    fun body() = ProjectBody(
        name = trimmedName,
        from = from.apiValue,
        to = to?.apiValue,
        relatedApps = relatedApps.map { ProjectBody.App(it.url, it.displayName()) },
        gitHubRepositories = repositories.map { ProjectBody.Repo(it.fullName) },
    )

    companion object {
        /** 고치기: 저장된 값에서 시작한다. 읽을 수 없는 연 · 월은 이번 달로 둔다 */
        fun of(project: Project, now: YearMonth = YearMonth.current()) = ProjectDraft(
            name = project.name,
            from = YearMonth.parse(project.from) ?: now,
            to = YearMonth.parse(project.to),
            relatedApps = project.relatedApps,
            repositories = project.gitHubRepositories,
        )
    }
}

/** 서버가 이름을 주지 못한 앱(Google Play · 웹, App Store에서 찾지 못함)의 이름: 사용자가 넣은 이름, 없으면 스킴을 뗀 주소 */
fun RelatedApp.displayName(): String =
    name?.takeIf(String::isNotBlank) ?: url.replace(Regex("(?i)^https?://"), "")

object ProjectInput {
    // 서버 GitHubRepository.FULL_NAME_PATTERN과 같은 규칙: 소유자는 영문 · 숫자로 시작하고 영문 · 숫자 · `_` · `-`로 39자까지,
    // 저장소는 영문 · 숫자 · `.` · `_` · `-`로 100자까지(`.`과 `..`은 안 된다)
    private val RepositoryName =
        Regex("""[A-Za-z0-9][A-Za-z0-9_-]{0,38}/(?!\.{1,2}$)[A-Za-z0-9._-]{1,100}""")

    private val AppStoreId = Regex("""^https://apps\.apple\.com/(?:.*/)?id(\d+)""")

    fun isRepositoryName(text: String): Boolean = RepositoryName.matches(text)

    /** 같은 저장소는 대소문자를 무시하고 한 번만 넣는다 */
    fun isRepositoryAdded(name: String, names: List<String>): Boolean =
        names.any { it.equals(name, ignoreCase = true) }

    /**
     * 이미 넣은 앱([added], 서버가 저장하는 모양의 주소)에 같은 앱이 있는지.
     * App Store 주소끼리는 앱 번호로(콘솔에서 받은 주소는 나라가 없다), 그 밖은 주소 그대로 견준다
     */
    fun isAppAdded(url: String, added: List<String>): Boolean {
        val id = AppStoreId.find(url)?.groupValues?.get(1)
        return added.any {
            it == url || (id != null && AppStoreId.find(it)?.groupValues?.get(1) == id)
        }
    }
}
