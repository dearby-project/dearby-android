package io.wid.dearby.entities.activity.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityFailure

/** 목록 · 상세를 불러오지 못했을 때 사용자에게 보이는 문구 */
@Composable
fun ActivityFailure.message(): String = stringResource(
    when (this) {
        ActivityFailure.Network -> R.string.failure_network
        ActivityFailure.TooManyRequests -> R.string.failure_too_many_requests
        ActivityFailure.NotFound, ActivityFailure.Generic -> R.string.activities_load_failed
    },
)
