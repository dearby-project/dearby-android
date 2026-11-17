package io.wid.dearby.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** [DearbyViewToggle]의 한 단추. [label]은 화면 읽기가 읽는 이름("격자로 보기")이라 꼭 적는다 */
data class DearbyViewOption<K>(val key: K, val icon: ImageVector, val label: String)

/**
 * 보기 전환(계약 DECISIONS 2026-11-18): 내용은 같고 보여 주는 모양만 바뀌는 전환(시간표 전체의 격자 · 목록, 일정의 달력 · 목록)에 쓰는
 * 작은 아이콘 단추 줄이다. 제목 줄 오른쪽에 둔다. 단추마다 48dp 누르는 자리이고 기본 리플이며, 고른 것은 민트 원 위의 청록 아이콘으로
 * 강조한다(색만으로 알리지 않게 면이 함께 바뀌고, 화면 읽기에는 선택됨으로 읽힌다). 내용이 바뀌는 전환(내 일정 · 전체 등)은 [DearbySegmented]를 쓴다
 */
@Composable
fun <K> DearbyViewToggle(
    options: List<DearbyViewOption<K>>,
    selected: K,
    onSelect: (K) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.selectableGroup()) {
        options.forEach { option ->
            val isSelected = option.key == selected
            Box(
                Modifier.size(48.dp).clip(CircleShape).selectable(
                    selected = isSelected,
                    role = Role.RadioButton,
                    onClick = { onSelect(option.key) },
                ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(36.dp).background(
                        if (isSelected) mintFill() else Color.Transparent,
                        CircleShape,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        option.icon,
                        contentDescription = option.label,
                        modifier = Modifier.size(20.dp),
                        tint = if (isSelected) colors.primary else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
