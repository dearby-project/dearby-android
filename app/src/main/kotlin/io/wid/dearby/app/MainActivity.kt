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

class MainActivity : ComponentActivity() {
    // 아직 처리하지 않은 dearby:// 링크. 처리하면 비운다
    private var pendingLink by mutableStateOf<DeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 화면 회전이나 프로세스 재생성 뒤에는 처음 intent를 다시 처리하지 않는다
        if (savedInstanceState == null) pendingLink = DeepLink.from(intent.data)
        setContent {
            DearbyApp(link = pendingLink, onLinkHandled = { pendingLink = null })
        }
    }

    // singleTask라 이미 떠 있을 때 들어온 링크(로그인 브라우저가 돌려보낸 주소 등)는 여기로 온다
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingLink = DeepLink.from(intent.data)
    }
}
