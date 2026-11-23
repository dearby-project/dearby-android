package io.wid.dearby.widgets.activitylist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityFeedState
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.DayGroup
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.activity.ui.message
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbySpacing
import java.time.LocalDate

private const val PLACEHOLDER_ROWS = 3

// 홈 · 발견 · 전체 목록이 함께 쓰는 묶음 부품: 큰 제목과 보조 줄, 날짜 소제목과 활동 행, 이어 받기, 빈 묶음, 불러오지 못했을 때

/** 큰 섹션 제목(시안 `h2`, 22/700)과 보조 줄(`sub2`). [onClick]이 있으면 제목 뒤에 꺾쇠가 붙은 이동 버튼이다(`내 활동 ›`) */
@Composable
fun FeedSectionTitle(title: String, sub: String? = null, onClick: (() -> Unit)? = null) {
    val tap = onClick?.let {
        Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = it)
    } ?: Modifier
    Column(
        Modifier.fillMaxWidth().padding(
            start = DearbySpacing.gutter,
            end = DearbySpacing.gutter,
            top = 16.dp,
            bottom = 6.dp,
        ),
    ) {
        Row(tap, verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            if (onClick != null) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp).size(20.dp),
                )
            }
        }
        if (sub != null) {
            Text(
                sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 발견 목록 하나의 행들: 날짜 소제목과 행 → 이어 받기 줄. 불러오는 중은 자리 표시 행, 실패는 다시 시도 줄이다.
 * [limit]이 있으면 처음 그만큼만 그리고 더 있으면 끝에 "모두 보기"([onSeeAll])를 둔다. 없으면 끝 행이 나타날 때 다음 쪽을 이어 받는다.
 * 빈 목록은 [empty]를 그린다(null이면 아무것도 그리지 않는다). [below]는 행 바로 아래에 붙는 것("열리면 알림" 단추)이다
 */
fun LazyListScope.activityFeedItems(
    keyPrefix: String,
    state: ActivityFeedState,
    status: RecruitmentStatus?,
    today: () -> LocalDate,
    onOpenActivity: (String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onRetryMore: () -> Unit,
    limit: Int? = null,
    seeAllLabel: String? = null,
    onSeeAll: () -> Unit = {},
    empty: (@Composable () -> Unit)? = null,
    below: (@Composable (ActivitySummary) -> Unit)? = null,
    /** false면 날짜 소제목 없이 서버 순서대로 그리고 줄에 날짜를 쓴다(발견, 웹과 같다) */
    dayHeaders: Boolean = true,
    /** true면 모집이 끝난 줄(발견의 지난 시리즈)을 `지난 기수`와 가장 최근 기수의 때로 그린다 */
    pastSeries: Boolean = false,
    /** 줄을 감싼다(찜한 활동의 밀어서 찜 취소). 줄을 넣고 빼는 움직임을 위해 받은 modifier를 감싸는 쪽에 건다 */
    rowWrapper: (@Composable (ActivitySummary, Modifier, @Composable () -> Unit) -> Unit)? = null,
) {
    when (state.phase) {
        ActivityFeedState.Phase.Loaded -> {
            val items = if (limit == null) state.items else state.items.take(limit)
            if (items.isEmpty()) {
                if (empty != null) item(key = "$keyPrefix-empty") { empty() }
                return
            }
            val lastId = items.last().id
            val groups = if (dayHeaders) {
                ActivityLabels.groupByDay(items, status)
            } else {
                listOf(DayGroup(null, items))
            }
            groups.forEach { group ->
                group.day?.let { day ->
                    item(key = "$keyPrefix-day-${group.upcoming}-$day") {
                        ActivityDayHeader(day, today())
                    }
                }
                group.items.forEachIndexed { index, activity ->
                    // 같은 id의 행이 목록 사이에서 겹치지 않게 접두사를 붙인 키로 그린다
                    item(key = "$keyPrefix:${activity.id}") {
                        if (index > 0) {
                            HorizontalDivider(
                                Modifier.padding(start = DearbySpacing.gutter + 76.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                        val row: @Composable () -> Unit = {
                            ActivityRow(
                                activity,
                                onClick = { onOpenActivity(activity.id) },
                                showDate = !dayHeaders,
                                style = if (pastSeries &&
                                    activity.recruitmentStatus == RecruitmentStatus.Closed
                                ) {
                                    ActivityRowStyle.PastSeries
                                } else {
                                    ActivityRowStyle.Recruiting
                                },
                            )
                        }
                        if (rowWrapper != null) {
                            rowWrapper(activity, Modifier.animateItem(), row)
                        } else {
                            row()
                        }
                        below?.invoke(activity)
                        // 목록 끝 행이 나타나면 다음 쪽을 이어 받는다
                        if (limit == null && activity.id == lastId) {
                            LaunchedEffect(items.size, state.hasMore, state.more) { onLoadMore() }
                        }
                    }
                }
            }
            if (limit != null) {
                if (state.items.size > limit || state.hasMore) {
                    item(key = "$keyPrefix-all") { SeeAllButton(seeAllLabel, onSeeAll) }
                }
                return
            }
            when (state.more) {
                ActivityFeedState.More.Idle -> Unit

                ActivityFeedState.More.Loading -> item(key = "$keyPrefix-more") { FeedLoading() }

                ActivityFeedState.More.Failed -> item(key = "$keyPrefix-more") {
                    FeedFailure(stringResource(R.string.home_more_failed), onRetryMore)
                }
            }
        }

        ActivityFeedState.Phase.Failed -> item(key = "$keyPrefix-failed") {
            FeedFailure(state.failure?.message().orEmpty(), onRetry)
        }

        ActivityFeedState.Phase.Idle, ActivityFeedState.Phase.Loading ->
            repeat(PLACEHOLDER_ROWS) { index ->
                item(key = "$keyPrefix-placeholder-$index") {
                    ActivityRowPlaceholder(announcesLoading = index == 0)
                }
            }
    }
}

/** 묶음 끝의 "모두 보기". [spoken]은 화면 읽기 이름이다(`지원할 수 있는 활동 모두 보기`) */
@Composable
fun SeeAllButton(
    spoken: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.see_all),
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter)
            .then(
                if (spoken != null) {
                    Modifier.semantics { contentDescription = spoken }
                } else {
                    Modifier
                },
            ),
    ) {
        Text(label)
    }
}

@Composable
fun FeedLoading() {
    val loading = stringResource(R.string.home_more_loading)
    Box(
        Modifier.fillMaxWidth().padding(vertical = 16.dp)
            .semantics { contentDescription = loading },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

/** 말 한 줄과 다시 시도(한 묶음 자리 또는 이어 받기 줄) */
@Composable
fun FeedFailure(message: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            message,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DearbyOutlineButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

/** 묶음이 비었다: 안내할 동작이 없어 아이콘(위)과 글 한 줄만 가운데에 둔다(묶음 안에 들어가는 작은 크기) */
@Composable
fun FeedEmptyLine(icon: ImageVector, message: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = DearbySpacing.gutter, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(36.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
