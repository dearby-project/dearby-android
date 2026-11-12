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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import io.wid.dearby.entities.activity.ui.trackGroupIcon
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.entities.program.ui.programKindIcon
import io.wid.dearby.shared.ui.dearbySharedBounds

internal val ThumbnailSize = 64.dp

/**
 * 활동 목록의 행 하나(시안 ① "행은 하나"): 왼쪽 열은 종류 라벨 → 64dp 로고, 글 열은 조직 · 프로그램 줄 → 활동 이름 →
 * 모집 줄 → 장소 줄 → 구분 줄(묶음마다 한 줄). 날짜는 소제목에 있어 모집 줄은 시각만 쓴다.
 * 줄 전체가 하나의 버튼이고 화면 읽기에는 한 덩어리로 읽는다(제목 → 모집 → 장소 → 구분 → 조직 → 종류).
 * 내 활동 행은 상태 줄과 다음 일정이 더해져 [MyActivityRow]가 그린다
 */
@Composable
fun ActivityRow(activity: ActivitySummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spoken = ActivityLabels.rowSpoken(activity)
    Box(
        modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.activity_open_detail),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            Modifier.clearAndSetSemantics { contentDescription = spoken },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.width(ThumbnailSize),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KindLabel(activity.program.kind)
                ProgramThumbnail(
                    activity.program,
                    ThumbnailSize,
                    Modifier.dearbySharedBounds("thumbnail:${activity.id}"),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    ActivityLabels.hostLine(activity.program),
                    style = MaterialTheme.typography.bodyMedium,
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
                ActivityLabels.rowRecruitment(activity)?.let {
                    MetaLine(R.drawable.ic_meta_calendar, ActivityLabels.RECRUITMENT, it)
                }
                ActivityLabels.rowPlace(activity)?.let {
                    MetaLine(R.drawable.ic_group_pin, ActivityLabels.PLACE, it)
                }
                ActivityLabels.rowTrackLines(activity).forEach {
                    MetaLine(trackGroupIcon(it.icon), it.name, it.values, wrap = true)
                }
            }
        }
    }
}

// 종류 라벨: 아이콘과 이름을 작게(시안 `kd`, 11 보조색). 모르는 종류는 상세 머리처럼 라벨을 그리지 않는다
@Composable
internal fun KindLabel(kind: String) {
    val label = ProgramKind.label(kind) ?: return
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(
            painterResource(programKindIcon(kind)),
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// 아이콘 + 굵은 이름 + 값 한 줄(시안 `meta`). 값은 [wrap]이면 여러 줄로 이어지고 아니면 한 줄 말줄임이다.
// [emphasized]는 값을 청록 굵은 글자로 쓴다(내 활동 행의 D-day, 시안 `dday`)
@Composable
internal fun MetaLine(
    icon: Int,
    label: String,
    value: String,
    wrap: Boolean = false,
    emphasized: Boolean = false,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.padding(top = 3.dp).size(13.dp),
            tint = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasized) FontWeight.Bold else null,
            color = if (emphasized) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = if (wrap) Int.MAX_VALUE else 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 불러오는 동안의 자리 표시 행. 그림은 모양만 잡는 틀이라 화면 읽기에서는 숨기고,
 * [announcesLoading]인 행 하나만 "불러오는 중"을 알린다(여러 행이 되풀이해 읽지 않게)
 */
@Composable
fun ActivityRowPlaceholder(announcesLoading: Boolean, modifier: Modifier = Modifier) {
    val loading = stringResource(R.string.loading)
    val fill = MaterialTheme.colorScheme.surfaceContainer
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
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
