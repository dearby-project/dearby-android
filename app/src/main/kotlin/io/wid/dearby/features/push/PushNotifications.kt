package io.wid.dearby.features.push

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.wid.dearby.R
import io.wid.dearby.entities.notification.CARD_EXCHANGED

/**
 * 서버가 보낸 data 메시지로 시스템 알림을 그린다(서버 notification.md "페이로드": Android는 data만 오고 제목 · 본문은 `title` · `body`).
 * 앱이 앞에 있어도 같은 알림을 띄운다. 누르면 이 앱의 첫 화면(MainActivity)이 [ACTION_OPEN]과 data 전체([EXTRA_DATA])를 받아
 * 읽음 처리와 함께 열 곳으로 간다. 채널은 종류로 고른다(서버는 channel_id를 보내지 않는다)
 */
object PushNotifications {
    const val ACTION_OPEN = "io.wid.dearby.action.OPEN_NOTIFICATION"
    const val EXTRA_DATA = "io.wid.dearby.extra.NOTIFICATION_DATA"

    /** 선발 결과 묻기(`STAGE_QUESTION`)의 통과 · 탈락 행동. 앱의 받는 쪽(StageAnswerReceiver)이 같은 extra를 읽는다 */
    const val ACTION_STAGE_ANSWER = "io.wid.dearby.action.STAGE_ANSWER"
    const val EXTRA_KIND = "io.wid.dearby.extra.STAGE_KIND"
    const val EXTRA_TAG = "io.wid.dearby.extra.NOTIFICATION_TAG"

    private enum class Channel(val id: String, val nameRes: Int, val descriptionRes: Int) {
        Recruitment(
            "recruitment",
            R.string.push_channel_recruitment,
            R.string.push_channel_recruitment_description,
        ),
        Cards("cards", R.string.push_channel_cards, R.string.push_channel_cards_description),
        Other("other", R.string.push_channel_other, R.string.push_channel_other_description),
    }

    private fun channelOf(type: String?): Channel = when (type) {
        "RECRUITMENT_OPENED", "NEW_RECRUITMENT", "RECRUITMENT_DEADLINE" -> Channel.Recruitment
        CARD_EXCHANGED -> Channel.Cards
        else -> Channel.Other
    }

    /** 행동 버튼으로 답한 알림을 걷는다 */
    fun cancel(context: Context, tag: String) {
        NotificationManagerCompat.from(context).cancel(tag, 0)
    }

    /** 앱이 시작할 때 채널을 만든다(설정 앱에서 채널별로 끌 수 있게 미리 보인다) */
    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannels(
            Channel.entries.map {
                NotificationChannel(
                    it.id,
                    context.getString(it.nameRes),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply { description = context.getString(it.descriptionRes) }
            },
        )
    }

    // 권한은 areNotificationsEnabled로 먼저 확인한다(꺼져 있으면 시스템이 어차피 띄우지 않는다)
    @SuppressLint("MissingPermission")
    fun show(context: Context, data: Map<String, String>) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val title = data["title"]?.takeIf(String::isNotBlank) ?: return
        val body = data["body"].orEmpty()
        val type = data["type"]
        val key = data["notificationId"] ?: "$type-${System.currentTimeMillis()}"
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.setAction(ACTION_OPEN)
            ?.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            ?.putExtra(EXTRA_DATA, Bundle().apply { data.forEach { (k, v) -> putString(k, v) } })
            ?: return
        val content = PendingIntent.getActivity(
            context,
            key.hashCode(),
            open,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(context, channelOf(type).id)
            .setSmallIcon(R.drawable.ic_stat_dearby)
            .setColor(context.getColor(R.color.ic_launcher_background))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(content)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        // 선발 결과 묻기: 통과 · 탈락을 알림에서 바로 남긴다(서버 notification.md "시스템 알림 행동 버튼", ㉖-e)
        if (type == "STAGE_QUESTION" && data["scheduleId"] != null && data["activityId"] != null) {
            // 서버가 남길 선택지를 data로 준다(`passedStatusOptionId` · `failedStatusOptionId`). 탈락 선택지가 없는 일정이면
            // 탈락 버튼을 두지 않는다(옛 알림처럼 둘 다 없으면 두 버튼을 두고 내 기록에서 찾는다)
            val known = data.containsKey("passedStatusOptionId")
            listOfNotNull(
                "PASSED" to R.string.push_action_passed,
                ("FAILED" to R.string.push_action_failed).takeIf {
                    !known || data["failedStatusOptionId"] != null
                },
            ).forEach { (kind, label) ->
                val answer = Intent(ACTION_STAGE_ANSWER).setPackage(context.packageName)
                    .putExtra(
                        EXTRA_DATA,
                        Bundle().apply {
                            data.forEach { (k, v) -> putString(k, v) }
                        },
                    )
                    .putExtra(EXTRA_KIND, kind)
                    .putExtra(EXTRA_TAG, key)
                builder.addAction(
                    0,
                    context.getString(label),
                    PendingIntent.getBroadcast(
                        context,
                        (key + kind).hashCode(),
                        answer,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ),
                )
            }
        }
        manager.notify(key, 0, builder.build())
    }

    /** 누른 시스템 알림(또는 그 행동 버튼)의 data. 이 앱이 만든 intent가 아니면 null */
    fun dataOf(intent: Intent?): Map<String, String>? {
        if (intent?.action != ACTION_OPEN && intent?.action != ACTION_STAGE_ANSWER) return null
        val bundle = runCatching { intent.getBundleExtra(EXTRA_DATA) }.getOrNull() ?: return null
        return bundle.keySet().mapNotNull { k -> bundle.getString(k)?.let { k to it } }.toMap()
    }
}
