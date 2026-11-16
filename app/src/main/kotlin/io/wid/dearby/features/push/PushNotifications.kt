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
        val notification = NotificationCompat.Builder(context, channelOf(type).id)
            .setSmallIcon(R.drawable.ic_stat_dearby)
            .setColor(context.getColor(R.color.ic_launcher_background))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(content)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(key, 0, notification)
    }

    /** 누른 시스템 알림의 data. 이 앱이 만든 intent가 아니면 null */
    fun dataOf(intent: Intent?): Map<String, String>? {
        if (intent?.action != ACTION_OPEN) return null
        val bundle = runCatching { intent.getBundleExtra(EXTRA_DATA) }.getOrNull() ?: return null
        return bundle.keySet().mapNotNull { k -> bundle.getString(k)?.let { k to it } }.toMap()
    }
}
