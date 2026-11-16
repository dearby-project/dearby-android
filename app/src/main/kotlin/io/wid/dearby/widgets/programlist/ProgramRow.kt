package io.wid.dearby.widgets.programlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramLabels
import io.wid.dearby.entities.program.hostName
import io.wid.dearby.entities.program.ui.ProgramKindLabel
import io.wid.dearby.entities.program.ui.ProgramThumbnail
import io.wid.dearby.shared.ui.DearbyMetaLine
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyThumbnailCenter
import io.wid.dearby.shared.ui.dearbyThumbnailCenter
import java.time.LocalDate

private val ThumbnailSize = 64.dp

/**
 * 조직 화면의 프로그램 행(시안 ⑦): 왼쪽 열은 종류 라벨 → 64dp 로고, 글 열은 조직 줄(모집 중 활동이 있으면 오른쪽에 `모집 중 n` 캡슐) →
 * 프로그램 이름 → `최근 활동 2026년 10월`. 줄 전체가 하나의 버튼이고 화면 읽기에는 한 덩어리로 읽는다
 */
@Composable
fun ProgramRow(
    program: Program,
    today: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spoken = ProgramLabels.rowSpoken(program, today)
    val open = program.activityCounts?.open?.takeIf { it > 0 }
    val latest = ProgramLabels.latestActivity(program, today)
    Box(
        modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.program_open),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = DearbySpacing.cardInset, vertical = 10.dp),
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
                ProgramKindLabel(program.kind)
                ProgramThumbnail(program, ThumbnailSize, Modifier.dearbyThumbnailCenter())
            }
            Column(
                Modifier.weight(1f).alignBy { it.measuredHeight / 2 },
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        program.hostName.orEmpty(),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (open != null) OpenBadge(open)
                }
                Text(
                    program.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                latest?.let { DearbyMetaLine(R.drawable.ic_meta_calendar, it.label, it.value) }
            }
        }
    }
}

// `모집 중 n` 캡슐(민트 바탕 청록 글자)
@Composable
private fun OpenBadge(count: Int) {
    Text(
        stringResource(R.string.program_open_badge, count),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}
