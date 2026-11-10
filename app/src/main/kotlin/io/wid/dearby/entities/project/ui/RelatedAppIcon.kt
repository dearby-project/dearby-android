package io.wid.dearby.entities.project.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import io.wid.dearby.entities.project.ProjectLabels
import io.wid.dearby.entities.project.RelatedApp
import io.wid.dearby.entities.project.displayName
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill

/**
 * 관련 앱의 아이콘(시안 ㉙-u0). 서버가 준 원격 그림(App Store 아이콘이나 올린 아이콘)이 있으면 그것을, 없거나 받는 동안 · 받지 못했을 때는
 * 이름 첫 글자를 청록 모서리 둥근 사각에 담는다. 서버 값이지만 `https`가 아니면 불러오지 않는다. 그림은 꾸밈이라 화면 읽기는 건너뛴다
 */
@Composable
fun RelatedAppIcon(app: RelatedApp, size: Dp, modifier: Modifier = Modifier) {
    val url = app.iconUrl?.takeIf { it.startsWith("https://") }
    val initial = ProjectLabels.initial(app.displayName())
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.27f))
            .clearAndSetSemantics {},
    ) {
        if (url == null) {
            Initial(initial, size)
        } else {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = { Initial(initial, size) },
                error = { Initial(initial, size) },
            )
        }
    }
}

@Composable
private fun Initial(text: String, size: Dp) {
    Box(Modifier.fillMaxSize().background(TealFill), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = if (size >= 34.dp) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.labelMedium
            },
            color = OnTealFill,
        )
    }
}
