package io.wid.dearby.widgets.notificationbell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R

/** 알림 단추: 종 아이콘에 안 읽은 수 배지(Material Badge, 100개부터 99+). 앱 막대의 유리 알약 안에 놓는다 */
@Composable
fun NotificationBell(unread: Int, onClick: () -> Unit) {
    val label = if (unread > 0) {
        stringResource(R.string.notifications_bell_unread, unread)
    } else {
        stringResource(R.string.notifications_title)
    }
    // 안 읽은 수 배지는 IconButton 밖에 둔다: IconButton이 안쪽을 원으로 잘라 큰 글자에서 커진 배지가 잘렸다
    Box(contentAlignment = Alignment.TopEnd) {
        IconButton(onClick = onClick) {
            Icon(Icons.Outlined.Notifications, contentDescription = label)
        }
        if (unread > 0) {
            Badge(Modifier.padding(top = 2.dp).offset(x = 2.dp).clearAndSetSemantics {}) {
                Text(if (unread > 99) "99+" else unread.toString())
            }
        }
    }
}
