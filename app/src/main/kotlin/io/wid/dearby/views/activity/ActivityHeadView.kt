package io.wid.dearby.views.activity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityChoices
import io.wid.dearby.entities.activity.ActivityHead
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.program.ui.ProgramCover
import io.wid.dearby.entities.program.ui.programKindIcon
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.dearbySharedBounds
import io.wid.dearby.shared.ui.rememberNow
import java.time.Instant
import java.time.LocalDate

/**
 * 활동 상세의 머리(시안 ③ ④): 커버 → 종류 → 조직 · 프로그램 → 활동 이름 → 구분 표시([trackPicker]) → 남은 시간 캡슐과 상태 배지 → 모집 · 활동 · 장소 줄.
 * 목록의 요약으로도 상세 응답으로도 그릴 수 있어서 상세가 오기 전에 목록에서 가진 것으로 머리를 먼저 보인다.
 * 구분 표시는 고르기 전 · 일부 · 고른 뒤 모두 활동명 아래 줄이다(시안 2026-11-04). 내 활동에 추가 · 캘린더 연동 버튼(다음 이슈)이 이 아래에 붙는다
 */
@Composable
fun ActivityHeadView(
    head: ActivityHead,
    modifier: Modifier = Modifier,
    onOpenProgram: (() -> Unit)? = null,
    trackPicker: @Composable () -> Unit = {},
) {
    val now by rememberNow()
    val today = seoulToday(now)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProgramCover(head.program, Modifier.dearbySharedBounds("thumbnail:${head.id}"))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ProgramKind.label(head.program.kind)?.let { label ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        painterResource(programKindIcon(head.program.kind)),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            // 조직 · 프로그램 줄: 누르면 프로그램 화면(시안 설명 글). 눌러지는 줄임을 알리도록 청록 글자와 "›"를 두고 누르는 영역은 48dp다
            val host = ActivityLabels.hostLine(head.program)
            if (onOpenProgram != null) {
                Row(
                    Modifier.heightIn(min = 48.dp).clickable(
                        onClickLabel = stringResource(R.string.program_open),
                        role = Role.Button,
                        onClick = onOpenProgram,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        host,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else {
                Text(
                    host,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                head.name,
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.dearbySharedBounds("title:${head.id}").semantics { heading() },
            )
            trackPicker()
        }
        Badges(head, now)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            ActivityLabels.recruitmentText(head.recruitment, today)?.let {
                HeadLine(R.drawable.ic_meta_calendar, ActivityLabels.RECRUITMENT, it)
            }
            periodLine(head, today)?.let { HeadLine(R.drawable.ic_meta_clock, "활동", it) }
            placeLine(head)?.let { HeadLine(R.drawable.ic_group_pin, ActivityLabels.PLACE, it) }
        }
    }
}

// 구분이 바꾸는 칸은 값 대신 어떤 묶음을 골라야 보이는지 안내한다(표시 규칙)
private fun periodLine(head: ActivityHead, today: LocalDate): String? =
    if (head.periodPending.isEmpty()) {
        ActivityLabels.headPeriod(head.period, today)
    } else {
        ActivityChoices.chooseText(head.periodPending)
    }

private fun placeLine(head: ActivityHead): String? = if (head.placePending.isEmpty()) {
    ActivityLabels.placeLine(head.place)
} else {
    ActivityChoices.chooseText(head.placePending)
}

// 남은 시간 캡슐(분 단위로 바뀐다)과 모집 상태 배지. 둘 다 없으면 줄 자체를 그리지 않는다
@Composable
private fun Badges(head: ActivityHead, now: Instant) {
    val badge = ActivityLabels.statusBadge(head.status) ?: return
    // 캡슐의 글과 읽는 글은 코어가 정한다. 남은 시간이 없으면(그 분이 지났다) 캡슐을 그리지 않는다
    val line = ActivityLabels.headLine(head.status, head.recruitment, now)
    // 늘 `D-23 · 마감`(모집 예정은 `모집 시작`), 오늘이면 `오늘 · 마감`, 14일을 넘게 남았으면 날짜
    val dday = ActivityLabels.recruitmentDday(head.status, head.recruitment, now)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (line != null && dday != null) {
            Surface(shape = CircleShape, color = TealFill, contentColor = OnTealFill) {
                Text(
                    dday,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        .semantics { contentDescription = line.spoken },
                )
            }
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Text(
                badge,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

// 아이콘 + 굵은 이름 + 값 한 줄. 화면 읽기에는 `모집 11월 9일 …` 한 덩어리로 읽는다
@Composable
private fun HeadLine(icon: Int, label: String, value: String) {
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.padding(top = 3.dp).size(14.dp),
        )
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
