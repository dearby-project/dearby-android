package io.wid.dearby.shared.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// 웹 토스트(sonner.tsx): 그림자 · 반투명 없이 불투명한 어두운 캡슐(라이트 #111113, 다크는 떠 있는 면 #1F2325)에 얇은 테두리. 행동 글자는 밝은 청록
private val ToastLight = Color(0xFF111113)
private val ToastDark = Color(0xFF1F2325)
private val ToastBorder = Color.White.copy(alpha = 0.15f)
private val ToastAction = Color(0xFF5FD4D2)

/**
 * 앱 안 알림(Snackbar)의 겉모양을 웹 토스트에 맞춘 SnackbarHost: 캡슐, 흰 13/600 글자, 행동은 밝은 청록 굵은 글자.
 * Material 3 Snackbar는 그림자(6dp)를 고정으로 그려 쓰지 않고 같은 모양을 평평한 면으로 직접 그린다. 뜨고 사라지는 동작 · 대기열 ·
 * 화면 읽기 알림은 SnackbarHost 그대로다. 화면은 SnackbarHost 대신 이것을 쓴다
 */
@Composable
fun DearbySnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val dark = isDearbyDark()
    SnackbarHost(hostState, modifier) { data ->
        val actionLabel = data.visuals.actionLabel
        Surface(
            modifier = Modifier.padding(12.dp),
            shape = CircleShape,
            color = if (dark) ToastDark else ToastLight,
            contentColor = Color.White,
            border = BorderStroke(1.dp, ToastBorder),
        ) {
            Row(
                Modifier.padding(start = 20.dp, end = if (actionLabel != null) 8.dp else 20.dp)
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    data.visuals.message,
                    modifier = Modifier.weight(1f, fill = false).padding(vertical = 12.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
                if (actionLabel != null) {
                    TextButton(
                        onClick = data::performAction,
                        colors = ButtonDefaults.textButtonColors(contentColor = ToastAction),
                    ) {
                        Text(
                            actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
