package io.wid.dearby.entities.project

import io.wid.dearby.shared.api.ApiException
import java.io.IOException

// 프로젝트 저장 · 지우기 · 앱 미리 보기 · GitHub 가져오기 · 기여 수 세기가 실패한 까닭(화면이 사용자 문구로 바꾼다).
// 프로필 쪽 ProfileSaveFailure와 같은 모양이지만 같은 계층(entities)끼리는 참조하지 않아 따로 둔다.
// 로그인이 끝난 경우는 부르는 쪽이 화면을 닫는다. 401은 세션이 refresh로 먼저 흡수하므로 refresh까지 거절된 경우에만 닿는다

/** 앞의 저장이 아직 가는 중이다 */
class ProjectUpdateBusyException : IllegalStateException("project update in flight")

/** 프로젝트 저장 · 지우기 실패 */
sealed interface ProjectSaveFailure {
    data object Network : ProjectSaveFailure

    data object Busy : ProjectSaveFailure

    data object Unauthorized : ProjectSaveFailure

    data object TooManyRequests : ProjectSaveFailure

    /** 고치려던 프로젝트가 없다(404, 다른 곳에서 지움) 또는 내 것이 아니다(403, 목록이 옛 계정의 것으로 남음) */
    data object Gone : ProjectSaveFailure

    /** 프로젝트가 이미 20개(409 `PROJECT_LIMIT_REACHED`) */
    data object LimitReached : ProjectSaveFailure

    /** App Store 공개 조회가 실패했다(502) */
    data object AppLookupFailed : ProjectSaveFailure

    /** 서버가 사용자에게 보여도 되는 문장으로 거절했다(400). 문장이 없으면 null */
    data class Rejected(val detail: String?) : ProjectSaveFailure

    data object Generic : ProjectSaveFailure
}

fun Throwable.toProjectSaveFailure(): ProjectSaveFailure = when (this) {
    is ProjectUpdateBusyException -> ProjectSaveFailure.Busy

    is ApiException -> when {
        status == 400 -> ProjectSaveFailure.Rejected(detail)
        status == 401 -> ProjectSaveFailure.Unauthorized
        status == 403 || status == 404 -> ProjectSaveFailure.Gone
        status == 409 && code == "PROJECT_LIMIT_REACHED" -> ProjectSaveFailure.LimitReached
        status == 429 -> ProjectSaveFailure.TooManyRequests
        status == 502 -> ProjectSaveFailure.AppLookupFailed
        else -> ProjectSaveFailure.Generic
    }

    is IOException -> ProjectSaveFailure.Network

    else -> ProjectSaveFailure.Generic
}

/** 앱 링크 미리 보기 실패. 틀린 주소(400)는 다시 시도해도 같다 */
sealed interface PreviewFailure {
    data object Network : PreviewFailure

    data object TooManyRequests : PreviewFailure

    data class Rejected(val detail: String?) : PreviewFailure

    data object Generic : PreviewFailure

    val canRetry: Boolean get() = this !is Rejected
}

fun Throwable.toPreviewFailure(): PreviewFailure = when (this) {
    is ApiException -> when (status) {
        400 -> PreviewFailure.Rejected(detail)
        429 -> PreviewFailure.TooManyRequests
        else -> PreviewFailure.Generic
    }

    is IOException -> PreviewFailure.Network

    else -> PreviewFailure.Generic
}

/** GitHub 쪽에서 어느 단계가 실패했는가(같은 서버 오류도 단계마다 문구가 다르다) */
enum class GitHubStep {
    /** 공개 저장소 목록 */
    List,

    /** 비공개 · 조직 저장소 가져오기 */
    Grant,

    /** GitHub 연결 */
    Connect,

    /** 기여 수 세기 */
    Count,
}

/** GitHub 단계 실패(서버 profile.md의 오류 표) */
sealed interface GitHubFailure {
    data object Network : GitHubFailure

    /** 서버가 그 기능을 꺼 두었다(503 `PROVIDER_DISABLED`) */
    data object ProviderDisabled : GitHubFailure

    /** GitHub가 code를 거절했다(400 `GITHUB_CODE_INVALID`) */
    data object CodeInvalid : GitHubFailure

    /** 연결 단계의 401: 서버가 인가 code를 받아 주지 않았다 */
    data object CodeNotConfirmed : GitHubFailure

    /** GitHub가 연결돼 있지 않다(404 `SOCIAL_LINK_NOT_CONNECTED`, 다른 곳에서 끊음) */
    data object NotConnected : GitHubFailure

    data object AccountNotFound : GitHubFailure

    data object AccountMismatch : GitHubFailure

    data object ContributionsRateLimited : GitHubFailure

    data object AlreadyConnected : GitHubFailure

    data object ProfileMissing : GitHubFailure

    data object TooManyRequests : GitHubFailure

    /** 연결 단계의 400(예: 기본 이메일 미인증): 서버 문장을 그대로 보인다 */
    data class Rejected(val detail: String) : GitHubFailure

    /** 인가 화면을 열 브라우저가 없다 */
    data object NoBrowser : GitHubFailure

    /** 돌아온 인가 결과를 받지 못했다(GitHub가 취소 말고 오류로 돌려보냄) */
    data object NotCompleted : GitHubFailure

    data object Generic : GitHubFailure
}

fun Throwable.toGitHubFailure(step: GitHubStep): GitHubFailure {
    if (this is IOException) return GitHubFailure.Network
    if (this !is ApiException) return GitHubFailure.Generic
    return when (code) {
        "PROVIDER_DISABLED" -> GitHubFailure.ProviderDisabled

        "GITHUB_CODE_INVALID" -> GitHubFailure.CodeInvalid

        "SOCIAL_LINK_NOT_CONNECTED" -> GitHubFailure.NotConnected

        "GITHUB_ACCOUNT_NOT_FOUND" -> GitHubFailure.AccountNotFound

        "GITHUB_ACCOUNT_MISMATCH" -> GitHubFailure.AccountMismatch

        "GITHUB_CONTRIBUTIONS_RATE_LIMITED" -> GitHubFailure.ContributionsRateLimited

        "SOCIAL_LINK_ALREADY_CONNECTED" -> GitHubFailure.AlreadyConnected

        "PROFILE_NOT_FOUND" -> GitHubFailure.ProfileMissing

        else -> when {
            status == 429 -> GitHubFailure.TooManyRequests

            step == GitHubStep.Connect && status == 400 && detail != null ->
                GitHubFailure.Rejected(detail)

            // 연결(POST /v1/social-links/github)은 인가 code가 틀리면 400이 아니라 401이다(profile.md). 가져오기는 400 GITHUB_CODE_INVALID
            step == GitHubStep.Connect && status == 401 -> GitHubFailure.CodeNotConfirmed

            else -> GitHubFailure.Generic
        }
    }
}

/** 서버가 GitHub가 연결돼 있지 않다고 답했다: 프로필을 다시 받아 줄을 맞춘다 */
fun GitHubFailure.isDisconnected() = this == GitHubFailure.NotConnected
