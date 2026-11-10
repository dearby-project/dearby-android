package io.wid.dearby.app

import android.app.Application
import io.wid.dearby.BuildConfig
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.project.MyProjectsStore
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.entities.session.Session
import io.wid.dearby.entities.session.SessionState
import io.wid.dearby.features.auth.SignInController
import io.wid.dearby.features.createprofile.ProfileOnboarding
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.storage.SecureStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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
    val myProfile = MyProfileStore(profiles)
    val myProjects = MyProjectsStore(ProjectApi(api))
    val onboarding = ProfileOnboarding(myProfile, session)
    val signIn = SignInController(api, session, store, onSignedIn = onboarding::checkAfterSignIn)

    init {
        // 로그아웃하면 앞 계정의 프로필 · 프로젝트가 남지 않게 비운다(다음 로그인이 앞 계정의 내용을 잠깐이라도 보이지 않게)
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            session.state.collect {
                if (it is SessionState.SignedOut) {
                    myProfile.clear()
                    myProjects.clear()
                }
            }
        }
    }
}
