package io.wid.dearby.entities.program.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import io.wid.dearby.entities.program.ProgramKind

/** 종류 라벨: 아이콘과 이름을 작게(시안 `kd`, 11 보조색). 모르는 종류는 라벨을 그리지 않는다 */
@Composable
fun ProgramKindLabel(kind: String, modifier: Modifier = Modifier) {
    val label = ProgramKind.label(kind) ?: return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(
            painterResource(programKindIcon(kind)),
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
