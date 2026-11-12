package io.wid.dearby.entities.profile

import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.api.UploadRejectedException

/**
 * 프로필 사진 바꾸기 · 지우기가 실패한 까닭(웹 photo.ts의 `photoErrorMessage`와 같은 갈래). 문장은 화면이 만든다.
 * 서버 문장(`detail`)이 있으면 그것을 보이는 갈래는 [RateLimited]와 [Other]다
 */
sealed interface PhotoFailure {
    /** 그림을 읽지 못했다(그림이 아님, 접근 권한이 끝남): 다시 시도해도 같으니 다른 사진을 골라야 한다 */
    data object Unusable : PhotoFailure

    /** 저장소가 올리기를 거절했다(주소가 끝남 · 신청과 다른 종류 · 크기) */
    data object UploadRejected : PhotoFailure

    /** 올린 파일을 붙이지 못했다(400 `UPLOAD_NOT_FOUND` · `UPLOAD_MISMATCH`): 새로 올린다 */
    data object Missing : PhotoFailure

    /** 이 서버에 파일 저장소 설정이 없다(503 `STORAGE_DISABLED`): 사진 바꾸기를 숨긴다 */
    data object StorageDisabled : PhotoFailure

    data class RateLimited(val detail: String?) : PhotoFailure

    data class Other(val detail: String?) : PhotoFailure

    /** 사진 지우기가 실패했다(다시 시도 없이 사진 지우기를 다시 고르면 된다) */
    data class RemoveFailed(val detail: String?) : PhotoFailure
}

/** 올리던 사진을 다시 시도할 수 있는가: 읽지 못한 그림과 저장소 꺼짐은 다시 해도 같고, 지우기에는 올리던 사진이 없다 */
val PhotoFailure.canRetry: Boolean
    get() = this != PhotoFailure.Unusable && this != PhotoFailure.StorageDisabled &&
        this !is PhotoFailure.RemoveFailed

fun Throwable.toPhotoFailure(): PhotoFailure = when (this) {
    is UploadRejectedException -> PhotoFailure.UploadRejected

    is ApiException -> when (code) {
        "STORAGE_DISABLED" -> PhotoFailure.StorageDisabled
        "UPLOAD_RATE_LIMITED" -> PhotoFailure.RateLimited(detail)
        "UPLOAD_NOT_FOUND", "UPLOAD_MISMATCH" -> PhotoFailure.Missing
        else -> PhotoFailure.Other(detail)
    }

    else -> PhotoFailure.Other(null)
}
