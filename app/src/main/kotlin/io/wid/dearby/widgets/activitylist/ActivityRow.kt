package io.wid.dearby.widgets.activitylist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.PastActivityLabels
import io.wid.dearby.entities.activity.ui.trackGroupIcon
import io.wid.dearby.entities.program.ui.ProgramKindLabel
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.shared.ui.DearbyMetaLine
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyThumbnailCenter
import io.wid.dearby.shared.ui.dearbySharedBounds
import io.wid.dearby.shared.ui.dearbyThumbnailCenter
import io.wid.dearby.shared.ui.rememberNow

internal val ThumbnailSize = 64.dp

/** 행의 종류: 기본은 모집 줄 · 장소 줄 · 구분 줄이고, 프로그램 화면의 지난 활동은 상태 줄(`활동 종료`)만 둔다(시안 ⑥) */
sealed interface ActivityRowStyle {
    data object Recruiting : ActivityRowStyle

    data object Past : ActivityRowStyle

    /** 발견 목록의 지난 시리즈 줄: `지난 기수`와 가장 최근 기수의 때 한 줄(마감 D-n 대신) */
    data object PastSeries : ActivityRowStyle
}

/**
 * 활동 목록의 행 하나(시안 ① "행은 하나"): 왼쪽 열은 종류 라벨 → 64dp 로고, 글 열은 조직 · 프로그램 줄 → 활동 이름 →
 * 모집 줄 → 장소 줄 → 구분 줄(묶음마다 한 줄). 모집 줄의 글자는 공용 코어가 정한다: 날짜 소제목 아래에서는 시각만
 * (`모집 23:59 마감`), 소제목이 없는 목록([showDate])에서는 남은 날(`모집 마감 D-8`, `모집 시작 12월 1일 (화) D-15`).
 * 줄 전체가 하나의 버튼이고 화면 읽기에는 한 덩어리로 읽는다(제목 → 모집 → 장소 → 구분 → 조직 → 종류).
 * 내 활동 행은 상태 줄과 다음 일정이 더해져 [MyActivityRow]가 그린다.
 * 좌우 여백은 화면 여백이 기본이고, 카드 안에 놓을 때는 [horizontalPadding]에 카드 안쪽 여백을 준다(누르는 영역은 줄 폭 전체다)
 */
