package io.wid.dearby.views.home

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ViewTimeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.wid.dearby.R
import io.wid.dearby.entities.timetable.TodayCard
import io.wid.dearby.features.liveevent.ENDED_SHOWN
import io.wid.dearby.features.liveevent.LiveEventState
import io.wid.dearby.features.liveevent.LiveEventText
import io.wid.dearby.features.liveevent.LiveEventView
import io.wid.dearby.features.liveevent.LivePhase
import io.wid.dearby.features.liveevent.TimedEntry
import io.wid.dearby.features.liveevent.clock
import io.wid.dearby.shared.ui.DearbyLivePill
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.dearbyShadow
import io.wid.dearby.shared.ui.rememberNow
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant

// iOS 잠금 화면 카드(`TodayLockScreenView`, 시안 ㉕)가 쓰는 값. 잠금 화면은 라이트에서도 어둡게 그려지므로 이 카드 안에서만 쓰는 상수이고
// 공통 토큰은 늘리지 않는다
private val LockSurface = Color(0xFF161A24)
private val LiveDot = Color(0xFF30D158)
private val MoveTeal = Color(0xFF5FD4D2)
private val OnLock = Color.White

/** 빠른 단추 `오늘 시간표`(계약 "홈의 오늘과 내 활동"): 오늘 걸친 칸이 있을 때만. 진행 중인 칸이 있으면 LIVE 점이 붙는다 */
@Composable
internal fun TodayShortcut(cards: List<TodayCard>, onOpenMyTimetable: () -> Unit) {
    if (cards.isEmpty()) return
    Row(Modifier.padding(horizontal = DearbySpacing.gutter, vertical = 8.dp)) {
        DearbyMintButton(onClick = onOpenMyTimetable) {
            if (cards.any { it.live }) {
                Box(
                    Modifier.size(8.dp).background(MaterialTheme.colorScheme.error, CircleShape),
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
}

/**
 * 홈 맨 위의 Live 카드(계약 "앱의 Live 카드", iOS 잠금 화면 카드와 같은 모양): 진행 중 알림이 지금 띄우고 있는 활동([view])만 나온다.
 * 어두운 면에 머리 줄(켜진 LIVE 토글 · 다음까지 남은 시간) → 지금 항목 제목 → 활동 이름 → 다음 항목 → 진행 막대. 항목 사이 빈 시간은 청록
 * `○○로 이동`, 시작 전은 첫 항목과 시작까지 남은 시간, 끝났으면 `오늘 일정이 모두 끝났어요`. 카드를 누르면 그 활동의 오늘 "내 일정",
 * 고를 항목은 제목 대신 `고를 항목 n개`와 `고르기`([onChoose]). 머리 줄의 LIVE 토글을 누르면 끈다([onStop]): 카드가 사라지고 내 활동 줄의 알약도 같이 꺼진 모양이 된다(줄은 처음부터 그대로 있다).
 *
 * 남은 시간 · 막대는 1초마다 이 카드 안에서 다시 센다. 항목 경계를 지나면([onElapsed]) 알림과 같은 계산으로 다시 그린다
 * (경계 알람이 늦어도 앱이 앞에 있으면 바로 넘어간다)
 */
@Composable
internal fun LiveCard(
    view: LiveEventView,
    onOpen: () -> Unit,
    onChoose: () -> Unit,
    onStop: () -> Unit,
    onElapsed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val now by rememberNow(1_000)
    val elapsed by rememberUpdatedState(onElapsed)
    val refreshAt = if (view.phase == LivePhase.Ended) view.end + ENDED_SHOWN else view.countdownTo
    LaunchedEffect(view.phase, refreshAt) {
        refreshAt?.let {
            delay(Duration.between(Instant.now(), it).toMillis().coerceAtLeast(0) + 300)
            elapsed()
        }
    }
    val content = LiveEventText.of(context, view)
    // 화면에 보이는 순서로 읽는다: 머리 줄의 상태(`LIVE`는 `진행 중`, `시작 전`, `종료`) → 제목 · 본문 · 부가 줄
    val status = stringResource(
        when (view.phase) {
            LivePhase.Live -> R.string.live_card_in_progress
            LivePhase.Before -> R.string.live_card_before
            LivePhase.Ended -> R.string.live_card_over
        },
    )
    val spoken = listOfNotNull(status, content.title, content.detail ?: content.text, content.sub)
        .joinToString(", ")
    val shape = MaterialTheme.shapes.large
    Surface(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = DearbySpacing.gutter, vertical = 6.dp)
            .dearbyShadow(shape),
        shape = shape,
        color = LockSurface,
        contentColor = OnLock,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clickable(
                    onClickLabel = stringResource(R.string.activity_open_timetable),
                    role = Role.Button,
                    onClick = onOpen,
                )
                .semantics { contentDescription = spoken }
                // 위쪽은 48dp 토글이 이미 띄워 주므로 덜 둔다
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when (view.phase) {
                LivePhase.Before -> Before(view, content.title, now, onStop, onChoose)

                LivePhase.Ended -> Ended(content.title, onStop)

                LivePhase.Live -> when {
                    view.current != null -> Session(view, content.title, now, onStop, onChoose)
                    view.next != null -> Moving(view, content.title, now, onStop, onChoose)
                    else -> Plain(view, content.title, now, onStop)
                }
            }
        }
    }
}

@Composable
private fun Header(
    label: String,
    dot: Color,
    onStop: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LiveToggle(label, dot, onStop)
        Spacer(Modifier.weight(1f))
        Box(Modifier.clearAndSetSemantics { }) { trailing?.invoke() }
    }
}

// 머리 줄의 `LIVE` 표시가 끄는 토글이다: 초록 점 + 글자를 흰 선 캡슐로 감싸 단추로 보이게 하고, 누르는 영역은 48dp 이상
@Composable
private fun LiveToggle(label: String, dot: Color, onStop: () -> Unit) {
    val description = stringResource(R.string.home_today_unpin)
    Box(
        Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onStop)
            .semantics {
                contentDescription = description
                selected = true
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.clearAndSetSemantics { }
                .border(1.dp, OnLock.copy(alpha = 0.3f), CircleShape)
                .padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = dot,
                maxLines = 1,
            )
        }
    }
}

