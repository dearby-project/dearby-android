package io.wid.dearby.app

import android.app.Application
import io.wid.dearby.shared.lib.EmailLinkAuth
import io.wid.dearby.shared.storage.SecureStorage
import okhttp3.OkHttpClient

// Release에는 가짜 데이터가 없다. 같은 이름의 Debug 쪽(src/debug)만 화면 확인용 가짜 서버를 끼운다

internal fun debugStorage(app: Application, real: SecureStorage): SecureStorage = real

internal fun debugHttpClient(app: Application): OkHttpClient = OkHttpClient()

internal fun debugEmailLink(app: Application, real: EmailLinkAuth): EmailLinkAuth = real
