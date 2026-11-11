package io.wid.dearby.features.editproject

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.wid.dearby.R
import io.wid.dearby.entities.project.GitHubFailure
import io.wid.dearby.entities.project.GitHubStep
import io.wid.dearby.entities.project.MyProjectsStore
import io.wid.dearby.entities.project.PreviewFailure
import io.wid.dearby.entities.project.ProjectSaveFailure
import io.wid.dearby.entities.project.toProjectSaveFailure
import kotlinx.coroutines.CancellationException

/** 저장 · 지우기가 실패한 까닭을 사용자 문장으로 바꾸는 함수. 400은 서버가 준 문장(`detail`)을 그대로 보인다 */
@Composable
fun rememberProjectSaveText(): (ProjectSaveFailure) -> String {
    val network = stringResource(R.string.save_failed_network)
    val busy = stringResource(R.string.project_failed_busy)
    val unauthorized = stringResource(R.string.save_failed_unauthorized)
    val tooMany = stringResource(R.string.save_failed_too_many)
    val limit = stringResource(R.string.project_failed_limit)
    val appLookup = stringResource(R.string.project_failed_app_lookup)
    val rejected = stringResource(R.string.save_failed_rejected)
    val generic = stringResource(R.string.save_failed_generic)
    return { failure ->
        when (failure) {
            ProjectSaveFailure.Network -> network
            ProjectSaveFailure.Busy -> busy
            ProjectSaveFailure.Unauthorized -> unauthorized
            ProjectSaveFailure.TooManyRequests -> tooMany
            ProjectSaveFailure.LimitReached -> limit
            ProjectSaveFailure.AppLookupFailed -> appLookup
            is ProjectSaveFailure.Rejected -> failure.detail?.takeIf(String::isNotBlank) ?: rejected
            ProjectSaveFailure.Gone, ProjectSaveFailure.Generic -> generic
        }
    }
}

@Composable
fun rememberPreviewText(): (PreviewFailure) -> String {
    val network = stringResource(R.string.save_failed_network)
    val tooOften = stringResource(R.string.project_failed_too_often)
    val unreadable = stringResource(R.string.app_add_unreadable)
    val generic = stringResource(R.string.app_add_failed)
    return { failure ->
        when (failure) {
            PreviewFailure.Network -> network
            PreviewFailure.TooManyRequests -> tooOften
            is PreviewFailure.Rejected -> failure.detail?.takeIf(String::isNotBlank) ?: unreadable
            PreviewFailure.Generic -> generic
        }
    }
}

/** GitHub 단계 실패를 사용자 문장으로 바꾸는 함수(서버 profile.md의 오류 표). 단계마다 같은 오류도 문장이 다르다 */
@Composable
fun rememberGitHubText(): (GitHubFailure, GitHubStep) -> String {
    val network = stringResource(R.string.save_failed_network)
    val disabled = stringResource(R.string.github_provider_disabled)
    val disabledCount = stringResource(R.string.github_provider_disabled_count)
    val codeInvalid = stringResource(R.string.github_code_invalid)
    val notConfirmed = stringResource(R.string.github_not_confirmed)
    val notConnected = stringResource(R.string.github_not_connected)
    val notConnectedCount = stringResource(R.string.github_not_connected_count)
    val accountNotFound = stringResource(R.string.github_account_not_found)
    val mismatch = stringResource(R.string.github_account_mismatch)
    val countsRate = stringResource(R.string.github_contributions_rate)
    val alreadyConnected = stringResource(R.string.github_already_connected)
    val profileMissing = stringResource(R.string.github_profile_missing)
    val tooOften = stringResource(R.string.project_failed_too_often)
    val noBrowser = stringResource(R.string.github_no_browser)
    val notCompleted = stringResource(R.string.github_not_completed)
    val fallbackList = stringResource(R.string.github_failed_list)
    val fallbackGrant = stringResource(R.string.github_failed_grant)
    val fallbackConnect = stringResource(R.string.github_failed_connect)
    val fallbackCount = stringResource(R.string.github_failed_count)
    return { failure, step ->
        when (failure) {
            GitHubFailure.Network -> network

            GitHubFailure.ProviderDisabled -> if (step ==
                GitHubStep.Count
            ) {
                disabledCount
            } else {
                disabled
            }

            GitHubFailure.CodeInvalid -> codeInvalid

            GitHubFailure.CodeNotConfirmed -> notConfirmed

            GitHubFailure.NotConnected ->
                if (step == GitHubStep.Count) notConnectedCount else notConnected

            GitHubFailure.AccountNotFound -> accountNotFound

            GitHubFailure.AccountMismatch -> mismatch

            GitHubFailure.ContributionsRateLimited -> countsRate

            GitHubFailure.AlreadyConnected -> alreadyConnected

            GitHubFailure.ProfileMissing -> profileMissing

            GitHubFailure.TooManyRequests -> tooOften

            is GitHubFailure.Rejected -> failure.detail

            GitHubFailure.NoBrowser -> noBrowser

            GitHubFailure.NotCompleted -> notCompleted

            GitHubFailure.Generic -> when (step) {
                GitHubStep.List -> fallbackList
                GitHubStep.Grant -> fallbackGrant
                GitHubStep.Connect -> fallbackConnect
                GitHubStep.Count -> fallbackCount
            }
        }
    }
}

/**
 * 프로젝트 저장 · 지우기를 돌려 끝났으면 true. 고치려던 프로젝트가 없어졌으면(404 · 403) 목록을 다시 받아 맞추고 끝난 것으로 본다.
 * 실패는 [onError]로 사용자 문장을 알리고 false다
 */
suspend fun MyProjectsStore.runProjectSave(
    describe: (ProjectSaveFailure) -> String,
    onError: (String) -> Unit,
    block: suspend MyProjectsStore.() -> Unit,
): Boolean = runProjectSave({ onError(describe(it)) }, block)

/** [runProjectSave]와 같되 실패를 문장으로 바꾸지 않고 까닭 그대로 [onFailure]로 알린다(문장은 화면이 만든다) */
suspend fun MyProjectsStore.runProjectSave(
    onFailure: (ProjectSaveFailure) -> Unit,
    block: suspend MyProjectsStore.() -> Unit,
): Boolean = try {
    block()
    true
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    val failure = e.toProjectSaveFailure()
    if (failure == ProjectSaveFailure.Gone) {
        load()
        true
    } else {
        onFailure(failure)
        false
    }
}
