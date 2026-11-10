package io.wid.dearby.app

import android.app.Application
import io.wid.dearby.BuildConfig
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.session.Session
import io.wid.dearby.features.auth.SignInController
import io.wid.dearby.features.createprofile.ProfileOnboarding
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.storage.SecureStore

/** 앱 프로세스 하나에 하나씩 두는 객체를 조립한다(화면 회전 · 로그인 브라우저를 다녀와도 남는다) */
class DearbyApplication : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
    }
}

class AppGraph(app: Application) {
    private val store = SecureStore(app)
    val session = Session(BuildConfig.DEARBY_API_ORIGIN, store)
    private val api = ApiClient(BuildConfig.DEARBY_API_ORIGIN, session.http)
    val profiles = ProfileApi(api)
    val onboarding = ProfileOnboarding(profiles, session)
    val signIn = SignInController(api, session, store, onSignedIn = onboarding::checkAfterSignIn)
}
