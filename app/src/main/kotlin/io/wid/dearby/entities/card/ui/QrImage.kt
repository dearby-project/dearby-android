package io.wid.dearby.entities.card.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.entities.card.ExchangeQr
import kotlin.math.ceil
import kotlin.math.floor

/**
 * [text]를 담은 QR. 찍는 쪽이 읽을 수 있게 화면 모드와 관계없이 흰 바탕에 검은 칸이고 둘레에 흰 여백(조용한 영역)을 둔다.
 * 칸은 화소 경계에 맞춰 그려 틈이 생기지 않는다. [description]은 화면 읽기 이름이다
 */
@Composable
fun QrImage(text: String, description: String, modifier: Modifier = Modifier) {
    val modules = remember(text) { ExchangeQr.modules(text) }
    Canvas(
        modifier
            .aspectRatio(1f)
            .background(Color.White, MaterialTheme.shapes.small)
            .padding(12.dp)
            .fillMaxSize()
            .semantics { contentDescription = description },
    ) {
        val qr = modules ?: return@Canvas
        val cell = size.minDimension / qr.size
        for (y in 0 until qr.size) {
            for (x in 0 until qr.size) {
                if (!qr.isDark(x, y)) continue
                val left = floor(x * cell)
                val top = floor(y * cell)
                drawRect(
                    Color.Black,
                    topLeft = Offset(left, top),
                    size = Size(ceil((x + 1) * cell) - left, ceil((y + 1) * cell) - top),
                )
            }
        }
    }
}
