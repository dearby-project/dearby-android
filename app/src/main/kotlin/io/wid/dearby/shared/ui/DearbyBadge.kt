package io.wid.dearby.shared.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** 배지 종류(웹 Badge `variant`): 청록 채움(남은 날) · 민트 면(내 트랙 · 활동) · 선만(민트 면 위) · 빨강 10% 면(취소, 웹 `destructive`) */
enum class DearbyBadgeKind { Teal, Mint, Outline, Destructive }

/**
 * 작은 캡슐 배지(웹 Badge `sm`, 12/700). 활동 머리의 남은 시간 캡슐과 같은 색이다. [spoken]이 있으면 화면 읽기는 그 글을 읽는다
 * (`D-3` → `3일 남음`)
 */
@Composable
fun DearbyBadge(
    text: String,
    modifier: Modifier = Modifier,
    kind: DearbyBadgeKind = DearbyBadgeKind.Teal,
    spoken: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val (fill, content) = when (kind) {
        DearbyBadgeKind.Teal -> TealFill to OnTealFill
        DearbyBadgeKind.Mint -> colors.primaryContainer to colors.onPrimaryContainer
        DearbyBadgeKind.Outline -> Color.Transparent to colors.onPrimaryContainer
        DearbyBadgeKind.Destructive -> colors.errorContainer to colors.error
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = fill,
        contentColor = content,
        border = if (kind == DearbyBadgeKind.Outline) BorderStroke(1.dp, colors.primary) else null,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                .then(
                    if (spoken !=
                        null
                    ) {
                        Modifier.semantics { contentDescription = spoken }
                    } else {
                        Modifier
                    },
                ),
        )
    }
}
