package io.wid.dearby.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// 웹 Toggle `chip`의 안 고른 선(#C4C4C7). 다크는 테두리색을 쓴다
private val ChipOutline = Color(0xFFC4C4C7)

/**
 * 고르는 칩(웹 Toggle `chip`): 바탕색 캡슐에 옅은 1dp 선, 고르면 민트 면 + 청록 2dp 선 + 굵은 민트 위 청록 글자.
 * 면 · 선 · 글자 굵기가 함께 바뀐다(색만으로 알리지 않는다). 보이는 높이는 40dp이고 누르는 영역은 48dp다
 */
@Composable
fun DearbyChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** 화면 읽기 이름이 글자와 다를 때(`3km` → `반경 3킬로미터`) */
    spoken: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val outline = if (isDearbyDark()) colors.outlineVariant else ChipOutline
    Box(modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .heightIn(min = 40.dp)
                .clip(CircleShape)
                // 안 고른 칩은 선만 있고 면을 올리지 않는다: 다크에서는 놓인 면이 비치게 투명
                .background(
                    when {
                        selected -> mintFill()
                        isDearbyDark() -> Color.Transparent
                        else -> cardFill()
                    },
                )
                .then(
                    when {
                        selected -> Modifier.border(2.dp, colors.primary, CircleShape)

                        // 라이트의 안 고른 칩은 흰 면에 그림자는 두르지 않고 옅은 선, 다크는 선만
                        else -> Modifier.border(1.dp, outline, CircleShape)
                    },
                )
                .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
                .then(
                    if (spoken != null) {
                        Modifier.semantics { contentDescription = spoken }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else null,
                color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                maxLines = 1,
            )
        }
    }
}
