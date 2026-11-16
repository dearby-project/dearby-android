package io.wid.dearby.views.cards

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.wid.dearby.R
import io.wid.dearby.features.cardexchange.QrScanner
import io.wid.dearby.shared.lib.openAppSettings
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyEmptyState

/**
 * 찍기: 카메라로 상대의 QR을 읽으면 고르거나 확인하는 단계 없이 바로 그 사람의 명함을 받는다(내 명함은 건네지지 않는다).
 * 카메라 권한은 여기에 처음 들어올 때 한 번 묻는다. 거절했으면 까닭과 함께 다시 묻기(시스템이 더는 묻지 않으면 앱 설정 열기)를 보인다.
 * [scanning]이 false면 카메라를 놓는다(탭이 가려졌거나 받는 요청이 가는 중). 카메라 아래 글은 받는 중이면 "명함을 받고 있어요",
 * 받지 못했으면 그 까닭([failure]), 아니면 안내다
 */
@Composable
internal fun ScanPanel(
    scanning: Boolean,
    receiving: Boolean,
    failure: ExchangeFailure?,
    onScanned: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    fun allowed() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(allowed()) }
    var asked by rememberSaveable { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        granted = it
        asked = true
    }
    LaunchedEffect(Unit) {
        if (!granted && !asked) launcher.launch(Manifest.permission.CAMERA)
    }
    // 설정 앱에서 허용하고 돌아오면 다시 읽는다
    LifecycleResumeEffect(Unit) {
        granted = allowed()
        onPauseOrDispose {}
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DearbyCard(Modifier.fillMaxWidth()) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    granted && unavailable -> DearbyEmptyState(
                        icon = Icons.Outlined.NoPhotography,
                        title = stringResource(R.string.scan_unavailable),
                        actionLabel = stringResource(R.string.retry),
                        onAction = { unavailable = false },
                    )

                    granted && receiving -> CircularProgressIndicator()

                    granted && scanning -> {
                        val description = stringResource(R.string.scan_camera_description)
                        QrScanner(
                            onScanned = onScanned,
                            onUnavailable = { unavailable = true },
                            modifier = Modifier.fillMaxSize()
                                .semantics { contentDescription = description },
                        )
                    }

                    granted || !asked -> CircularProgressIndicator()

                    else -> {
                        // 한 번 거절한 뒤에는 다시 물을 수 있고, "다시 묻지 않음"이면 설정에서만 바꿀 수 있다
                        val canAskAgain = activity != null &&
                            ActivityCompat.shouldShowRequestPermissionRationale(
                                activity,
                                Manifest.permission.CAMERA,
                            )
                        DearbyEmptyState(
                            icon = Icons.Outlined.PhotoCamera,
                            title = stringResource(R.string.scan_permission_title),
                            description = stringResource(
                                if (canAskAgain) {
                                    R.string.scan_permission_ask
                                } else {
                                    R.string.scan_permission_message
                                },
                            ),
                            actionLabel = stringResource(
                                if (canAskAgain) {
                                    R.string.scan_permission_allow
                                } else {
                                    R.string.scan_permission_settings
                                },
                            ),
                            onAction = {
                                if (canAskAgain) {
                                    launcher.launch(Manifest.permission.CAMERA)
                                } else {
                                    context.openAppSettings()
                                }
                            },
                        )
                    }
                }
            }
        }
        // 거절했을 때는 카드 안의 안내가 같은 말을 한다
        if (granted) {
            Text(
                stringResource(
                    when {
                        receiving -> R.string.scan_receiving
                        failure != null -> failure.message()
                        else -> R.string.scan_intro
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = if (failure != null && !receiving) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** 받지 못한 까닭의 글(iOS와 같은 글자) */
internal fun ExchangeFailure.message(): Int = when (this) {
    ExchangeFailure.InvalidCode -> R.string.exchange_invalid
    ExchangeFailure.Self -> R.string.exchange_self
    ExchangeFailure.NoProfile -> R.string.exchange_no_profile
    ExchangeFailure.Blocked -> R.string.exchange_blocked
    ExchangeFailure.RateLimited -> R.string.exchange_rate_limited
    ExchangeFailure.Network -> R.string.failure_network
    ExchangeFailure.Generic -> R.string.exchange_failed
}
