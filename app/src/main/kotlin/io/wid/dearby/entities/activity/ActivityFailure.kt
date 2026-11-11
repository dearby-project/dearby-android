package io.wid.dearby.entities.activity

import io.wid.dearby.shared.api.ApiException
import java.io.IOException

/** 활동 목록 · 상세를 불러오지 못한 까닭. 공개 경로라 401은 오지 않는다(Bearer를 붙이지 않는다) */
sealed interface ActivityFailure {
    data object Network : ActivityFailure

    data object TooManyRequests : ActivityFailure

    data object Generic : ActivityFailure

    /** 상세에서 활동이 없다: 지워졌거나(404) 주소의 id 모양이 틀리다(400) */
    data object NotFound : ActivityFailure
}

fun Throwable.toActivityFailure(): ActivityFailure = when {
    this is IOException -> ActivityFailure.Network
    this is ApiException && (status == 404 || status == 400) -> ActivityFailure.NotFound
    this is ApiException && status == 429 -> ActivityFailure.TooManyRequests
    else -> ActivityFailure.Generic
}
