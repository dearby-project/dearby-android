package io.wid.dearby.widgets.activitylist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ui.trackGroupIcon
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityLabels
import io.wid.dearby.entities.myactivity.MyActivityTrack
import io.wid.dearby.entities.myactivity.ui.ProgressTrackView
import io.wid.dearby.entities.myactivity.ui.StatusGlyph
import io.wid.dearby.entities.myactivity.ui.myActivityStatusColor
import io.wid.dearby.entities.program.ui.ProgramKindLabel
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyLivePill
import io.wid.dearby.shared.ui.DearbyMetaLine
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyThumbnailCenter
import io.wid.dearby.shared.ui.dearbySharedBounds
import io.wid.dearby.shared.ui.dearbyThumbnailCenter
import java.time.Instant

// 상태 이름이 썸네일 폭(64)보다 길면 좌우로 6씩까지만 나가고 그 위는 말줄임이다
private val StatusMaxWidth = ThumbnailSize + 12.dp

private const val TASK = "과제"

/**
 * 내 활동 행(시안 ① "행은 하나"): 왼쪽 열은 종류 라벨 → 64dp 로고 → 상태 줄(원 글리프 + 이름, 가운데),
 * 글 열은 조직 · 프로그램 줄 → 활동 이름 → 달력 줄(다음 일정 종류 + 청록 D-day) → 장소 줄 → 구분 줄(아직 고르지 않은 묶음만) → 진행 트랙.
 * 모집 줄은 없다(담은 활동의 다음 일정이 말한다). 줄 전체가 하나의 버튼이고 화면 읽기에는 한 덩어리로 읽는다
 * (제목 → 상태 → 다음 일정 → 장소 → 구분 → 조직 → 종류). [now]가 바뀌면(30초) 남은 시간을 다시 센다.
 * 이미 좌우 여백이 있는 목록(내 프로필 탭)은 [horizontalPadding]을 0으로 준다
 */
@Composable
fun MyActivityRow(
    item: MyActivity,
    now: State<Instant>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = DearbySpacing.gutter,
    /** 오늘 진행 중이면 썸네일 열 맨 아래에 LIVE 알약을 둔다 */
    live: Boolean = false,
    /** 참가 중 활동의 과제 줄 값(`3주차 4개 중 1개를 냈어요`). 없으면 줄을 그리지 않는다 */
    taskLine: String? = null,
) {
    val activity = item.activity
    val status = MyActivityLabels.status(item)
    val next = MyActivityLabels.nextLine(item, now.value)
    val track = MyActivityTrack.of(item, now.value)
    val spoken = MyActivityLabels.rowSpoken(item, now.value)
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
                if (status != null) {
                    // 열 폭을 꽉 채운 뒤 가운데에 두고, 이름이 길면 좌우로 조금 나가게 한다
                    Row(
                        Modifier.fillMaxWidth()
                            .wrapContentWidth(Alignment.CenterHorizontally, unbounded = true)
                            .widthIn(max = StatusMaxWidth),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StatusGlyph(status.status)
                        Text(
                            status.text,
                            style = MaterialTheme.typography.labelMedium,
                            color = myActivityStatusColor(status.status),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (live) DearbyLivePill(Modifier.align(Alignment.CenterHorizontally))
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
                next?.let {
                    DearbyMetaLine(
                        R.drawable.ic_meta_calendar,
                        it.label,
                        it.value,
                        emphasized = it.emphasized,
                    )
                }
                taskLine?.let { DearbyMetaLine(R.drawable.ic_meta_seal, TASK, it) }
                MyActivityLabels.placeLine(item)?.let {
                    DearbyMetaLine(R.drawable.ic_group_pin, ActivityLabels.PLACE, it)
                }
                // 수료(본인 기록이면 `본인이 기록함`)
                MyActivityLabels.completionValue(item, seoulToday(now.value))?.let {
                    DearbyMetaLine(R.drawable.ic_meta_seal, MyActivityLabels.COMPLETION, it)
                }
                MyActivityLabels.trackLines(item).forEach {
                    DearbyMetaLine(trackGroupIcon(it.icon), it.name, it.values, wrap = true)
                }
                // 글 열 맨 아래. 왼쪽 열이 더 높아도 트랙은 글 바로 아래에 붙는다
                track?.let { ProgressTrackView(it, Modifier.padding(top = 3.dp)) }
            }
        }
    }
}
