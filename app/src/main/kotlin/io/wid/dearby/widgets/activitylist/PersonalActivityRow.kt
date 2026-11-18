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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.myactivity.MyActivityLabels
import io.wid.dearby.entities.myactivity.PersonalActivity
import io.wid.dearby.entities.myactivity.ui.StatusGlyph
import io.wid.dearby.entities.myactivity.ui.myActivityStatusColor
import io.wid.dearby.entities.program.ui.ProgramKindLabel
import io.wid.dearby.shared.ui.DearbyMetaLine
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyThumbnailCenter
import io.wid.dearby.shared.ui.LogoTile
import io.wid.dearby.shared.ui.dearbyThumbnailCenter

// 상태 이름이 썸네일 폭(64)보다 길면 좌우로 6씩까지만 나가고 그 위는 말줄임이다(내 활동 행과 같다)
private val StatusMaxWidth = ThumbnailSize + 12.dp

/**
 * 개인 기록 행(목록에 없는 지난 활동을 본인이 적은 기록, 계약 05 "지난 활동 추가"): 내 활동 행과 같은 모양이다. 왼쪽 열은 종류 라벨 →
 * 64dp 첫 글자 타일 → 상태 줄(기간으로 정한 `참여 중` · `대기 중` · `끝남`), 글 열은 조직 줄 → 이름 → 기간 줄 → `수료` 또는 `기록` 줄에
 * `본인이 기록함` → (반려됐으면) 반려 줄. 줄 전체가 하나의 버튼이고 누르면 고치기 시트가 열린다([onClick]).
 * 이미 좌우 여백이 있는 목록(내 프로필 탭)은 [horizontalPadding]을 0으로 준다
 */
@Composable
fun PersonalActivityRow(
    item: PersonalActivity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = DearbySpacing.gutter,
) {
    val record = item.personal
    val status = MyActivityLabels.personalStatus(item)
    val spoken = MyActivityLabels.personalSpoken(item)
    val organization = record.organizationLabel.orEmpty()
    Box(
        modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.past_record_edit_label),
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
                Modifier.widthIn(min = ThumbnailSize, max = ThumbnailSize * 2)
                    .alignBy(DearbyThumbnailCenter),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ProgramKindLabel(record.kind)
                LogoTile(
                    logoUrls = emptyList(),
                    tint = null,
                    initial = organization.take(1).ifEmpty { record.name.take(1) },
                    size = ThumbnailSize,
                    modifier = Modifier.dearbyThumbnailCenter(),
                )
                if (status != null) {
                    Row(
                        Modifier.width(ThumbnailSize)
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
                            // 큰 글자에서는 두 줄로 접는다("승인 대기" → "승인 / 대기")
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Column(
                Modifier.weight(1f).alignBy { it.measuredHeight / 2 },
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (organization.isNotEmpty()) {
                    Text(
                        organization,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    record.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                DearbyMetaLine(
                    R.drawable.ic_meta_calendar,
                    stringResource(R.string.past_record_period),
                    MyActivityLabels.personalPeriod(record),
                )
                DearbyMetaLine(
                    R.drawable.ic_meta_seal,
                    if (record.completed) MyActivityLabels.COMPLETION else MyActivityLabels.RECORD,
                    MyActivityLabels.SELF_RECORDED,
                )
                if (record.rejected) {
                    DearbyMetaLine(
                        R.drawable.ic_meta_seal,
                        stringResource(R.string.past_record_rejected),
                        record.reason.orEmpty(),
                        wrap = true,
                    )
                }
            }
        }
    }
}
