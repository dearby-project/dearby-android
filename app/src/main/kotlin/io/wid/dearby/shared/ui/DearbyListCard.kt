package io.wid.dearby.shared.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** 행 목록을 담는 섹션 카드(시안 `sect`): 제목(15/600) 아래에 행이 이어진다. 행은 스스로 좌우 안쪽 여백(DearbySpacing.cardInset)을 가진다 */
@Composable
fun DearbyListCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    DearbyCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 18.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = DearbySpacing.cardInset).semantics {
                    heading()
                },
            )
            content()
        }
    }
}
