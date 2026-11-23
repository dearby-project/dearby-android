package io.wid.dearby.shared.lib

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.round

/**
 * 기기의 대략 위치(`ACCESS_COARSE_LOCATION`)를 한 번만 읽는다. Google Play 서비스 없이 플랫폼 [LocationManager]만 쓴다.
 * 읽은 좌표는 소수 셋째 자리(약 110m)로 줄여 돌려주고 어디에도 저장하지 않는다(서버 region-field.md "위치 프라이버시").
 * 권한이 없거나 위치를 얻지 못하면 null이다
 */
object ApproxLocation {
    const val PERMISSION = Manifest.permission.ACCESS_COARSE_LOCATION

    private const val TIMEOUT_MS = 10_000L

    fun granted(context: Context): Boolean = listOf(
        PERMISSION,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ).any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    /** (위도, 경도). 소수 셋째 자리로 줄인 값이다 */
    suspend fun current(context: Context): Pair<Double, Double>? {
        if (!granted(context)) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }
        for (provider in providers) {
            val found = try {
                if (!manager.isProviderEnabled(provider)) null else read(context, manager, provider)
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
            if (found != null) return round3(found)
        }
        return null
    }

    // 새로 한 번 받고, 못 받으면 마지막으로 알려진 위치를 쓴다
    private suspend fun read(
        context: Context,
        manager: LocationManager,
        provider: String,
    ): Location? {
        val fresh = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                LocationManagerCompat.getCurrentLocation(
                    manager,
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context),
                ) { location -> if (cont.isActive) cont.resume(location) }
            }
        }
        return fresh ?: manager.getLastKnownLocation(provider)
    }

    private fun round3(location: Location) =
        round(location.latitude * 1000) / 1000 to round(location.longitude * 1000) / 1000
}
