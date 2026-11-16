package io.wid.dearby.shared.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * 타일 버튼(웹 Button · Toggle `tile`): 아이콘 위 · 글 아래, 높이 66 이상 · 모서리 16 · 그림자(다크는 0.5dp 선).
 * 켜진 상태([on])는 민트 면에 민트 위 청록 글자다(담았어요 · 알림 받는 중). 아이콘은 늘 청록이다.
 * 활동 상세의 행동 줄에 나란히 놓는다: 폭은 부르는 쪽이 정하고(`weight`), 글이 길거나 큰 글자면 두 줄까지 늘며 높이가 따라 자란다.
 * [enabled]가 false면 흐리게 막는다. [clickLabel]은 화면 읽기가 읽는 동작 이름이다
 */
@Composable
fun DearbyTile(
    icon: ImageVector,
    label: String,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    clickLabel: String? = null,
) {
    val shape = MaterialTheme.shapes.medium
    val colors = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.38f
    val fill = if (on) mintFill() else colors.background
    Surface(
        modifier = modifier.heightIn(min = 66.dp).dearbyControlShadow(isDearbyDark(), shape, fill),
        shape = shape,
        color = fill,
        contentColor = (if (on) colors.onPrimaryContainer else colors.onSurface)
            .copy(alpha = alpha),
        border = dearbyHairline(),
    ) {
        Column(
            Modifier.fillMaxSize()
                .clickable(
                    enabled = enabled,
                    onClickLabel = clickLabel,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = colors.primary.copy(alpha = alpha),
            )
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
