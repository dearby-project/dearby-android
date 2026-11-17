package io.wid.dearby.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.wid.dearby.features.liveevent.LiveEventNotifier

/**
 * 행사 진행 중 알림의 경계 알람(항목이 바뀌는 시각 · 시작 1시간 전 · 끝): 기기에 둔 오늘 카드로 다시 그리고 다음 경계를 예약한다.
 * 서버를 부르지 않는다. 이 앱의 알람만 보낸다(exported=false)
 */
class LiveEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != LiveEventNotifier.ACTION_TICK) return
        (context.applicationContext as DearbyApplication).graph.liveEvent.render()
    }
}
