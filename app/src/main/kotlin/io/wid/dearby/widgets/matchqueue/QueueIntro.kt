package io.wid.dearby.widgets.matchqueue

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.matchqueue.QueueProgram
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyButtonSize
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.rememberReduceMotion

private val Tilt = listOf(0f, -2f, 2f, -1.5f, 1.5f, -2f, 2f)
private const val RISE_MILLIS = 200
private const val STAGGER_TOTAL_MILLIS = 100

/**
 * 맞춤 대기열 진입 화면(시안 ㉒-0): 오늘의 카드가 아래에서 올라와 겹쳐 쌓인다. 아래 카드부터 차례로, 위로 갈수록 14dp씩 올라가고
 * 4.5%씩 작아지며 번갈아 기운다. 전체가 0.3초 안이고, 동작 줄이기면 바로 끝 모습이다. [programs]는 위에 놓일 카드부터
 */
@Composable
fun QueueIntro(programs: List<QueueProgram>, onStart: () -> Unit, modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    Box(
        modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to MaterialTheme.colorScheme.background,
                0.4f to MaterialTheme.colorScheme.background,
                1f to MaterialTheme.colorScheme.primaryContainer,
            ),
        ),
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(
                rememberScrollState(),
            ).padding(horizontal = 24.dp).padding(bottom = 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(34.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.width(220.dp).height(300.dp)) {
                programs.forEachIndexed { n, program ->
                    IntroCard(program, n, programs.size, reduce)
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    stringResource(R.string.queue_intro_title, programs.size),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(R.string.queue_intro_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        // 진입 화면을 열면 처음 초점은 "첫 카드 보기"
        val startFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { startFocus.requestFocus() }
        DearbyButton(
            onClick = onStart,
            size = DearbyButtonSize.Large,
            modifier = Modifier.focusRequester(startFocus).align(
                Alignment.BottomCenter,
            ).fillMaxWidth().padding(horizontal = DearbySpacing.gutter, vertical = 16.dp),
        ) {
            Text(stringResource(R.string.queue_intro_start))
        }
    }
}

// 더미 속 카드 한 장: 위에서 n번째(0이 맨 위). 아래 카드부터 올라오도록 지연을 준다
@Composable
private fun BoxScope.IntroCard(program: QueueProgram, n: Int, count: Int, reduce: Boolean) {
    val rise = remember(program.id) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(program.id) {
        if (reduce) return@LaunchedEffect
        val delay = (count - 1 - n) * STAGGER_TOTAL_MILLIS / maxOf(count - 1, 1)
        rise.animateTo(1f, tween(RISE_MILLIS, delayMillis = delay))
    }
    val shape = MaterialTheme.shapes.large
    val logoShape = MaterialTheme.shapes.small
    val logoTile = MaterialTheme.colorScheme.background
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .width(220.dp)
            .height(260.dp)
            .graphicsLayer {
                val scale = 1f - n * 0.045f
                scaleX = scale
                scaleY = scale
                rotationZ = Tilt[n % Tilt.size]
                translationY = (-14.dp.toPx() * n) + (1f - rise.value) * 80.dp.toPx()
                alpha = rise.value
            }
            .shadow(8.dp, shape)
            .clip(shape)
            .background(Color(program.color ?: 0xFF007F80)),
        contentAlignment = Alignment.Center,
    ) {
        if (program.cover != null) {
            Image(
                painterResource(program.cover),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (program.logo != null) {
            Image(
                painterResource(program.logo),
                contentDescription = null,
                modifier = Modifier.size(
                    64.dp,
                ).clip(logoShape).background(logoTile).padding(10.dp),
            )
        }
    }
}
