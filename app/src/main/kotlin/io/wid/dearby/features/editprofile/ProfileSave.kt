package io.wid.dearby.features.editprofile

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.wid.dearby.R
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileSaveFailure
import io.wid.dearby.entities.profile.toSaveFailure
import io.wid.dearby.shared.api.ApiException
import kotlinx.coroutines.CancellationException

/** 저장하지 못한 까닭을 사용자 문장으로 바꾸는 함수. 400 · 409는 서버가 준 문장(`detail`)을 그대로 보인다 */
@Composable
fun rememberSaveFailureText(): (ProfileSaveFailure) -> String {
    val network = stringResource(R.string.save_failed_network)
    val unauthorized = stringResource(R.string.save_failed_unauthorized)
    val tooMany = stringResource(R.string.save_failed_too_many)
    val rejected = stringResource(R.string.save_failed_rejected)
    val generic = stringResource(R.string.save_failed_generic)
    return { failure ->
        when (failure) {
            ProfileSaveFailure.Network -> network
            ProfileSaveFailure.Unauthorized -> unauthorized
            ProfileSaveFailure.TooManyRequests -> tooMany
            is ProfileSaveFailure.Rejected -> failure.detail?.takeIf(String::isNotBlank) ?: rejected
            ProfileSaveFailure.Gone, ProfileSaveFailure.Generic -> generic
        }
    }
}

/**
 * 저장을 돌려 끝났으면 true. 고치려던 대상이 없어졌으면(404: 프로필이 사라졌거나 GitHub · 디스코드 연결이 끊김) 프로필을
 * 다시 받아 화면을 맞추고 끝난 것으로 본다. 낡은 이메일 · 전화를 보냈을 때(400: 다른 기기가 인증으로 값을 바꾼 뒤)도 같다:
 * 서버 문장은 이 상황에 맞지 않고 다시 보내도 같은 400이다. 실패는 까닭 그대로 [onFailure]로 알리고 false다(문장은 화면이 만든다)
 */
suspend fun MyProfileStore.runSave(
    onFailure: (ProfileSaveFailure) -> Unit,
    block: suspend MyProfileStore.() -> Unit,
): Boolean = try {
    block()
    true
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    val failure = e.toSaveFailure()
    val outdated = failure == ProfileSaveFailure.Gone ||
        (e is ApiException && e.code?.endsWith("_CHANGE_REQUIRES_VERIFICATION") == true)
    if (outdated) {
        // 다시 받지 못하면 지워진 항목이 그대로 보일 수 있어 닫지 않고 알린다
        if (load() == MyProfileState.Failed) {
            onFailure(ProfileSaveFailure.Generic)
            false
        } else {
            true
        }
    } else {
        onFailure(failure)
        false
    }
}
