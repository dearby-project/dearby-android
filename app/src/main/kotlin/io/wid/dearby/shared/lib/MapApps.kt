package io.wid.dearby.shared.lib

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/** 지도에 보일 장소 하나: 이름과 좌표. 좌표가 올바른 값일 때만 [of]가 만든다 */
data class PlaceMapTarget(val name: String, val latitude: Double, val longitude: Double) {
    companion object {
        fun of(name: String?, latitude: Double?, longitude: Double?): PlaceMapTarget? {
            if (latitude == null || longitude == null) return null
            if (!latitude.isFinite() || !longitude.isFinite()) return null
            if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
            return PlaceMapTarget(name?.trim().orEmpty().ifEmpty { "장소" }, latitude, longitude)
        }
    }
}

/**
 * 깔린 지도 앱 가운데 고르게 해서 장소를 연다: `geo:위도,경도?q=위도,경도(이름)` Intent를 [Intent.createChooser]에 넘기면
 * geo: 주소를 받는 지도 앱이 모두 뜬다(Android 11+는 매니페스트 `<queries>`에 geo 스킴을 적어 둬야 보인다).
 * 받을 앱이 하나도 없으면 카카오맵 웹 주소를 브라우저로 연다
 */
fun Context.openInMapApp(target: PlaceMapTarget, chooserTitle: String) {
    val at = "${target.latitude},${target.longitude}"
    // 이름의 괄호는 geo: 주소의 라벨 구분자와 겹쳐 뺀다
    val label = target.name.replace(Regex("[()]"), " ").trim()
    val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$at?q=$at(${Uri.encode(label)})"))
    val hasMapApp = packageManager.queryIntentActivities(geo, 0).isNotEmpty()
    if (hasMapApp) {
        try {
            startActivity(Intent.createChooser(geo, chooserTitle))
            return
        } catch (_: ActivityNotFoundException) {
            // 아래 웹 주소로
        }
    }
    val web = label.replace(Regex("[,/?#%]"), " ").ifEmpty { "장소" }
    openExternal("https://map.kakao.com/link/map/${Uri.encode(web)},$at")
}
