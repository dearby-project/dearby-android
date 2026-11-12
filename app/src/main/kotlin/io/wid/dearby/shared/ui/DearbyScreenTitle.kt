package io.wid.dearby.shared.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow

// 화면 제목 26/700(headlineLarge). 작은 TopAppBar는 제목을 titleLarge(17/600)로 그리므로 모든 화면이 이것을 title에 넣는다
@Composable
fun DearbyScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
