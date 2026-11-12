package io.wid.dearby.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.shared.lib.dayText
import io.wid.dearby.shared.lib.weekdayText
import java.time.LocalDate

// 날짜 소제목(시안 `dh`): `11월 9일` 17/600 뒤에 `월요일` 13 보조색. 화면 읽기에는 한 덩어리 제목이다
@Composable
fun DearbyDayHeader(day: LocalDate, today: LocalDate) {
    val spoken = "${day.dayText(today)} ${day.weekdayText()}"
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 2.dp)
            .semantics(mergeDescendants = true) {
                heading()
                contentDescription = spoken
            },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(day.dayText(today), style = MaterialTheme.typography.titleLarge)
        Text(
            day.weekdayText(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
