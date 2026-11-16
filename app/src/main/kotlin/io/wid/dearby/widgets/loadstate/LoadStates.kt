package io.wid.dearby.widgets.loadstate

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityFailure
import io.wid.dearby.entities.activity.toActivityFailure
import io.wid.dearby.shared.lib.DetailState
import io.wid.dearby.shared.lib.PagedFeed
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbySpacing

/** 불러오지 못한 까닭의 문구: 연결 · 요청 과다는 공통 문구, 그 밖에는 화면이 정한 [generic] */
@StringRes
fun ActivityFailure.messageRes(@StringRes generic: Int): Int = when (this) {
    ActivityFailure.Network -> R.string.failure_network
    ActivityFailure.TooManyRequests -> R.string.failure_too_many_requests
    ActivityFailure.NotFound, ActivityFailure.Generic -> generic
}

/** 한 묶음 자리에서 목록을 받지 못했을 때: 말 한 줄과 다시 시도 */
@Composable
fun LoadFailureRow(
    error: Throwable?,
    @StringRes generic: Int,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = DearbySpacing.cardInset,
) {
    val res = (error?.toActivityFailure() ?: ActivityFailure.Generic).messageRes(generic)
    Column(
        modifier.fillMaxWidth().padding(horizontal = horizontalPadding, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(res),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        DearbyOutlineButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

/** 목록 끝의 이어 받기 줄: 더 있으면 `…더 보기` 버튼, 받는 중이면 진행 표시, 실패했으면 눌러 다시 불러오기. 더 없으면 아무것도 그리지 않는다 */
@Composable
fun MoreFooter(
    state: PagedFeed.State<*>,
    @StringRes label: Int,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.phase != PagedFeed.Phase.Loaded || !state.hasMore) return
    when (state.more) {
        PagedFeed.More.Idle -> TextButton(onClick = onMore, modifier.fillMaxWidth()) {
            Text(stringResource(label))
        }

        PagedFeed.More.Loading -> {
            val loading = stringResource(R.string.home_more_loading)
            Box(
                modifier.fillMaxWidth().padding(vertical = 12.dp)
                    .semantics { contentDescription = loading },
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        PagedFeed.More.Failed -> TextButton(onClick = onMore, modifier.fillMaxWidth()) {
            Text(stringResource(R.string.more_failed_retry))
        }
    }
}

/**
 * 상세 한 건(프로그램 · 조직)의 상태 자리: 받는 동안 진행 표시, 없는 것(404)은 글 하나, 받지 못하면 다시 시도.
 * 받았으면 [content]를 그린다
 */
@Composable
fun <T> DetailStatus(
    state: DetailState<T>,
    @StringRes notFound: Int,
    @StringRes failed: Int,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    Box(modifier) {
        when (state) {
            DetailState.Loading -> {
                val loading = stringResource(R.string.loading)
                Box(
                    Modifier.fillMaxSize().semantics { contentDescription = loading },
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            DetailState.NotFound -> DearbyEmptyState(
                icon = Icons.Outlined.Search,
                title = stringResource(notFound),
                modifier = Modifier.fillMaxSize(),
            )

            is DetailState.Failed -> DearbyEmptyState(
                icon = Icons.Outlined.CloudOff,
                title = stringResource(state.error.toActivityFailure().messageRes(failed)),
                modifier = Modifier.fillMaxSize(),
                actionLabel = stringResource(R.string.retry),
                onAction = onRetry,
            )

            is DetailState.Loaded -> content(state.value)
        }
    }
}
