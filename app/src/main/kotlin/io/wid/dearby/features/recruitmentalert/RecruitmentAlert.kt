package io.wid.dearby.features.recruitmentalert

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.DiscoverApi
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbyTile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/** "열리면 알림"을 걸거나 푼 결과 */
enum class AlertOutcome {
    Changed,

    /** 로그인하지 않았다(시트를 닫았거나 쓸 수 있는 제공자가 없다). 알리지 않는다 */
    NotSignedIn,

    /** 그 사이 모집이 시작됐거나 닫혔다(409 `RECRUITMENT_NOT_UPCOMING`) */
    NotUpcoming,
    Failed,
}

/**
 * "열리면 알림"(계약 "열리면 알림"): 모집 예정인 활동에 걸어 두면 모집이 시작될 때 알림을 한 번 받는다. 다시 누르면 푼다.
 * 로그인해야 누를 수 있어 로그아웃 상태면 로그인 시트를 먼저 올리고, 로그인하면 이어서 건다
 */
class RecruitmentAlertController(
    private val api: DiscoverApi,
    private val requireSignIn: suspend () -> Boolean,
) {
    private val _alertSet = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /**
     * 알림을 걸었다(푼 것은 아님). 앱이 이 때 처음으로 시스템 알림 권한을 묻는다(알림이 필요한 동작 바로 뒤에 묻는다, README "푸시")
     */
    val alertSet: SharedFlow<Unit> = _alertSet.asSharedFlow()

    suspend fun set(activityId: String, on: Boolean): AlertOutcome {
        if (!requireSignIn()) return AlertOutcome.NotSignedIn
        return try {
            api.setAlert(activityId, on)
            if (on) _alertSet.tryEmit(Unit)
            AlertOutcome.Changed
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (e.code ==
                "RECRUITMENT_NOT_UPCOMING"
            ) {
                AlertOutcome.NotUpcoming
            } else {
                AlertOutcome.Failed
            }
        } catch (_: Exception) {
            AlertOutcome.Failed
        }
    }

    /** 내가 걸었는지. 묻지 못했으면 null */
    suspend fun alerted(activityId: String): Boolean? = try {
        api.alerted(activityId)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** 화면이 알릴 말(바뀌었거나 로그인하지 않았으면 없다) */
fun AlertOutcome.messageRes(): Int? = when (this) {
    AlertOutcome.Changed, AlertOutcome.NotSignedIn -> null
    AlertOutcome.NotUpcoming -> R.string.alert_not_upcoming
    AlertOutcome.Failed -> R.string.alert_failed
}

/**
 * "열리면 알림" 단추(작은 캡슐): 걸지 않았으면 바탕색 면에 `열리면 알림`, 걸었으면 민트 면에 `알림 받는 중`.
 * 면 색 · 아이콘 · 글이 함께 바뀐다(색만으로 알리지 않는다)
 */
@Composable
fun RecruitmentAlertButton(
    alerted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    DearbyMintButton(onClick = onClick, modifier = modifier, enabled = enabled, mint = alerted) {
        Icon(
            if (alerted) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationsNone,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(stringResource(if (alerted) R.string.alert_on else R.string.alert_off))
    }
}

/**
 * 활동 상세의 "열리면 알림" 타일: 담기 타일과 같은 부품([DearbyTile])이라 같은 크기 · 모양이고, 걸려 있으면 담은 상태와 같은
 * 민트 면에 `알림 받는 중`이다. 로그인했으면 내가 걸었는지 물어 그 상태로 시작하고, 누르면 걸거나 푼다. 바뀌면 [onChanged]로 알려
 * 발견 목록의 같은 줄도 맞춘다. 실패는 [showMessage]로 알린다
 */
@Composable
fun RecruitmentAlertTile(
    activityId: String,
    signedIn: Boolean,
    controller: RecruitmentAlertController,
    onChanged: (Boolean) -> Unit,
    showMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var alerted by remember(activityId) { mutableStateOf(false) }
    var busy by remember(activityId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(activityId, signedIn) {
        alerted = signedIn && controller.alerted(activityId) == true
    }
    DearbyTile(
        icon = if (alerted) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationsNone,
        label = stringResource(if (alerted) R.string.alert_on else R.string.alert_off),
        on = alerted,
        onClick = {
            busy = true
            scope.launch {
                try {
                    val next = !alerted
                    val outcome = controller.set(activityId, next)
                    if (outcome == AlertOutcome.Changed) {
                        alerted = next
                        onChanged(next)
                    }
                    outcome.messageRes()?.let { showMessage(context.getString(it)) }
                } finally {
                    busy = false
                }
            }
        },
        modifier = modifier,
        enabled = !busy,
        clickLabel = stringResource(if (alerted) R.string.alert_cancel else R.string.alert_set),
    )
}
