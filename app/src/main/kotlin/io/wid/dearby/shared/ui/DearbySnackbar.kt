package io.wid.dearby.shared.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// 웹 토스트(sonner.tsx): 라이트는 검정 85% 캡슐, 다크는 떠 있는 면 #1F2325에 흰색 15% 선(바탕색이면 카드 위에서 구멍처럼 어둡다). 행동 글자는 밝은 청록
private val ToastLight = Color.Black.copy(alpha = 0.85f)
private val ToastDark = Color(0xFF1F2325)
private val ToastDarkBorder = Color.White.copy(alpha = 0.15f)
private val ToastAction = Color(0xFF5FD4D2)

/**
 * 앱 안 알림(Snackbar)의 겉모양을 웹 토스트에 맞춘 SnackbarHost: 캡슐, 흰 13/600 글자, 행동은 밝은 청록 굵은 글자.
 * 뜨고 사라지는 동작 · 대기열 · 화면 읽기 알림은 Material 3 Snackbar 그대로다. 화면은 SnackbarHost 대신 이것을 쓴다
 */
@Composable
fun DearbySnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val dark = isDearbyDark()
    SnackbarHost(hostState, modifier) { data ->
        val actionLabel = data.visuals.actionLabel
        Snackbar(
            modifier = Modifier.padding(12.dp).then(
                if (dark) Modifier.border(1.dp, ToastDarkBorder, CircleShape) else Modifier,
            ),
            action = actionLabel?.let { label ->
                {
                    TextButton(
                        onClick = data::performAction,
                        colors = ButtonDefaults.textButtonColors(contentColor = ToastAction),
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
            shape = CircleShape,
            containerColor = if (dark) ToastDark else ToastLight,
            contentColor = Color.White,
        ) {
            Text(data.visuals.message, style = MaterialTheme.typography.labelLarge)
        }
    }
}
