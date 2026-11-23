package io.wid.dearby.shared.lib

import android.content.Context
import android.content.Intent
import io.wid.dearby.BuildConfig
import io.wid.dearby.R

/** 웹 화면의 주소(`DEARBY_WEB_ORIGIN` 뒤에 [path]를 붙인다. 예: `/programs/{id}`) */
fun dearbyWebUrl(path: String): String = BuildConfig.DEARBY_WEB_ORIGIN + path

/**
 * 시스템 공유 시트로 상세 주소 [url]을 보낸다(시트는 시스템 화면이라 받을 앱이 없어도 열린다).
 * 본문은 "[title] · Dearby" 한 줄 뒤에 주소이고, 공유 시트 머리에는 [title]을 보인다(계약 02 "상세의 주소와 공유하기")
 */
fun Context.shareLink(title: String, url: String) {
    startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "$title · ${getString(R.string.app_name)}\n$url")
                .putExtra(Intent.EXTRA_TITLE, title),
            null,
        ),
    )
}
