package io.wid.dearby.views.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.wid.dearby.R
import io.wid.dearby.entities.notification.NotificationApi
import io.wid.dearby.entities.notification.NotificationSettings
import io.wid.dearby.features.push.PushRegistrar
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.dearbySwitchColors
import io.wid.dearby.widgets.loadstate.LoadFailureRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private sealed interface SettingsLoad {
    data object Loading : SettingsLoad

    data class Failed(val error: Throwable) : SettingsLoad

    data class Loaded(val value: NotificationSettings) : SettingsLoad
}

/**
 * 알림 설정(시안 ㉗-d · ㉗-d3, 설정의 환경설정 › 알림): 시스템 알림이 꺼져 있으면 맨 위에 "알림이 꺼져 있어요"와 켜는 단추
 * (Android 13+에서 아직 묻지 않았으면 권한을 묻고, 아니면 이 앱의 알림 설정을 연다). 아래는 종류별 푸시 켜고 끄기
 * (`GET` · `PATCH /v1/notification-settings/me`): 모집 › 새 모집 알림, 내 활동 › 선발 결과 묻기, 행사 당일 › 행사 진행 중 표시
 * (`eventInProgress`, 서버는 저장만 하고 이 기기의 진행 중 알림이 쓴다). 꺼도 알림 목록에는 남는다.
 * 스위치는 바로 바꾸고 실패하면 되돌린다. 권한이 바뀌면 [onPermissionChanged]로 푸시 토큰을 맞추고, 행사 진행 중 표시의 값은
 * 받거나 바꿀 때마다 [onEventInProgress]로 알린다
 */
@Composable
fun NotificationSettingsScreen(
    api: NotificationApi,
    push: PushRegistrar,
    onPermissionChanged: () -> Unit,
    onEventInProgress: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var load by remember { mutableStateOf<SettingsLoad>(SettingsLoad.Loading) }
    var saving by remember { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(true) }
    val saveFailed = stringResource(R.string.notification_settings_save_failed)

    fun readAllowed(): Boolean = push.notificationsAllowed()

    LifecycleResumeEffect(Unit) {
        val now = readAllowed()
        if (now != allowed) onPermissionChanged()
        allowed = now
        onPauseOrDispose {}
    }
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        allowed = readAllowed()
        onPermissionChanged()
    }

    suspend fun fetch() {
        load = SettingsLoad.Loading
        load = try {
            SettingsLoad.Loaded(api.settings().also { onEventInProgress(it.eventInProgress) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SettingsLoad.Failed(e)
        }
    }
    LaunchedEffect(Unit) { fetch() }

    fun update(
        next: NotificationSettings,
        newRecruitment: Boolean? = null,
        stage: Boolean? = null,
        eventInProgress: Boolean? = null,
    ) {
        val before = (load as? SettingsLoad.Loaded)?.value ?: return
        load = SettingsLoad.Loaded(next)
        saving = true
        scope.launch {
            try {
                val saved = api.updateSettings(newRecruitment, stage, eventInProgress)
                load = SettingsLoad.Loaded(saved)
                onEventInProgress(saved.eventInProgress)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                load = SettingsLoad.Loaded(before)
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(saveFailed)
            } finally {
                saving = false
            }
        }
    }

    SettingsPage(
        title = stringResource(R.string.notification_settings_title),
        onBack = onBack,
        modifier = modifier,
        snackbar = snackbar,
    ) {
        if (!allowed) {
            SystemOffCard(
                onTurnOn = {
                    if (push.shouldAskPermission()) {
                        push.markPermissionAsked()
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        context.startActivity(appNotificationSettings(context))
                    }
                },
            )
        }
        when (val state = load) {
            SettingsLoad.Loading -> Unit

            is SettingsLoad.Failed -> LoadFailureRow(
                error = state.error,
                generic = R.string.notification_settings_failed,
                onRetry = { scope.launch { fetch() } },
            )

            is SettingsLoad.Loaded -> {
                val value = state.value
                DearbyGroupHeader(stringResource(R.string.notification_settings_recruitment))
                DearbyGroup {
                    SwitchRow(
                        title = stringResource(R.string.notification_settings_new_recruitment),
                        note = stringResource(R.string.notification_settings_new_recruitment_note),
                        checked = value.newRecruitment,
                        enabled = !saving,
                        onChange = { update(value.copy(newRecruitment = it), newRecruitment = it) },
                    )
                }
                DearbyGroupHeader(stringResource(R.string.notification_settings_mine))
                DearbyGroup {
                    SwitchRow(
                        title = stringResource(R.string.notification_settings_stage_question),
                        note = stringResource(R.string.notification_settings_stage_question_note),
                        checked = value.stageQuestion,
                        enabled = !saving,
                        onChange = { update(value.copy(stageQuestion = it), stage = it) },
                    )
                }
                DearbyGroupHeader(stringResource(R.string.notification_settings_event_day))
                DearbyGroup {
                    SwitchRow(
                        title = stringResource(R.string.notification_settings_event_in_progress),
                        note = stringResource(
                            R.string.notification_settings_event_in_progress_note,
                        ),
                        checked = value.eventInProgress,
                        enabled = !saving,
                        onChange = {
                            update(value.copy(eventInProgress = it), eventInProgress = it)
                        },
                    )
                }
                Text(
                    stringResource(R.string.notification_settings_footnote),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                )
            }
        }
    }
}

// 시스템 알림이 꺼져 있을 때 맨 위 카드: 까닭 한 줄과 켜는 단추
@Composable
private fun SystemOffCard(onTurnOn: () -> Unit) {
    DearbyCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Outlined.NotificationsOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(R.string.notification_settings_off_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.notification_settings_off_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DearbyButton(onClick = onTurnOn) {
                Text(stringResource(R.string.notification_settings_open_system))
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    note: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge) },
        supportingContent = { Text(note, style = MaterialTheme.typography.bodySmall) },
        modifier = Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onChange,
        ),
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = dearbySwitchColors(),
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

internal fun appNotificationSettings(context: Context): Intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        )
    }
