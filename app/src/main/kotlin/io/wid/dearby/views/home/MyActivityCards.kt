package io.wid.dearby.views.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.myactivity.ActivityTasks
import io.wid.dearby.entities.myactivity.ApplyingProgress
import io.wid.dearby.entities.myactivity.CardBadge
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityCardLabels
import io.wid.dearby.entities.myactivity.StageCell
import io.wid.dearby.entities.myactivity.TrackState
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.entities.program.ui.ProgramCoverThumbnail
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyMetaLine
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.LogoTile
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.cardFill
import io.wid.dearby.shared.ui.dearbyCardBorder
import java.time.Instant
import java.time.LocalDate

/** 구역 소제목(시안 14): 제목 오른쪽에 보조 글이 같은 줄에 놓인다 */
@Composable
internal fun HomeSectionHeader(title: String, sub: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(
            start = DearbySpacing.gutter,
            end = DearbySpacing.gutter,
            top = 16.dp,
            bottom = 4.dp,
        ),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        if (!sub.isNullOrEmpty()) {
            Text(
                sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 지원 중 카드(시안 23): 왼쪽 64 폭 열(종류, 64 썸네일), 오른쪽 글 열(조직 로고 · "조직 · 시리즈" 줄과 오른쪽 위 `D-2 · 적성진단` 배지, 이름,
 * 다음 일정 정보 줄). 선발 단계가 여럿이면 글 열 아래(왼쪽 76 들여쓰기)에 가로 진행 막대, 앱 참여 승인 대기면 `승인 대기` 알약과
 * "결과가 나오면 알려 드려요." 카드 전체가 그 활동의 상세로 가는 버튼이다
 */
@Composable
internal fun ApplyingCard(item: MyActivity, today: LocalDate, now: Instant, onClick: () -> Unit) {
    val badge = MyActivityCardLabels.applyingBadge(item, now)
    val stages = (MyActivityCardLabels.progress(item) as? ApplyingProgress.Stages)?.cells
    val info = MyActivityCardLabels.nextInfo(item, today)
    val pendingText = stringResource(R.string.home_card_pending)
    val notifyText = stringResource(R.string.home_card_pending_note)
    val spoken = listOfNotNull(
        item.activity.name,
        badge?.spoken,
        info?.let { "${it.first} ${it.second}" },
        stages?.let(MyActivityCardLabels::stagesSpoken) ?: "$pendingText, $notifyText",
    ).joinToString(", ")
    CardFrame(onClick, spoken) {
        CardBody(item.activity.program, item.activity.name) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                OrgLine(item.activity.program) {
                    if (badge != null) {
                        DearbyBadge(badge.text, spoken = badge.spoken)
                    } else if (stages == null) {
                        PendingPill(pendingText)
                    }
                }
                CardTitle(item.activity.name)
                if (info != null && (stages != null || badge != null)) {
                    DearbyMetaLine(R.drawable.ic_meta_calendar, info.first, info.second)
                } else if (stages == null && badge == null) {
                    Text(
                        notifyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        stages?.let { StageBar(it) }
    }
}

/**
 * 참가 중 카드(시안 23): 지원 중 카드와 같은 두 열. 오른쪽 위 `D-4 · 과제`, 정보 줄 `과제 3주차 4개 중 1개를 냈어요` · `다음 일정 11월 21일 (토) 14:00`,
 * 글 열 아래에 진행 막대(지원 · 선발 · 활동 일정)
 */
@Composable
internal fun ParticipatingCard(
    item: MyActivity,
    tasks: ActivityTasks?,
    today: LocalDate,
    now: Instant,
    onClick: () -> Unit,
) {
    val badge = MyActivityCardLabels.participatingBadge(item, tasks, now)
    val taskValue = tasks?.let(MyActivityCardLabels::taskValue)
    val next = MyActivityCardLabels.nextInfo(item, today, genericSchedule = true)
    val cells = MyActivityCardLabels.participatingCells(item, now)
    val spoken = listOfNotNull(
        item.activity.name,
        badge?.spoken,
        taskValue?.let { "과제 $it" },
        next?.let { "${it.first} ${it.second}" },
        cells?.let(MyActivityCardLabels::stagesSpoken),
    ).joinToString(", ")
    CardFrame(onClick, spoken) {
        CardBody(item.activity.program, item.activity.name) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                OrgLine(item.activity.program) {
                    badge?.let { DearbyBadge(it.text, spoken = it.spoken) }
                }
                CardTitle(item.activity.name)
                taskValue?.let { DearbyMetaLine(R.drawable.ic_meta_seal, "과제", it) }
                next?.let { DearbyMetaLine(R.drawable.ic_meta_calendar, it.first, it.second) }
            }
        }
        cells?.let { StageBar(it) }
    }
}

/**
 * 카드 틀(시안 23): 그림자 없이 평평한 면과 얇은 테두리(앱의 구분선 색 `outlineVariant`, 2026-11-17 결정 "그림자 · 유리 없이 평평한 면 + 얇은 테두리"),
 * 안쪽 14, 카드 전체가 하나의 버튼(화면 읽기는 [spoken] 한 덩어리)
 */
@Composable
internal fun CardFrame(onClick: () -> Unit, spoken: String, content: @Composable () -> Unit) {
    CardSurface {
        Column(
            Modifier.fillMaxWidth()
                .clickable(
                    onClickLabel = stringResource(R.string.activity_open_detail),
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(14.dp)
                .clearAndSetSemantics { contentDescription = spoken },
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            content()
        }
    }
}

/** 카드 면: 라이트는 흰 면(페이지 바탕은 옅은 회색), 다크는 한 단계 밝은 면, 얇은 테두리. 누르는 영역은 안쪽이 정한다 */
@Composable
internal fun CardSurface(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(
            horizontal = DearbySpacing.gutter,
            vertical = 5.dp,
        ),
        shape = MaterialTheme.shapes.medium,
        color = cardFill(),
        border = dearbyCardBorder(),
    ) {
        content()
    }
}

/** 두 열: 왼쪽 64 폭(종류 11/600, 64 썸네일, 아래 [live]면 LIVE 알약), 오른쪽 글 열([text]) */
@Composable
internal fun CardBody(
    program: Program?,
    name: String,
    live: Boolean = false,
    text: @Composable () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Column(
            Modifier.width(64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            program?.let { ProgramKind.label(it.kind) }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (program != null) {
                ProgramCoverThumbnail(program, 64.dp)
            } else {
                LogoTile(emptyList(), null, name.take(1), 64.dp)
            }
            if (live) LivePill()
        }
        Column(Modifier.weight(1f)) { text() }
    }
}

// LIVE 알약 56×24(시안 23): 청록 면, 흰 막대 아이콘과 글
@Composable
private fun LivePill() {
    Row(
        Modifier.size(56.dp, 24.dp).background(TealFill, RoundedCornerShape(12.dp)),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.height(10.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            listOf(5, 10, 7).forEach {
                Box(
                    Modifier.width(
                        2.5.dp,
                    ).height(it.dp).background(OnTealFill, RoundedCornerShape(2.dp)),
                )
            }
        }
        Text(
            stringResource(R.string.home_today_live),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = OnTealFill,
            maxLines = 1,
        )
    }
}

/** 조직 줄: 16 조직 로고와 "조직 · 시리즈"(13 회색, 한 줄 말줄임), 오른쪽 끝 [trailing](배지 · 알약) */
@Composable
internal fun OrgLine(program: Program, trailing: @Composable () -> Unit = {}) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Row(
            Modifier.weight(1f).padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProgramThumbnail(program, 16.dp)
            Text(
                ActivityLabels.hostLine(program),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

@Composable
internal fun CardTitle(name: String) {
    // 다른 화면(활동 상세 · 시간표)으로 가는 카드라 이름 끝에 chevron을 둔다
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

// 승인 대기 알약: 선만(회색 테두리, 보조 글자)
@Composable
private fun PendingPill(text: String) {
    Surface(
        shape = RoundedCornerShape(percent = 50),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1,
        )
    }
}

// 선발 진행 막대: 지난 단계는 청록 채움, 지금 단계는 청록 빗금, 남은 단계는 옅은 면. 아래에 단계 이름 줄(지금 단계는 굵게)
@Composable
private fun StageBar(cells: List<StageCell>) {
    Column(Modifier.padding(start = 76.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            cells.forEach { StageSegment(it.state, Modifier.weight(1f)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            cells.forEach { cell ->
                Text(
                    cell.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (cell.state == TrackState.Upcoming) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    fontWeight = if (cell.state == TrackState.Current) FontWeight.Bold else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StageSegment(state: TrackState, modifier: Modifier) {
    val light = MaterialTheme.colorScheme.primaryContainer
    val shape = RoundedCornerShape(3.dp)
    val base = modifier.height(6.dp).clip(shape)
    when (state) {
        TrackState.Past -> Row(base.background(TealFill)) {}

        TrackState.Upcoming -> Row(base.background(light)) {}

        // 빗금: 135도 방향의 청록 줄(굵기 4, 간격 8)이 옅은 면 위에 반복된다
        TrackState.Current -> Row(
            base.background(light).drawWithContent {
                drawContent()
                val stroke = 4.dp.toPx()
                val step = 8.dp.toPx()
                clipRect {
                    var x = -size.height
                    while (x < size.width) {
                        drawLine(
                            TealFill,
                            Offset(x, size.height),
                            Offset(x + size.height, 0f),
                            strokeWidth = stroke,
                        )
                        x += step
                    }
                }
            },
        ) {}
    }
}