// 남은 시간(13 SemiBold, 숫자 고정폭) + 뒤 글자(`남음` · `후 시작`)
@Composable
private fun Remaining(target: Instant, now: Instant, suffix: String, color: Color = OnLock) {
    val seconds = Duration.between(now, target).seconds.coerceAtLeast(0)
    val text = if (seconds >= 3600) {
        "%d:%02d:%02d".format(seconds / 3600, seconds % 3600 / 60, seconds % 60)
    } else {
        "%02d:%02d".format(seconds / 60, seconds % 60)
    }
    val style = MaterialTheme.typography.labelLarge.copy(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text, style = style, color = color, maxLines = 1)
        Text(suffix, style = style, color = color, maxLines = 1)
    }
}

// 항목 제목(17/700). 고를 항목이면 오른쪽에 `고르기`
@Composable
private fun EntryTitle(text: String, choice: Boolean, onChoose: () -> Unit, maxLines: Int = 2) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = OnLock,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
        if (choice) ChooseChip(onChoose)
    }
}

@Composable
private fun ChooseChip(onChoose: () -> Unit) {
    Box(
        Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onChoose),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.timetable_choose),
            Modifier.border(1.dp, MoveTeal, CircleShape)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MoveTeal,
            maxLines = 1,
        )
    }
}

@Composable
private fun SubLine(text: String, alpha: Float = 0.7f) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = OnLock.copy(alpha = alpha),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

// 다음 줄: 항목 제목(흰색) 아래 `→ 10:50 시작 · 장소`(흰 65%)
@Composable
private fun NextLine(view: LiveEventView, next: TimedEntry?, onChoose: () -> Unit) {
    if (next == null) return
    val context = LocalContext.current
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                LiveEventText.entryTitle(context, next),
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = OnLock,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (next.entry.isChoice) ChooseChip(onChoose)
        }
        SubLine(stringResource(R.string.live_card_arrow, startLine(context, view, next)), 0.65f)
    }
}

// `10:50 시작 · 장소`. 항목이 없으면 칸의 시작 시각과 장소
private fun startLine(context: Context, view: LiveEventView, entry: TimedEntry?): String =
    listOfNotNull(
        context.getString(R.string.live_starts, (entry?.start ?: view.start).clock()),
        if (entry !=
            null
        ) {
            LiveEventText.entryPlace(entry, view)
        } else {
            LiveEventText.blockPlace(view)
        },
    ).joinToString(" · ")

@Composable
private fun Bar(start: Instant, end: Instant, now: Instant) {
    val total = Duration.between(start, end).toMillis().coerceAtLeast(1)
    val fraction = (Duration.between(start, now).toMillis().toFloat() / total).coerceIn(0f, 1f)
    Box(
        Modifier.padding(top = 8.dp)
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(OnLock.copy(alpha = 0.2f)),
    ) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(MoveTeal))
    }
}

// 지금 항목이 있는 진행 중
@Composable
private fun Session(
    view: LiveEventView,
    activity: String,
    now: Instant,
    onStop: () -> Unit,
    onChoose: () -> Unit,
) {
    val context = LocalContext.current
    val current = checkNotNull(view.current)
    Header(
        stringResource(R.string.home_today_live),
        LiveDot,
        onStop,
    ) { Remaining(current.end, now, stringResource(R.string.live_card_left)) }
    EntryTitle(LiveEventText.entryTitle(context, current), current.entry.isChoice, onChoose)
    SubLine(
        listOfNotNull(activity, LiveEventText.entryPlace(current, view)).joinToString(" · "),
    )
    NextLine(view, view.next, onChoose)
    Bar(current.start, current.end, now)
}

