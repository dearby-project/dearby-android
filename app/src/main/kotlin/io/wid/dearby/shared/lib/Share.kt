package io.wid.dearby.shared.lib

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import io.wid.dearby.BuildConfig

/** 웹 화면의 주소(`DEARBY_WEB_ORIGIN` 뒤에 [path]를 붙인다. 예: `/programs/{id}`) */
fun dearbyWebUrl(path: String): String = BuildConfig.DEARBY_WEB_ORIGIN + path

/** 시스템 공유 시트로 [url]을 보낸다. 받을 앱이 없으면 false */
fun Context.shareLink(url: String): Boolean = try {
    startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url),
            null,
        ),
    )
    true
} catch (_: ActivityNotFoundException) {
    false
}
