package io.wid.dearby.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.wid.dearby.app.navigation.DeepLink
import io.wid.dearby.features.liveevent.LiveEventNotifier
import io.wid.dearby.features.push.PushNotifications

class MainActivity : ComponentActivity() {
    // 아직 처리하지 않은 dearby:// 링크. 처리하면 비운다
    private var pendingLink by mutableStateOf<DeepLink?>(null)

    private val graph get() = (application as DearbyApplication).graph

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 화면 회전이나 프로세스 재생성 뒤에는 처음 intent의 링크를 다시 처리하지 않는다. 로그인 콜백만은 그때도 넘긴다:
        // 브라우저에 있는 동안 프로세스가 끝났다가 콜백으로 다시 만들어질 수 있고, 같은 콜백이 두 번 와도 로그인 쪽이 한 번만 처리한다
        receive(intent, linksToo = savedInstanceState == null)
        setContent {
            DearbyApp(graph, link = pendingLink, onLinkHandled = { pendingLink = null })
        }
    }

    // singleTask라 이미 떠 있을 때 들어온 링크(로그인 브라우저가 돌려보낸 주소 등)는 여기로 온다
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receive(intent, linksToo = true)
    }

    // 브라우저 로그인을 콜백 없이 닫고 돌아왔으면 로그인 버튼을 풀어 준다. 콜백은 onNewIntent가 먼저 받는다
    override fun onResume() {
        super.onResume()
        graph.signIn.onResume()
        graph.github.onResume()
        // 설정 앱에서 알림 권한을 바꾸고 돌아왔으면 푸시 토큰을 맞춘다
        graph.syncPushIfPermissionChanged()
        // 오늘 카드를 새로 받아 행사 진행 중 알림을 고친다(시간표가 바뀌었으면 앱이 다음에 열릴 때 고친다, 계약)
        graph.refreshToday()
    }

    // 로그인 · GitHub 콜백은 화면을 그리기 전에 바로 해당 흐름으로 넘기고(onResume보다 먼저), 나머지 링크는 DearbyApp이 처리한다.
    // 주소에 1회용 code가 있을 수 있어 로그에 남기지 않는다
    private fun receive(intent: Intent, linksToo: Boolean) {
        // 행사 진행 중 알림을 눌러 들어왔다: 그 활동의 오늘 "내 일정". 다시 만들 때 또 열지 않게 action을 지운다
        LiveEventNotifier.activityIdOf(intent)?.let { id ->
            setIntent(Intent(intent).setAction(Intent.ACTION_MAIN))
            if (linksToo) pendingLink = DeepLink.MySchedule(id)
            return
        }
        // 시스템 알림을 눌러 들어왔다: data로 열 곳을 정한다. 다시 만들 때 또 열지 않게 action을 지운다
        PushNotifications.dataOf(intent)?.let { data ->
            setIntent(Intent(intent).setAction(Intent.ACTION_MAIN))
            if (linksToo) pendingLink = DeepLink.fromNotification(data)
            return
        }
        val link = DeepLink.from(
            intent.data,
            runCatching { intent.getStringExtra(DeepLink.CLAIM_CODE_EXTRA) }.getOrNull(),
        )
        if (link is DeepLink.AppleSignIn || link is DeepLink.DiscordSignIn ||
            link is DeepLink.GitHub || link is DeepLink.Exchange || link is DeepLink.Claim ||
            link is DeepLink.AffiliationLink
        ) {
            // 화면을 다시 만들 때 옛 콜백 · 1회용 코드를 다시 꺼내 쓰지 않게 주소와 이관 코드 extra를 비운다
            setIntent(
                Intent(intent).setData(null).apply { removeExtra(DeepLink.CLAIM_CODE_EXTRA) },
            )
        }
        when (link) {
            is DeepLink.AppleSignIn -> graph.signIn.completeApple(link.code, link.error)

            is DeepLink.DiscordSignIn ->
                graph.signIn.completeDiscord(link.code, link.state, link.error)

            // 모양이 틀린 콜백(null)은 무시한다. 어느 쪽이든 주소는 위에서 비웠고 pendingLink에는 담지 않는다
            is DeepLink.GitHub -> link.callback?.let {
                graph.github.complete(it.code, it.state, it.error)
            }

            else -> if (linksToo) pendingLink = link
        }
    }
}
