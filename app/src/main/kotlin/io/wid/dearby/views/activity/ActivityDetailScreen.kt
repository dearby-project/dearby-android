package io.wid.dearby.views.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.ActivityDetailState
import io.wid.dearby.entities.activity.ActivityHead
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.activity.ui.message
import io.wid.dearby.shared.lib.openExternal
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.lib.webUrlOrNull
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.rememberNow
import kotlinx.coroutines.launch

/**
 * 활동 상세(시안 ③ ④): `GET /v1/activities/{id}` 응답으로 서버가 주는 것만 그린다(머리 → 일정 → 자격 → 장소 → 주최 → 구분 → 참여비 · 혜택).
 * 목록에서 열었으면 이미 가진 요약([summary])으로 머리를 먼저 그리고 응답이 오면 나머지를 채운다. 없는 활동(404)은 글 하나만 둔다.
 * 모집 중이면 아래 고정 버튼이 신청 링크(없으면 공식 안내)를, 아니면 공식 안내를 연다.
 * 탭 막대는 숨는 안쪽 화면이다. 구분 고르기 · 캘린더 · 겹침 확인 · 지도는 활동 상세의 구분 이슈가 더한다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityDetailScreen(
    activityId: String,
    state: ActivityDetailState,
    summary: ActivitySummary?,
    onLoad: suspend (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var refreshing by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val openFailed = stringResource(R.string.link_open_failed)
    val openLink: (String) -> Unit = { href ->
        // 열 수 있는 앱이 없으면 알린다
        if (!context.openExternal(href)) {
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(openFailed)
            }
        }
    }
    LaunchedEffect(activityId) { onLoad(activityId) }
    val loaded = (state as? ActivityDetailState.Loaded)?.activity
    val cta = loaded?.let(::callToAction)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.activity_title),
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
        bottomBar = { if (cta != null) CtaBar(cta.title) { openLink(cta.url) } },
        snackbarHost = { SnackbarHost(snackbar) },
        // 안전 영역은 바깥 DearbyApp이 비웠다(안쪽 Scaffold가 다시 더하지 않게)
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (state is ActivityDetailState.NotFound) {
                Text(
                    stringResource(R.string.activity_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
            } else {
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = {
                        scope.launch {
                            refreshing = true
                            try {
                                onLoad(activityId)
                            } finally {
                                refreshing = false
                            }
                        }
                    },
                ) {
                    Content(
                        state = state,
                        loaded = loaded,
                        summary = summary,
                        showNote = cta != null,
                        onRetry = { scope.launch { onLoad(activityId) } },
                        onOpenLink = openLink,
                    )
                }
            }
        }
    }
}

@Composable
private fun Content(
    state: ActivityDetailState,
    loaded: Activity?,
    summary: ActivitySummary?,
    showNote: Boolean,
    onRetry: () -> Unit,
    onOpenLink: (String) -> Unit,
) {
    val now by rememberNow()
    val today = seoulToday(now)
    val head = loaded?.let(ActivityHead::of) ?: summary?.let(ActivityHead::of)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        head?.let { ActivityHeadView(it) }
        when (state) {
            is ActivityDetailState.Loaded -> {
                ActivityDetailSections(state.activity, today, onOpenLink)
                if (showNote) {
                    Text(
                        stringResource(R.string.activity_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ActivityDetailState.Loading -> {
                val loading = stringResource(R.string.loading)
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp)
                        .semantics { contentDescription = loading },
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is ActivityDetailState.Failed -> Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    state.failure.message(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }

            ActivityDetailState.NotFound -> Unit
        }
    }
}

private class CallToAction(val title: Int, val url: String)

// 모집 중이면 `신청하러 가기`(신청 링크, 없으면 공식 안내), 아니면 `공식 안내 보기`. 열 링크가 없으면 버튼이 없다
private fun callToAction(activity: Activity): CallToAction? {
    if (activity.recruitmentStatus == RecruitmentStatus.Open) {
        (webUrlOrNull(activity.applyUrl) ?: webUrlOrNull(activity.officialUrl))?.let {
            return CallToAction(R.string.activity_apply, it)
        }
    }
    return webUrlOrNull(activity.officialUrl)?.let {
        CallToAction(R.string.activity_official_open, it)
    }
}

// 아래 고정 버튼(시안 `cta`): 바탕 위에 가득 찬 청록 버튼. 제스처 막대 자리는 직접 챙긴다
@Composable
private fun CtaBar(title: Int, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom =
                    12.dp +
                        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                )
                .height(48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TealFill,
                contentColor = OnTealFill,
            ),
        ) {
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
        }
    }
}
