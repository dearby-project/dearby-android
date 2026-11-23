package io.wid.dearby.views.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ViewTimeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.OccurrenceMark
import io.wid.dearby.entities.activity.ScheduleChanges
import io.wid.dearby.entities.activity.ui.OccurrenceMarkBadge
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.program.ui.ProgramCoverThumbnail
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.entities.timetable.TimetableEntry
import io.wid.dearby.entities.timetable.TodayCard
import io.wid.dearby.features.liveevent.LiveEventState
import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.lib.weekdayText
import io.wid.dearby.shared.ui.DearbyBadge
import io.wid.dearby.shared.ui.DearbyBadgeKind
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyLiveIcon
import io.wid.dearby.shared.ui.DearbyLivePill
import io.wid.dearby.shared.ui.DearbyMetaLine
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.LogoTile
import io.wid.dearby.shared.ui.cardFill
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.dearbyShadow
import io.wid.dearby.widgets.activitylist.FeedSectionTitle
import java.time.LocalDate

/**
 * 홈 맨 위의 "오늘"(계약 "홈의 오늘과 내 활동", 서버 timetable.md "오늘 카드", 시안 MyApps): 빠른 단추 `오늘 시간표`(진행 중인 칸이 있으면
 * LIVE 점)와 오늘 걸친 칸의 카드(둘까지). 카드는 `오늘` · 날짜, 활동 이름, 시각 · 장소, 진행 중이면 `LIVE`, 그 아래 `지금` · `다음` 줄.
 * 고를 시간대는 제목 없이 "고를 항목 n개"와 `고르기`(계약). 카드를 누르면 그 활동의 시간표(내 일정), 고르기는 전체로 간다.
 * 카드가 없으면 이 묶음 전체를 그리지 않는다. 고친 회차는 `바뀐 일정`, 보강 일정은 `보강`을 붙인다(칸의 `changed` · `makeup`)
 */
@Composable
internal fun TodaySection(
    cards: List<TodayCard>,
    today: LocalDate,
    onOpenMyTimetable: () -> Unit,
    onOpenTimetable: (activityId: String, choose: Boolean) -> Unit,
    live: LiveEventState = LiveEventState(),
    onPin: (activityId: String, on: Boolean) -> Unit = { _, _ -> },
    onOpenLiveSettings: () -> Unit = {},
    summaryOf: (String) -> ActivitySummary? = { null },
) {
    if (cards.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = DearbySpacing.gutter, vertical = 8.dp)) {
            DearbyMintButton(onClick = onOpenMyTimetable) {
                if (cards.any { it.live }) {
                    Box(
                        Modifier.size(
                            8.dp,
                        ).background(MaterialTheme.colorScheme.error, CircleShape),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Icon(
                    Icons.Outlined.ViewTimeline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.home_today_timetable))
            }
        }
        // 구역 소제목(시안 `h2` + `sub2`): `오늘`과 날짜
        FeedSectionTitle(
            stringResource(R.string.home_today_title),
            stringResource(
                R.string.home_today_date,
                today.monthValue,
                today.dayOfMonth,
                today.weekdayText(),
            ),
        )
        Column(
            Modifier.fillMaxWidth().padding(vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            cards.take(2).forEach { card ->
                TodayCardView(
                    card,
                    summaryOf(card.block.activityId),
                    onOpenTimetable,
                    live,
                    onPin,
                    onOpenLiveSettings,
                )
            }
        }
    }
}

/**
 * 오늘 카드(시안 23): 왼쪽 64 폭 열(종류, 썸네일, 진행 중이면 LIVE 알약), 오른쪽 글 열(조직 · 시리즈, 바뀐 일정 · 보강 배지, 이름,
 * `오늘 10:00 ~ 18:00` · `장소 …` 줄), 구분선 아래 `지금` · `다음` 줄. 종류 · 썸네일 · 조직은 같은 활동의 내 활동 응답에서 가져온다([summary]).
 * 카드를 누르면 그 활동의 내 일정, `고르기`는 전체로 간다
 */
