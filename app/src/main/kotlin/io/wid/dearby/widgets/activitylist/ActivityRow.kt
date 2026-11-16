package io.wid.dearby.widgets.activitylist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import io.wid.dearby.shared.ui.dearbySharedBounds
import io.wid.dearby.shared.ui.rememberNow
import java.time.LocalDate

internal val ThumbnailSize = 64.dp

/** 행의 종류: 기본은 모집 줄 · 장소 줄 · 구분 줄이고, 프로그램 화면의 지난 활동은 상태 줄(`활동 종료`)만 둔다(시안 ⑥) */
sealed interface ActivityRowStyle {
    data object Recruiting : ActivityRowStyle

    data class Past(val today: LocalDate) : ActivityRowStyle
}

/**
 * 활동 목록의 행 하나(시안 ① "행은 하나"): 왼쪽 열은 종류 라벨 → 64dp 로고, 글 열은 조직 · 프로그램 줄 → 활동 이름 →
 * 모집 줄 → 장소 줄 → 구분 줄(묶음마다 한 줄). 날짜 소제목 아래에서는 모집 줄에 시각만 쓰고(`23:59 마감`),
 * 소제목이 없는 목록([showDate])에서는 남은 날을 쓴다(`모집 마감 D-8`, `모집 시작 12월 1일 (화) D-15`).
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
        is ActivityRowStyle.Past -> PastActivityLabels.rowSpoken(activity, style.today)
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
                // 기본은 썸네일 폭(64dp)이고, 큰 글자에서는 종류 이름이 잘리지 않게 그만큼 넓어진다
                Modifier.widthIn(min = ThumbnailSize, max = ThumbnailSize * 2),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ProgramKindLabel(activity.program.kind)
                ProgramThumbnail(
                    activity.program,
                    ThumbnailSize,
                    Modifier.dearbySharedBounds("thumbnail:${activity.id}"),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                        if (showDate) {
                            // 날짜 소제목이 없는 목록(발견 · 검색): 남은 날과 시작 날짜(웹 discoverRow)
                            ActivityLabels.rowSchedule(activity, now)?.let {
                                DearbyMetaLine(
                                    R.drawable.ic_meta_calendar,
                                    it.label,
                                    it.value.orEmpty(),
                                    // 큰 글자에서 시작 날짜가 잘리지 않게 줄바꿈한다
                                    wrap = true,
                                    trailing = it.left?.text,
                                )
                            }
                        } else {
                            // 날짜 소제목 아래(홈 · 전체 목록 · 프로그램 화면): 시각만 쓴다(웹 홈)
                            ActivityLabels.rowRecruitment(activity)?.let {
                                DearbyMetaLine(
                                    R.drawable.ic_meta_calendar,
                                    ActivityLabels.RECRUITMENT,
                                    it,
                                )
                            }
                        }
                        ActivityLabels.rowPlace(activity)?.let {
                            DearbyMetaLine(R.drawable.ic_group_pin, ActivityLabels.PLACE, it)
                        }
                        ActivityLabels.rowTrackLines(activity).forEach {
                            DearbyMetaLine(trackGroupIcon(it.icon), it.name, it.values, wrap = true)
                        }
                    }

                    is ActivityRowStyle.Past ->
                        PastActivityLabels.statusLine(activity, style.today)?.let {
                            DearbyMetaLine(R.drawable.ic_meta_calendar, null, it)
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
                .background(fill, MaterialTheme.shapes.small),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
