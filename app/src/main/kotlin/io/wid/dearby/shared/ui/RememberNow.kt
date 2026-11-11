package io.wid.dearby.shared.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.time.Instant

/** 지금 시각. 화면에 남은 시간이 보이는 동안 [intervalMillis]마다 갱신한다(분 단위로 바뀌는 글을 따라가도록 30초) */
@Composable
fun rememberNow(intervalMillis: Long = 30_000): State<Instant> = produceState(Instant.now()) {
    while (true) {
        delay(intervalMillis)
        value = Instant.now()
    }
}
