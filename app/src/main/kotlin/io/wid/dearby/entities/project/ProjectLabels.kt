package io.wid.dearby.entities.project

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

// 프로젝트 화면의 글. 웹 `entities/project/lib/label.ts` · iOS `ProjectLabels`와 같은 모양이다. android.*를 쓰지 않는다
object ProjectLabels {
    /** 관련 앱의 보조 줄: `iOS · App Store`, `웹 · 서비스` */
    fun appKind(app: RelatedApp): String {
        val platform = when (app.appPlatform) {
            "IOS" -> "iOS"
            "ANDROID" -> "Android"
            "WEB" -> "웹"
            else -> app.appPlatform
        }
        val link = when (app.appLinkType) {
            "APP_STORE" -> "App Store"
            "GOOGLE_PLAY" -> "Google Play"
            "WEB" -> "서비스"
            else -> app.appLinkType
        }
        return "$platform · $link"
    }

    /**
     * 저장소 줄의 역할(시안 ㉙-u7 `소유자 · 확인됨`). 서버가 GitHub 기록으로 확인한 역할만 확인됨을 붙이고, 확인되지 않은 역할
     * (사용자가 고르던 때의 옛 값)은 역할만 보인다. 역할이 없거나 모르는 값이면 null(줄 없음)
     */
    fun role(repository: Repository): String? {
        val role = when (repository.repositoryRole) {
            "OWNER" -> "소유자"
            "CONTRIBUTOR" -> "기여자"
            else -> return null
        }
        return if (repository.verified) "$role · 확인됨" else role
    }

    /**
     * 기여 수 한 줄: `내 커밋 128 · PR 12 · 이슈 5 · 11월 10일 기준`. 얻지 못한 칸(null)은 빼고 0은 보인다. 셋 다 없으면 null.
     * 센 시각은 [zone]의 날짜로 쓰고 해가 [now]와 다르면 연도부터 쓴다
     */
    fun contribution(
        repository: Repository,
        now: ZonedDateTime = ZonedDateTime.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String? {
        val counts = listOfNotNull(
            repository.commitCount?.let { "커밋 $it" },
            repository.pullRequestCount?.let { "PR $it" },
            repository.issueCount?.let { "이슈 $it" },
        )
        if (counts.isEmpty()) return null
        val parts = counts.toMutableList()
        val day = repository.countedAt
            ?.let { runCatching { OffsetDateTime.parse(it).atZoneSameInstant(zone) }.getOrNull() }
        if (day != null) {
            val year = if (day.year == now.withZoneSameInstant(zone).year) "" else "${day.year}년 "
            parts += "$year${day.monthValue}월 ${day.dayOfMonth}일 기준"
        }
        return "내 " + parts.joinToString(" · ")
    }

    /** 아이콘이 없는 앱의 첫 글자(이모지처럼 두 칸 글자도 하나로) */
    fun initial(name: String): String =
        if (name.isEmpty()) "" else String(Character.toChars(name.codePointAt(0)))

    /** 관련 앱 줄을 화면 읽기가 읽는 말: `모아 가계부, iOS · App Store, 출시, 직접 입력` */
    fun accessibilityName(app: RelatedApp): String = buildList {
        add(app.displayName())
        add(appKind(app))
        if (app.released == true) add("출시")
        if (app.appSource == "LINK") add("직접 입력")
    }.joinToString(", ")

    /** 저장소 줄을 화면 읽기가 읽는 말: `doyun/moa-ios, 소유자 · 확인됨, 내 커밋 128 · PR 12` */
    fun accessibilityName(repository: Repository): String =
        listOfNotNull(repository.fullName, role(repository), contribution(repository))
            .joinToString(", ")
}

/** 방금 센 [fresh]를 저장된 값 위에 얹어 줄에 그릴 값: 얻지 못한 칸은 저장된 숫자(서버도 null로 덮지 않는다) */
fun Repository.shownWith(fresh: ContributionCount?): Repository {
    if (fresh == null) return this
    return copy(
        commitCount = fresh.commitCount ?: commitCount,
        issueCount = fresh.issueCount ?: issueCount,
        pullRequestCount = fresh.pullRequestCount ?: pullRequestCount,
        // 방금 센 숫자에는 기준 날짜를 붙이지 않는다(저장하면 서버가 센 시각을 준다)
        countedAt = if (fresh.hasAnyCount) null else countedAt,
    )
}

/** 기여 수 셋 가운데 얻지 못한 칸이 있다(다시 세기 대상) */
val Repository.isCountMissing: Boolean
    get() = commitCount == null || issueCount == null || pullRequestCount == null