@Composable
fun ActivityRow(
    activity: ActivitySummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ActivityRowStyle = ActivityRowStyle.Recruiting,
    horizontalPadding: Dp = DearbySpacing.gutter,
    /** 날짜 소제목이 없는 목록(발견 · 검색)이면 모집 줄에 남은 날과 시작 날짜를 쓴다 */
    showDate: Boolean = false,
) {
    // 남은 날은 지금 시각에서 센다(분 단위 글이 따라가게 30초마다 다시 읽는다)
    val now by rememberNow()
    val spoken = when (style) {
        ActivityRowStyle.Recruiting -> ActivityLabels.rowSpoken(activity, now, showDate)
        ActivityRowStyle.Past -> PastActivityLabels.rowSpoken(activity, now)
        ActivityRowStyle.PastSeries -> PastActivityLabels.seriesSpoken(activity, now)
    }
    Box(
        modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.activity_open_detail),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
    ) {
        Row(
            Modifier.clearAndSetSemantics { contentDescription = spoken },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                // 기본은 썸네일 폭(64dp)이고, 큰 글자에서는 종류 이름이 잘리지 않게 그만큼 넓어진다.
                // 썸네일의 세로 가운데를 글 열의 세로 가운데에 맞춘다(종류 라벨은 썸네일 위에 붙어 간다)
                Modifier.widthIn(min = ThumbnailSize, max = ThumbnailSize * 2)
                    .alignBy(DearbyThumbnailCenter),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ProgramKindLabel(activity.program.kind)
                ProgramThumbnail(
                    activity.program,
                    ThumbnailSize,
                    Modifier.dearbySharedBounds("thumbnail:${activity.id}").dearbyThumbnailCenter(),
                )
            }
            Column(
                Modifier.weight(1f).alignBy { it.measuredHeight / 2 },
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    ActivityLabels.hostLine(activity.program),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    activity.name,
                    modifier = Modifier.dearbySharedBounds("title:${activity.id}"),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                when (style) {
                    ActivityRowStyle.Recruiting -> {
                        // 글자는 코어가 정한 대로 차례로 놓는다: 이름(굵게) · 값 · 남은 날(청록)
                        // 남은 날이 있으면 `D-3 · 모집 시작`이 맨 앞이고 날짜가 이어진다(14일을 넘으면 날짜가 배지로 들어간다)
                        ActivityLabels.rowSchedule(activity, now, discover = showDate)?.let {
                            DearbyMetaLine(
                                R.drawable.ic_meta_calendar,
                                it.label,
                                it.value,
                                // 큰 글자에서 시작 날짜가 잘리지 않게 줄바꿈한다
                                wrap = showDate,
                                leading = it.badge,
                            )
                        }
                        // 내 주변 · 조직 주변 목록의 줄에는 거리가 장소 줄 끝에 붙는다(`1.2km`)
                        val distance = activity.distanceKm?.let(ActivityLabels::distance)
                        val place = ActivityLabels.rowPlace(activity)
                        if (place != null) {
                            DearbyMetaLine(
                                R.drawable.ic_group_pin,
                                ActivityLabels.PLACE,
                                place,
                                trailing = distance?.let { "· $it" },
                            )
                        } else if (distance != null) {
                            DearbyMetaLine(
                                R.drawable.ic_group_pin,
                                null,
                                distance,
                                emphasized = true,
                            )
                        }
                        ActivityLabels.rowTrackLines(activity).forEach {
                            DearbyMetaLine(trackGroupIcon(it.icon), it.name, it.values, wrap = true)
                        }
                    }

                    ActivityRowStyle.PastSeries -> DearbyMetaLine(
                        R.drawable.ic_meta_calendar,
                        null,
                        PastActivityLabels.seriesWhen(activity, now).orEmpty(),
                        wrap = true,
                        leading = PastActivityLabels.PAST_COHORT,
                    )

                    // 지난 활동은 상태 줄만 둔다(`활동 종료` · `모집 마감`, 굵지 않은 한 줄)
                    ActivityRowStyle.Past ->
                        PastActivityLabels.statusLine(activity, now)?.let {
                            DearbyMetaLine(
                                R.drawable.ic_meta_calendar,
                                null,
                                listOfNotNull(it.label, it.value).joinToString(" "),
                            )
                        }
                }
            }
        }
    }
}

/**
 * 불러오는 동안의 자리 표시 행. 그림은 모양만 잡는 틀이라 화면 읽기에서는 숨기고,
 * [announcesLoading]인 행 하나만 "불러오는 중"을 알린다(여러 행이 되풀이해 읽지 않게)
 */
@Composable
fun ActivityRowPlaceholder(
    announcesLoading: Boolean,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = DearbySpacing.gutter,
) {
    val loading = stringResource(R.string.loading)
    // 자리 표시는 민트(웹 Skeleton `bg-accent`). 회색 채움을 쓰지 않는다
    val fill = MaterialTheme.colorScheme.primaryContainer
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 10.dp)
            .clearAndSetSemantics { if (announcesLoading) contentDescription = loading },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(ThumbnailSize)
                .background(fill, MaterialTheme.shapes.small)
                .dearbyThumbnailCenter()
                .alignBy(DearbyThumbnailCenter),
        )
        Column(
            Modifier.weight(1f).alignBy { it.measuredHeight / 2 },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Bar(0.5f, 12.dp, fill)
            Bar(0.85f, 17.dp, fill)
            Bar(0.4f, 12.dp, fill)
            Bar(0.3f, 12.dp, fill)
        }
    }
}

@Composable
private fun Bar(fraction: Float, height: Dp, color: Color) {
    Box(
        Modifier.fillMaxWidth(fraction).height(height)
            .background(color, MaterialTheme.shapes.extraSmall),
    )
}
