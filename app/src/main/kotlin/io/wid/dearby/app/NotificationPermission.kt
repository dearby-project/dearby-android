package io.wid.dearby.app

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/**
 * 알림이 필요한 동작 바로 뒤에 시스템 알림 권한을 묻는다(README "푸시"): "열리면 알림"을 걸었을 때 Android 13+이고 아직 허용하지
 * 않았고 한 번도 묻지 않았으면 묻는다. 답하면(또는 물을 일이 없으면) 푸시 토큰을 지금 상태에 맞춘다
 */
@Composable
internal fun NotificationPermissionOnAlert(graph: AppGraph) {
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { graph.syncPush() }
    LaunchedEffect(graph) {
        graph.recruitmentAlerts.alertSet.collect {
            if (graph.push.shouldAskPermission()) {
                graph.push.markPermissionAsked()
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                graph.syncPush()
            }
        }
    }
}
