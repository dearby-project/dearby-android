package io.wid.dearby.views.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.wid.dearby.R
import io.wid.dearby.features.calendaroverlap.CalendarPermissionMemory
import io.wid.dearby.shared.lib.openAppSettings
import io.wid.dearby.shared.ui.DearbyGroup

private enum class CalendarAccess { NotAsked, Allowed, Denied }

/**
 * 권한(시안 ㉗-e): 캘린더 접근의 지금 상태와 시스템 앱 정보 설정으로 가는 줄. 권한은 여기서 묻지 않는다(읽기만, 요청은 활동의
 * "내 캘린더와 겹치는지 보기"를 누를 때 한다). 허용하지 않은 채 아직 물은 적이 없으면 "아직 묻지 않음"의 누를 수 없는 줄이다.
 * 사용 통계 · 광고 데이터 공유와 차단한 사람은 결정과 API가 생기면 더한다
 */
@Composable
fun PermissionsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(calendarAccess(context)) }
    // 설정 앱에서 바꾸고 돌아오면 다시 읽는다
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) access = calendarAccess(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    SettingsPage(
        title = stringResource(R.string.settings_permissions),
        onBack = onBack,
        modifier = modifier,
    ) {
        DearbyGroup {
            SettingsRow(
                title = stringResource(R.string.calendar_access),
                icon = Icons.Outlined.DateRange,
                value = stringResource(
                    when (access) {
                        CalendarAccess.NotAsked -> R.string.calendar_not_asked
                        CalendarAccess.Allowed -> R.string.calendar_allowed
                        CalendarAccess.Denied -> R.string.calendar_denied
                    },
                ),
                end = if (access == CalendarAccess.NotAsked) RowEnd.None else RowEnd.External,
                clickLabel = stringResource(R.string.calendar_open_settings),
                onClick = if (access == CalendarAccess.NotAsked) {
                    null
                } else {
                    { context.openAppSettings() }
                },
            )
        }
    }
}

private fun calendarAccess(context: Context): CalendarAccess {
    val declared = runCatching {
        val packages = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packages.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packages.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        }
        info.requestedPermissions?.contains(Manifest.permission.READ_CALENDAR) == true
    }.getOrDefault(false)
    return when {
        declared &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED -> CalendarAccess.Allowed

        !declared || !CalendarPermissionMemory(context).asked -> CalendarAccess.NotAsked

        else -> CalendarAccess.Denied
    }
}
