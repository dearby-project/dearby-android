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
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.wid.dearby.R
import io.wid.dearby.entities.card.Card
import io.wid.dearby.features.cardexchange.QrScanner
import io.wid.dearby.shared.lib.openAppSettings
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyValueRow
import io.wid.dearby.shared.ui.dearbySheetOutline

/**
 * 찍기: 카메라로 상대의 QR을 읽는다. 카메라 권한은 여기에 처음 들어올 때 한 번 묻는다. 거절했으면 까닭과 함께 다시 묻기
 * (시스템이 더는 묻지 않으면 앱 설정 열기)를 보이고, 내 QR을 보여 주는 길이 있다는 것을 알린다.
 * [scanning]이 false면 카메라를 놓는다(탭이 가려졌거나 교환 시트가 떠 있다)
 */
@Composable
internal fun ScanPanel(
    scanning: Boolean,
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
                stringResource(R.string.scan_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * QR을 읽은 뒤의 교환 시트(계약 "찍은 사람에게도 건넬 명함이 골라진 채로 나오고, 교환 한 번으로 끝납니다"):
 * 건넬 명함 한 줄(눌러서 바꾸기)과 "교환". 교환하는 동안은 내려가지 않는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExchangeSheet(
    card: Card?,
    busy: Boolean,
    failure: ExchangeFailure?,
    onPickCard: () -> Unit,
    onExchange: () -> Unit,
    onDismiss: () -> Unit,
) {
    val busyNow by rememberUpdatedState(busy)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !(it == SheetValue.Hidden && busyNow) },
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = dearbySheetOutline(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(
                start = DearbySpacing.gutter,
                end = DearbySpacing.gutter,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.exchange_title),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(R.string.exchange_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DearbyGroup {
                DearbyValueRow(
                    label = stringResource(R.string.cards_pick_title),
                    value = card?.name.orEmpty(),
                    onClick = onPickCard,
                    enabled = card != null && !busy,
                )
            }
            if (failure != null) {
                Text(
                    stringResource(
                        when (failure) {
                            ExchangeFailure.InvalidCode -> R.string.exchange_invalid
                            ExchangeFailure.Self -> R.string.exchange_self
                            ExchangeFailure.RateLimited -> R.string.exchange_rate_limited
                            ExchangeFailure.Network -> R.string.failure_network
                            ExchangeFailure.Generic -> R.string.exchange_failed
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DearbyButton(
                    onClick = onExchange,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.exchange_submit))
                }
                TextButton(
                    onClick = onDismiss,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}