@Composable
private fun TodayCardView(
    card: TodayCard,
    summary: ActivitySummary?,
    onOpenTimetable: (String, Boolean) -> Unit,
    live: LiveEventState,
    onPin: (String, Boolean) -> Unit,
    onOpenLiveSettings: () -> Unit,
) {
    // 고친 회차면 `바뀐 일정`(바꾼 제목 · 장소는 서버가 칸에 넣어 준다), 보강 일정이면 `보강`
    val block = card.block
    val name = listOfNotNull(block.activityName, block.title).joinToString(" · ")
    val time = listOfNotNull(block.from?.time?.clockText(), block.to?.time?.clockText())
        .joinToString(" ~ ").ifEmpty { null }
    val place = block.place?.let {
        ActivityLabels.nonEmpty(it.name) ?: ActivityLabels.nonEmpty(it.short)
    }
    val spoken = listOfNotNull(
        name,
        if (card.live) stringResource(R.string.home_today_live) else null,
        time?.let { "오늘 $it" },
        place?.let { "장소 $it" },
    ).joinToString(", ")
    // 카드 전체가 아니라 윗부분(종류 · 썸네일 · 이름 · 시각 · 장소)만 그 활동의 내 일정으로 가는 버튼이다. 고르기와 썸네일 아래 Live 아이콘
    // 단추는 따로 눌린다(안쪽 clickable이 누름을 먼저 받는다). 화면 읽기는 윗부분을 [spoken] 한 덩어리로 읽고 Live 단추는 따로 읽는다:
    // 윗부분의 글 · 그림은 의미를 지우고(clearAndSetSemantics) Live 단추만 자기 의미를 가진 채 남긴다
    var explainingOff by remember { mutableStateOf(false) }
    val liveSlot: (@Composable () -> Unit)? = if (!block.cancelled && card.state != "ENDED") {
        { LiveButton(block.activityId, live, onPin) { explainingOff = true } }
    } else {
        null
    }
    CardSurface {
        Column(
            Modifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .clickable(
                        onClickLabel = stringResource(R.string.activity_open_timetable),
                        role = Role.Button,
                    ) { onOpenTimetable(block.activityId, false) }
                    .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 10.dp)
                    .semantics { contentDescription = spoken },
            ) {
                CardBody(summary?.program, name, live = card.live, liveSlot = liveSlot) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val trailing: @Composable () -> Unit = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (block.changed) OccurrenceMarkBadge(OccurrenceMark.Changed)
                                if (block.makeup) {
                                    DearbyBadge(ScheduleChanges.MAKEUP, kind = DearbyBadgeKind.Mint)
                                }
                            }
                        }
                        if (summary != null) {
                            OrgLine(summary.program, trailing)
                        } else {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                trailing()
                            }
                        }
                        CardTitle(name)
                        time?.let { DearbyMetaLine(R.drawable.ic_meta_calendar, "오늘", it) }
                        place?.let {
                            DearbyMetaLine(R.drawable.ic_group_pin, ActivityLabels.PLACE, it)
                        }
                        if (card.state == "ENDED") {
                            Text(
                                stringResource(R.string.home_today_ended),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (card.current != null || card.next != null) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        thickness = 0.5.dp,
                    )
                    card.current?.let {
                        NowLine(R.string.home_today_now, it, current = true) {
                            onOpenTimetable(block.activityId, true)
                        }
                    }
                    card.next?.let {
                        NowLine(R.string.home_today_next, it, current = false) {
                            onOpenTimetable(block.activityId, true)
                        }
                    }
                }
            }
        }
    }
    if (explainingOff) {
        LiveOffDialog(
            live,
            onOpenSettings = {
                explainingOff = false
                onOpenLiveSettings()
            },
            onDismiss = { explainingOff = false },
        )
    }
}

