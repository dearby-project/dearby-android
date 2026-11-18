package io.wid.dearby.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// 아이콘 + 굵은 이름 + 값 한 줄(시안 `meta`). 이름이 없으면 값만 둔다. 값은 [wrap]이면 여러 줄로 이어지고 아니면 한 줄 말줄임이다.
// [emphasized]는 값을 청록 굵은 글자로 쓴다(내 활동 행의 D-day, 시안 `dday`). [trailing]은 값 뒤에 붙는 청록 굵은 글자다
// (내 활동 행의 D-day, 웹 MetaLine의 dday). [leading]은 이름 앞에 오는 청록 굵은 남은 날 글(`D-8 · 마감`)이다. 값이 비면 이름 뒤에 바로 온다
@Composable
fun DearbyMetaLine(
    icon: Int,
    label: String?,
    value: String,
    wrap: Boolean = false,
    emphasized: Boolean = false,
    trailing: String? = null,
    leading: String? = null,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.padding(top = 3.dp).size(13.dp),
            tint = MaterialTheme.colorScheme.onSurface,
        )
        if (leading != null) {
            // 남은 날 `D-3 · 모집 시작`(2026-11-18 결정): 값보다 앞에 청록 굵은 글자
            Text(
                leading,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = if (wrap) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (label != null) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
        if (value.isNotEmpty()) {
            Text(
                value,
                // 뒷글이 있으면 값은 제 폭만 차지하고 뒷글이 바로 뒤따른다
                modifier = Modifier.weight(1f, fill = trailing == null),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (emphasized) FontWeight.Bold else null,
                color = if (emphasized) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = if (wrap) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
}
