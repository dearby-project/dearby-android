package io.wid.dearby.widgets.notificationbell

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.wid.dearby.R

/** 알림 단추: 종 아이콘에 안 읽은 수 배지(Material BadgedBox, 100개부터 99+). 앱 막대의 유리 알약 안에 놓는다 */
@Composable
fun NotificationBell(unread: Int, onClick: () -> Unit) {
    val label = if (unread > 0) {
        stringResource(R.string.notifications_bell_unread, unread)
    } else {
        stringResource(R.string.notifications_title)
    }
    IconButton(onClick = onClick) {
        BadgedBox(
            badge = {
                if (unread > 0) {
                    Badge { Text(if (unread > 99) "99+" else unread.toString()) }
                }
            },
        ) {
            Icon(Icons.Outlined.Notifications, contentDescription = label)
        }
    }
}
