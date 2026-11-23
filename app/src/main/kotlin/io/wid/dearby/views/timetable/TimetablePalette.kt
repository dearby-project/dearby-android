package io.wid.dearby.views.timetable

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.entities.timetable.TimetableItem
import io.wid.dearby.shared.ui.isDearbyDark
import io.wid.dearby.shared.ui.mintFill

/** 트랙 알약의 면과 글(1세대 시간표 · 웹 · iOS와 같은 값). 다크 면은 20% 불투명 */
internal class TrackTint(val fill: Color, val content: Color)

private class TrackSwatch(val light: Long, val lightText: Long, val dark: Long, val darkText: Long)

// 청록 · 남색 · 주황 · 분홍 · 연두 · 보라(열 순서, 일곱째부터 되풀이)
private val Swatches = listOf(
    TrackSwatch(0xFFCCFBF1, 0xFF134E4A, 0xFF2DD4BF, 0xFFCCFBF1),
    TrackSwatch(0xFFE0E7FF, 0xFF312E81, 0xFF818CF8, 0xFFE0E7FF),
    TrackSwatch(0xFFFFEDD5, 0xFF7C2D12, 0xFFFB923C, 0xFFFFEDD5),
    TrackSwatch(0xFFFCE7F3, 0xFF831843, 0xFFF472B6, 0xFFFCE7F3),
    TrackSwatch(0xFFECFCCB, 0xFF365314, 0xFFA3E635, 0xFFECFCCB),
    TrackSwatch(0xFFF3E8FF, 0xFF581C87, 0xFFC084FC, 0xFFF3E8FF),
)

@Composable
internal fun trackTint(index: Int): TrackTint {
    val swatch = Swatches[index.mod(Swatches.size)]
    return if (isDearbyDark()) {
        TrackTint(Color(swatch.dark).copy(alpha = 0.2f), Color(swatch.darkText))
    } else {
        TrackTint(Color(swatch.light), Color(swatch.lightText))
    }
}

/** 트랙 없는 공통 항목(키노트 등)의 알약 색: 민트 */
@Composable
internal fun commonTint(): TrackTint =
    TrackTint(mintFill(), MaterialTheme.colorScheme.onPrimaryContainer)

/** 항목이 붙은 첫 트랙의 열 순서. 붙은 트랙이 열에 없으면 null */
internal fun trackIndexOf(item: TimetableItem, columns: List<TrackColumn>): Int? =
    columns.indexOfFirst { it.id in item.trackIds }.takeIf { it >= 0 }

/** 작은 트랙 알약(완전히 둥근). 글에 트랙 이름이 늘 들어가므로 색만으로 구분하지 않는다 */
@Composable
internal fun TrackPill(text: String, tint: TrackTint, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = androidx.compose.foundation.shape.CircleShape,
        color = tint.fill,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
