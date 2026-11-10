package io.wid.dearby.shared.lib

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri

/**
 * 바깥 링크를 연다. 서버가 준 값이라 믿지 않고 웹 주소 · 메일 · 전화만 연다(`intent:` · `javascript:` 등은 열지 않는다).
 * 웹 주소는 Intent ACTION_VIEW(브라우저에서 열려도 되는 앱만 받도록 BROWSABLE), 메일 쓰기는 ACTION_SENDTO,
 * 전화는 번호만 채운 걸기 화면(ACTION_DIAL, 권한 없이 사용자가 걸기를 누른다)이다. 열 수 있는 앱이 없거나 허용하지 않은 주소면 false
 */
fun Context.openExternal(href: String): Boolean {
    val uri = href.toUri()
    val intent = when (uri.scheme?.lowercase()) {
        "https", "http" -> Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
        "mailto" -> Intent(Intent.ACTION_SENDTO, uri)
        "tel" -> Intent(Intent.ACTION_DIAL, uri)
        else -> return false
    }
    return try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

/** 이 앱의 시스템 앱 정보 설정(권한 등)을 연다. 열 수 없으면 false */
fun Context.openAppSettings(): Boolean = try {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
    true
} catch (_: ActivityNotFoundException) {
    false
}
