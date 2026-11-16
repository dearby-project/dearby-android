package io.wid.dearby.shared.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// 웹 ToggleGroup `segmented`의 값: 1px 테두리색 선의 캡슐 안 3 여백, 고른 칸 뒤의 민트 면(`segment-thumb`)
private val Inset = 3.dp

/**
 * 분할 전환(웹 ToggleGroup `segmented`): 옅은 선의 캡슐 안에서 고른 칸 뒤의 민트 면이 미끄러진다. 고른 칸은 본문색, 나머지는 보조색
 * 글자(13/600)라 색만으로 가르지 않는다(면과 글자색이 함께 바뀐다). Material 3 SegmentedButton의 칸마다 두르는 선과 체크 아이콘은 없다.
 * 웹 높이(36)가 아니라 Android 누르는 영역에 맞춘 44이고, 칸마다 탭으로 읽힌다. 움직임 줄이기가 켜져 있으면 면이 바로 옮겨 간다
 */
@Composable
fun <T> DearbySegmented(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val index = options.indexOf(selected).coerceAtLeast(0)
    val reduce = rememberReduceMotion()
    BoxWithConstraints(
        modifier.fillMaxWidth().height(44.dp)
            .border(1.dp, colors.outlineVariant, CircleShape)
            .padding(Inset),
    ) {
        val cell = maxWidth / options.size
        val target = cell * index
        val x by animateDpAsState(target, label = "segment")
        Box(
            Modifier.offset(x = if (reduce) target else x).width(cell).fillMaxHeight()
                .background(mintFill(), CircleShape),
        )
        Row(Modifier.fillMaxSize().selectableGroup()) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { onSelect(option) },
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label(option),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
