package io.wid.dearby.shared.ui

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.view.View
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.wid.dearby.BuildConfig
import io.wid.dearby.R
import io.wid.dearby.shared.lib.PlaceMapTarget
import io.wid.dearby.shared.lib.openInMapApp
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File

/**
 * 장소의 지도(읽기 전용): 핀 하나와 "지도 앱에서 열기". 지도를 누르거나 단추를 누르면 깔린 지도 앱 가운데 고르는 창이 뜬다.
 * 지도 그림은 키가 필요 없는 OpenStreetMap 타일(osmdroid)이고 출처는 오른쪽 아래에 늘 그린다.
 * 지도 그림은 장식이라 보조 기술에서는 숨기고, 이름은 "지도 앱에서 열기" 단추가 가진다
 */
@Composable
fun PlaceMapBlock(target: PlaceMapTarget, modifier: Modifier = Modifier, height: Dp = 160.dp) {
    val context = LocalContext.current
    val chooserTitle = stringResource(R.string.place_map_chooser)
    val open = { context.openInMapApp(target, chooserTitle) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val shape = MaterialTheme.shapes.small
        Box(
            Modifier.fillMaxWidth().height(height).clip(shape)
                .border(dearbyHairline(), shape)
                .clearAndSetSemantics {},
        ) {
            PlaceMapView(target, Modifier.matchParentSize())
            // 지도가 손가락을 먹지 않게 위에 투명한 누름 면을 덮는다(끌기 · 확대 없음)
            Box(Modifier.matchParentSize().clickable(onClick = open))
        }
        val openFor = stringResource(R.string.place_map_open_for, target.name)
        Row(
            Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                .clickable(role = Role.Button, onClick = open)
                .semantics { contentDescription = openFor },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                Icons.Outlined.Map,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                stringResource(R.string.place_map_open),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun PlaceMapView(target: PlaceMapTarget, modifier: Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val dark = isDearbyDark()
    val attribution = stringResource(R.string.place_map_attribution)
    val pin = remember(context) { ContextCompat.getDrawable(context, R.drawable.ic_place_pin) }
    val mapView = remember(context) {
        configureOsmdroid(context)
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(false)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            // 지도는 장식이다(위에 덮은 누름 면과 "지도 앱에서 열기" 단추가 이름을 가진다)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
    }
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }
    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { view ->
            val point = GeoPoint(target.latitude, target.longitude)
            view.controller.setZoom(16.0)
            view.controller.setCenter(point)
            view.overlays.clear()
            view.overlays.add(
                Marker(view).apply {
                    position = point
                    pin?.let { icon = it }
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    // 핀을 눌러도 말풍선 대신 위의 누름 면이 받는다
                    setOnMarkerClickListener { _, _ -> false }
                    setInfoWindow(null)
                },
            )
            // 타일 그림은 늘 밝아서 다크에서는 눈부심을 덜도록 살짝 어둡게 한다
            view.overlayManager.tilesOverlay.setColorFilter(if (dark) DIM_FILTER else null)
            view.overlays.add(
                CopyrightOverlay(view.context).apply {
                    setCopyrightNotice(attribution)
                    setTextColor(ATTRIBUTION_COLOR)
                    setTextSize(10)
                    setAlignBottom(true)
                    setAlignRight(true)
                },
            )
            view.invalidate()
        },
    )
}

private const val ATTRIBUTION_COLOR = 0xFF2B2F31.toInt()

private val DIM_FILTER = ColorMatrixColorFilter(
    ColorMatrix(
        floatArrayOf(
            0.75f, 0f, 0f, 0f, 0f,
            0f, 0.75f, 0f, 0f, 0f,
            0f, 0f, 0.75f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

private var osmdroidReady = false

// osmdroid 설정은 앱 전체에 하나다. 사용자 에이전트(OSM 타일 서버 이용 정책이 요구)를 앱 이름으로 하고,
// 타일 캐시는 앱 캐시 폴더에 둔다(저장소 권한을 받지 않는다)
private fun configureOsmdroid(context: Context) {
    if (osmdroidReady) return
    val base = File(context.cacheDir, "osmdroid")
    Configuration.getInstance().apply {
        userAgentValue = "${context.packageName}/${BuildConfig.VERSION_NAME}"
        osmdroidBasePath = base
        osmdroidTileCache = File(base, "tiles")
    }
    osmdroidReady = true
}
