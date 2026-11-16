package io.wid.dearby.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.wid.dearby.features.push.PushNotifications

/**
 * 선발 결과 묻기 알림의 통과 · 탈락 행동(서버 notification.md "Android": 앱이 행동 버튼을 그린다). 내 기록에서 그 일정의 선택지를
 * 종류로 찾아 남기고(`PUT /v1/stage-records/{scheduleId}`) 읽음으로 한 뒤 알림을 걷는다. 이 앱만 보낼 수 있다(exported=false)
 */
class StageAnswerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val data = PushNotifications.dataOf(intent) ?: return
        val kind = intent.getStringExtra(PushNotifications.EXTRA_KIND) ?: return
        val tag = intent.getStringExtra(PushNotifications.EXTRA_TAG)
        val graph = (context.applicationContext as DearbyApplication).graph
        val pending = goAsync()
        graph.answerStage(data, kind) {
            tag?.let { PushNotifications.cancel(context, it) }
            pending.finish()
        }
    }
}