// `지금` · `다음` 한 줄(시안 14): 36dp 칩(지금은 민트 면, 다음은 선), 제목(고를 시간대면 "고를 항목 n개"), 시각, 오른쪽에 고르기
@Composable
private fun NowLine(label: Int, entry: TimetableEntry, current: Boolean, onChoose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val colors = MaterialTheme.colorScheme
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = if (current) colors.onPrimaryContainer else colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            // 큰 글자에서는 칩이 글자만큼 넓어진다(글자를 세로로 접지 않는다)
            softWrap = false,
            modifier = Modifier.widthIn(min = 36.dp)
                .clip(RoundedCornerShape(12.dp))
                .then(
                    if (current) {
                        Modifier.background(colors.primaryContainer)
                    } else {
                        Modifier.border(1.dp, colors.outlineVariant, RoundedCornerShape(12.dp))
                    },
                )
                .padding(horizontal = 4.dp, vertical = 5.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                if (entry.isChoice) {
                    stringResource(R.string.timetable_choice_count, entry.count ?: 0)
                } else {
                    entry.item?.title.orEmpty()
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(entry.start?.time, entry.end?.time).joinToString(" ~ "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (entry.isChoice) {
            DearbyMintButton(onClick = onChoose) { Text(stringResource(R.string.timetable_choose)) }
        }
    }
}

/**
 * 썸네일 바로 아래의 Live 아이콘 단추(계약 "잠금 화면의 진행 중 표시", 2026-11-23 사용자 결정 "프로그램 로고 아래에 Live 로띠 아이콘 버튼").
 * 썸네일 폭 64 × 48dp 전체가 눌리고 그림은 24dp [DearbyLiveIcon](직접 만든 Lottie)이다.
 * - 꺼짐: 멈춘 아이콘(보조 글자색). 누르면 30분 전 규칙과 상관없이 그 활동을 바로 띄우고 아이콘이 강조색으로 움직인다(동작 줄이기면 정지). 다시 누르면 내린다
 * - 시스템 알림이 꺼져 있거나 알림 설정의 "행사 진행 중 표시"가 꺼져 있으면 아이콘을 흐리게 두고, 누르면 켜는 방법과 `설정 열기`를 대화상자로 알린다([onExplainOff])
 * - 화면 읽기: 이름 "잠금 화면에 띄우기" · "그만 띄우기", 켜짐은 selected, 꺼진 설정이면 상태 설명
 */
@Composable
private fun LiveButton(
    activityId: String,
    live: LiveEventState,
    onPin: (String, Boolean) -> Unit,
    onExplainOff: () -> Unit,
) {
    val available = live.permitted && live.enabled
    val showing = available && live.showing == activityId
    val description = stringResource(
        if (showing) R.string.home_today_unpin else R.string.home_today_pin,
    )
    val offState = stringResource(R.string.home_today_pin_off_state)
    Box(
        Modifier.size(width = 64.dp, height = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button) {
                if (available) onPin(activityId, !showing) else onExplainOff()
            }
            .semantics {
                contentDescription = description
                selected = showing
                if (!available) stateDescription = offState
            },
        contentAlignment = Alignment.Center,
    ) {
        DearbyLiveIcon(on = showing, modifier = Modifier.alpha(if (available) 1f else 0.38f))
    }
}

/** 잠금 화면 표시가 꺼져 있을 때 Live 아이콘을 누르면 뜨는 안내: 무엇을 켜야 하는지와 `설정 열기` · `닫기` */
@Composable
private fun LiveOffDialog(live: LiveEventState, onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        modifier = dearbyDialogOutline(),
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_today_pin_off_title)) },
        text = {
            Text(
                stringResource(
                    if (live.permitted) {
                        R.string.home_today_pin_off_switch
                    } else {
                        R.string.home_today_pin_off_system
                    },
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.home_today_pin_open_settings))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.home_today_pin_close)) }
        },
    )
}

/** 카드 면: 라이트는 흰 면에 부드러운 그림자, 다크는 카드 면에 0.5dp 선. 누르는 영역은 안쪽이 정한다 */
@Composable
private fun CardSurface(content: @Composable () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Surface(
        modifier = Modifier.fillMaxWidth().padding(
            horizontal = DearbySpacing.gutter,
            vertical = 6.dp,
        ).dearbyShadow(shape),
        shape = shape,
        color = cardFill(),
    ) {
        content()
    }
}

/**
 * 두 열: 왼쪽 64 폭(종류 11/600, 64 썸네일, 바로 아래 [liveSlot](Live 아이콘 단추), [live]면 LIVE 알약), 오른쪽 글 열([text]).
 * [liveSlot] 말고는 화면 읽기 의미를 지운다(카드가 한 덩어리로 읽는다)
 */
@Composable
private fun CardBody(
    program: Program?,
    name: String,
    live: Boolean = false,
    liveSlot: (@Composable () -> Unit)? = null,
    text: @Composable () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Column(
            // 기본은 썸네일 폭(64dp)이고, 큰 글자에서는 종류 이름과 LIVE 알약이 잘리지 않게 그만큼 넓어진다
            Modifier.widthIn(min = 64.dp, max = 128.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            program?.let { ProgramKind.label(it.kind) }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
            // 썸네일과 Live 단추는 붙여 둔다(단추의 누르는 영역이 썸네일과 겹치지 않게 바로 아래에서 시작)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.clearAndSetSemantics { }) {
                    if (program != null) {
                        ProgramCoverThumbnail(program, 64.dp)
                    } else {
                        LogoTile(emptyList(), null, name.take(1), 64.dp)
                    }
                }
                liveSlot?.invoke()
            }
            if (live) DearbyLivePill(Modifier.clearAndSetSemantics { })
        }
        Column(Modifier.weight(1f).clearAndSetSemantics { }) { text() }
    }
}

/** 조직 줄: 16 조직 로고와 "조직 · 시리즈"(13 회색, 한 줄 말줄임), 오른쪽 끝 [trailing](배지) */
@Composable
private fun OrgLine(program: Program, trailing: @Composable () -> Unit = {}) {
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
private fun CardTitle(name: String) {
    // 다른 화면(시간표)으로 가는 카드라 이름 끝에 chevron을 둔다
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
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