// 항목 사이 빈 시간: 청록 `○○로 이동`, 지난 항목의 끝부터 다음 항목의 시작까지를 막대로
@Composable
private fun Moving(
    view: LiveEventView,
    activity: String,
    now: Instant,
    onStop: () -> Unit,
    onChoose: () -> Unit,
) {
    val context = LocalContext.current
    val next = checkNotNull(view.next)
    val place = LiveEventText.entryPlace(next, view)
    val previousEnd = view.entries.map { it.end }.filter { it <= now }.maxOrNull()
        ?: now.minusSeconds(60)
    Header(
        stringResource(R.string.home_today_live),
        LiveDot,
        onStop,
    ) { Remaining(next.start, now, stringResource(R.string.live_card_starts_in), MoveTeal) }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.AutoMirrored.Outlined.DirectionsWalk,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MoveTeal,
        )
        Text(
            if (place != null) {
                stringResource(R.string.live_card_move_to, place)
            } else {
                stringResource(R.string.live_card_move_next)
            },
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = MoveTeal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            LiveEventText.entryTitle(context, next),
            Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = OnLock,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (next.entry.isChoice) ChooseChip(onChoose)
    }
    SubLine(activity)
    Bar(previousEnd, maxOf(next.start, previousEnd.plusSeconds(1)), now)
}

// 칸의 시각만 있는 진행 중(시간표가 없는 이벤트 · 일정): 활동 이름과 끝 시각 · 장소
@Composable
private fun Plain(view: LiveEventView, activity: String, now: Instant, onStop: () -> Unit) {
    val context = LocalContext.current
    Header(
        stringResource(R.string.home_today_live),
        LiveDot,
        onStop,
    ) { Remaining(view.end, now, stringResource(R.string.live_card_left)) }
    Text(
        activity,
        style = MaterialTheme.typography.titleMedium.copy(
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
        ),
        color = OnLock,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    SubLine(
        listOfNotNull(
            context.getString(R.string.live_until_end, view.end.clock()),
            LiveEventText.blockPlace(view),
        ).joinToString(" · "),
    )
    Bar(view.start, view.end, now)
}

// 시작 전: 흐린 점 `시작 전`, 첫 항목과 시작까지 남은 시간
@Composable
private fun Before(
    view: LiveEventView,
    activity: String,
    now: Instant,
    onStop: () -> Unit,
    onChoose: () -> Unit,
) {
    val context = LocalContext.current
    val first = view.first
    Header(
        stringResource(R.string.live_card_before),
        OnLock.copy(alpha = 0.6f),
        onStop,
    ) { Remaining(view.start, now, stringResource(R.string.live_card_starts_in)) }
    if (first != null) {
        EntryTitle(LiveEventText.entryTitle(context, first), first.entry.isChoice, onChoose)
        SubLine(activity)
    } else {
        EntryTitle(activity, choice = false, onChoose = onChoose)
    }
    SubLine(startLine(context, view, first), 0.65f)
}

// 끝난 뒤 잠시
@Composable
private fun Ended(activity: String, onStop: () -> Unit) {
    Header(stringResource(R.string.live_card_over), OnLock.copy(alpha = 0.6f), onStop)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(22.dp))
        Text(
            stringResource(R.string.live_card_all_done),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = OnLock,
        )
    }
    SubLine(activity)
}

/**
 * 내 활동 줄의 로고 아래 `LIVE` 알약 토글(계약 "잠금 화면의 진행 중 표시", 2026-11-23 "Live 비활성화 상태랑 활성화 상태만"):
 * 알약([DearbyLivePill]) 자체가 단추다. 알약 크기는 그대로 두고(줄 높이를 늘리지 않는다) 누르는 영역은 Compose의 기본 최소 누름 영역(48dp)이 넓힌다. 켜진 활동의 줄은 켜진 모양이고,
 * 꺼진 활동을 누르면 30분 전 규칙과 상관없이 그 활동을 바로 띄운다(켜지면 위 Live 카드가 생기고 줄은 그대로 남는다. 줄이나 카드의 알약으로 끄면 둘 다 꺼진 모양).
 * 시스템 알림이 꺼져 있거나 알림 설정의 "행사 진행 중 표시"가 꺼져 있으면 누를 때 켜는 방법과 `설정 열기`를 대화상자로 알린다([onExplainOff]).
 * 화면 읽기: 이름 "잠금 화면에 띄우기" · "그만 띄우기", 켜짐은 selected, 꺼진 설정이면 상태 설명
 */
@Composable
internal fun LivePillToggle(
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
    // 자리는 알약 크기(56×28) 그대로다(웹 · iOS는 알약 크기의 빈 자리를 두고 단추를 그 위에 얹는다). 48dp 누름 영역은 Compose가 알약 둘레로
    // 자동으로 넓혀 주고(`ViewConfiguration.minimumTouchTargetSize`), 자리를 48dp로 잡으면 줄이 20dp 길어진다
    Box(
        Modifier.clip(CircleShape)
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
        DearbyLivePill(on = showing)
    }
}

/** 잠금 화면 표시가 꺼져 있을 때 LIVE 알약을 누르면 뜨는 안내: 무엇을 켜야 하는지와 `설정 열기` · `닫기` */
@Composable
internal fun LiveOffDialog(
    live: LiveEventState,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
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
