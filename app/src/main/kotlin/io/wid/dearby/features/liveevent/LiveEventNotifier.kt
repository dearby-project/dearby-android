package io.wid.dearby.features.liveevent

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import io.wid.dearby.R
import io.wid.dearby.entities.timetable.TodayCards
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.isUuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * 홈의 Live 카드와 내 활동 줄의 LIVE 알약이 보는 상태. [enabled]는 알림 설정의 "행사 진행 중 표시", [permitted]는 시스템 알림,
 * [view]는 지금 알림으로 띄우고 있는 것(없으면 null)이다. 카드는 이 [view]를 그대로 그린다
 */
data class LiveEventState(
    val enabled: Boolean = true,
    val permitted: Boolean = true,
    val view: LiveEventView? = null,
) {
    /** 지금 알림으로 띄우고 있는 활동 id(없으면 null) */
    val showing: String? get() = view?.card?.block?.activityId
}

@Serializable
private class PinsJson(
    val date: String = "",
    val pinned: List<String> = emptyList(),
    val dismissed: List<String> = emptyList(),
)

/**
 * 행사 진행 중 알림(계약 02 "잠금 화면의 진행 중 표시", iOS 라이브 액티비티에 해당). 홈의 "오늘" 카드와 같은 데이터로 활동 이름, 지금 항목과
 * 장소(시작 전에는 첫 항목과 시작 시각), 다음 항목과 시각, 다음까지 남은 시간(크로노미터)을 보인다. Android 16+는 진행 상황 중심 알림
 * (`ProgressStyle`, Live Updates 승격 요청)이고 그 아래는 일반 진행 중 알림이다.
 *
 * 앱이 앞에 있을 때 받은 오늘 카드를 기기에 두고([update]) 항목 경계마다 [AlarmManager]로 깨어나 다시 그린다([render], 정확한 알람 권한이
 * 없으면 비정확한 알람). 서버 푸시로 고치지 않는다: 시간표가 바뀌면 앱이 다음에 열릴 때 고친다. 알림 설정의 "행사 진행 중 표시"
 * (서버 `eventInProgress`)가 꺼져 있거나 시스템 알림이 꺼져 있으면 띄우지 않는다
 */
class LiveEventNotifier(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(LiveEventState())

    /** 홈 Live 카드 · LIVE 알약의 상태. [render]가 고친다 */
    val state: StateFlow<LiveEventState> = _state.asStateFlow()

    private var pins: LivePins = readPins()

    /**
     * 내 활동 줄 · Live 카드의 LIVE 알약을 켜기([on]) · 끄기(그만 띄우기). 띄우기는 1시간 전 규칙과 상관없이 그 활동을 바로 띄우고(그날 한정),
     * 그만 띄우기는 내려서 그날은 저절로 다시 띄우지 않는다. 기기에 기억하고 그날이 지나면 잊는다
     */
    fun pin(activityId: String, on: Boolean) {
        val today = LocalDate.now(SeoulZone).toString()
        val base = if (pins.date == today) pins else LivePins(today)
        pins = if (on) {
            base.copy(pinned = base.pinned + activityId, dismissed = base.dismissed - activityId)
        } else {
            base.copy(pinned = base.pinned - activityId, dismissed = base.dismissed + activityId)
        }
        prefs.edit {
            putString(KEY_PINS, json.encodeToString(PinsJson.serializer(), pins.toJson()))
        }
        render()
    }

    private fun LivePins.toJson() = PinsJson(date, pinned.toList(), dismissed.toList())

    private fun readPins(): LivePins = prefs.getString(KEY_PINS, null)?.let {
        runCatching { json.decodeFromString(PinsJson.serializer(), it) }.getOrNull()
    }?.let { LivePins(it.date, it.pinned.toSet(), it.dismissed.toSet()) } ?: LivePins()

    /** 알림 설정의 "행사 진행 중 표시". 바꾼 적이 없으면 켜짐(서버 기본값) */
    val enabled: Boolean get() = prefs.getBoolean(KEY_ENABLED, true)

    /** 앱이 받은 오늘 카드를 두고 지금에 맞게 그린다 */
    fun update(today: TodayCards) {
        prefs.edit { putString(KEY_TODAY, json.encodeToString(TodayCards.serializer(), today)) }
        render()
    }

    /** 서버의 `eventInProgress`(설정 화면에서 바꾸거나 로그인 뒤 받은 값)를 두고 다시 그린다 */
    fun setEnabled(value: Boolean) {
        if (prefs.contains(KEY_ENABLED) && enabled == value) return
        prefs.edit { putBoolean(KEY_ENABLED, value) }
        render()
    }

    /** 로그아웃: 둔 카드를 지우고 알림 · 예약을 걷는다 */
    fun clear() {
        prefs.edit {
            remove(KEY_TODAY)
            remove(KEY_ENABLED)
            remove(KEY_PINS)
        }
        pins = LivePins()
        _state.value = LiveEventState()
        cancelAlarm()
        NotificationManagerCompat.from(app).cancel(TAG, ID)
    }

    /** 둔 카드로 지금 보일 것을 그리고 다음 경계에 다시 깨어나게 한다. 알람 · 앱이 부른다 */
    fun render(now: Instant = Instant.now()) {
        val manager = NotificationManagerCompat.from(app)
        val today = stored()
        val permitted = manager.areNotificationsEnabled()
        val plan = if (today == null || !enabled || !permitted) {
            LiveEventPlan(null, null)
        } else {
            planLiveEvent(today.cards, today.date?.let(::parseDate), now, pins)
        }
        val view = plan.view
        _state.value = LiveEventState(enabled, permitted, view)
        if (view == null) {
            manager.cancel(TAG, ID)
        } else {
            createChannel()
            show(manager, view, now)
        }
        plan.wakeAt?.let(::schedule) ?: cancelAlarm()
    }

    private fun stored(): TodayCards? = prefs.getString(KEY_TODAY, null)?.let {
        runCatching { json.decodeFromString(TodayCards.serializer(), it) }.getOrNull()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = app.getSystemService(NotificationManager::class.java) ?: return
        // 잠금 화면에 보여야 하므로 기본 중요도(낮음은 잠금 화면에서 숨는다)이고, 소리 · 진동은 없다
        val channel = NotificationChannel(
            CHANNEL,
            app.getString(R.string.live_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = app.getString(R.string.live_channel_description)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    // 권한은 render가 areNotificationsEnabled로 먼저 본다
    @SuppressLint("MissingPermission")
    private fun show(manager: NotificationManagerCompat, view: LiveEventView, now: Instant) {
        val content = LiveEventText.of(app, view)
        val builder = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_dearby)
            .setColor(app.getColor(R.color.ic_launcher_background))
            .setContentTitle(content.title)
            .setContentText(content.text)
            .setSubText(content.sub)
            .setContentIntent(openIntent(view.card.block.activityId))
            // 알림에서 바로 내린다: "그만 띄우기" 동작과 알림을 지움 둘 다 그날 다시 띄우지 않는다
            .addAction(0, app.getString(R.string.live_stop), stopIntent(view.card.block.activityId))
            .setDeleteIntent(stopIntent(view.card.block.activityId))
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setLocalOnly(true)
        // 끝난 뒤에도 같은 진행 중 알림으로 잠금 화면에 남아 "끝났어요"를 잠시 보이고 스스로 사라진다(시스템 시간 제한, 알람도 걷는다)
        builder.setOngoing(true).setRequestPromotedOngoing(true)
        if (view.phase == LivePhase.Ended) {
            val left = Duration.between(now, view.end + ENDED_SHOWN).toMillis()
            builder.setShowWhen(false).setTimeoutAfter(left.coerceAtLeast(1_000))
        } else {
            view.countdownTo?.let {
                builder.setWhen(it.toEpochMilli())
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            builder.setStyle(progressStyle(view))
            if (content.detail != null) builder.setContentText(content.detail)
        } else {
            builder.setStyle(
                NotificationCompat.BigTextStyle().bigText(content.detail ?: content.text),
            )
        }
        manager.notify(TAG, ID, builder.build())
    }

    // 하루를 한 줄 막대로: 내 일정 줄마다 칸(사이의 빈 시간도 옅은 칸), 줄의 시작에 점. 지나간 마지막 경계까지 채운다
    private fun progressStyle(view: LiveEventView): NotificationCompat.ProgressStyle {
        fun minutes(at: Instant) = Duration.between(view.start, at).toMinutes().toInt()
        val total = minutes(view.end).coerceAtLeast(1)
        val filled = app.getColor(R.color.live_progress)
        val gap = app.getColor(R.color.live_progress_gap)
        val style = NotificationCompat.ProgressStyle().setStyledByProgress(true)
        val spans = view.entries.map { minutes(it.start) to minutes(it.end) }
        val bounds = (spans.flatMap { listOf(it.first, it.second) } + 0 + total)
            .filter { it in 0..total }.distinct().sorted()
        bounds.zipWithNext().filter { (a, b) -> b > a }.forEach { (a, b) ->
            val inEntry = spans.isEmpty() || spans.any { (s, e) -> a >= s && b <= e }
            style.addProgressSegment(
                NotificationCompat.ProgressStyle.Segment(
                    b - a,
                ).setColor(if (inEntry) filled else gap),
            )
        }
        spans.map { it.first }.filter { it in 1 until total }.distinct().forEach {
            style.addProgressPoint(NotificationCompat.ProgressStyle.Point(it).setColor(filled))
        }
        return style.setProgress(minutes(view.passed).coerceIn(0, total))
    }

    private fun openIntent(activityId: String): PendingIntent? {
        val intent = app.packageManager.getLaunchIntentForPackage(app.packageName)
            ?.setAction(ACTION_OPEN)
            ?.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            ?.putExtra(EXTRA_ACTIVITY_ID, activityId)
            ?: return null
        return PendingIntent.getActivity(
            app,
            REQUEST_OPEN,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun stopIntent(activityId: String): PendingIntent = PendingIntent.getBroadcast(
        app,
        REQUEST_STOP,
        Intent(ACTION_STOP).setPackage(app.packageName).putExtra(EXTRA_ACTIVITY_ID, activityId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        app,
        REQUEST_ALARM,
        Intent(ACTION_TICK).setPackage(app.packageName),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    // 정확한 알람 권한(SCHEDULE_EXACT_ALARM)이 있으면 경계에 맞춰, 없으면 경계부터 짧은 창 안에서 깨운다(setAndAllowWhileIdle은
    // 시스템이 30분 가까이 미루므로 쓰지 않는다. 권한이 없는 앱의 창은 Android 14+에서 10분까지 늘어난다).
    // 크로노미터는 알람과 상관없이 흐르므로 늦게 깨어나도 남은 시간은 맞다
    private fun schedule(at: Instant) {
        val alarms = app.getSystemService(AlarmManager::class.java) ?: return
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        val time = at.toEpochMilli()
        if (exact) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, alarmIntent())
        } else {
            alarms.setWindow(AlarmManager.RTC_WAKEUP, time, INEXACT_WINDOW_MS, alarmIntent())
        }
    }

    private fun cancelAlarm() {
        app.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent())
    }

    companion object {
        /** 알람이 받는 쪽(app/LiveEventReceiver)으로 보내는 action */
        const val ACTION_TICK = "io.wid.dearby.action.LIVE_EVENT_TICK"

        /** 알림의 "그만 띄우기" · 알림을 지움이 받는 쪽(app/LiveEventReceiver)으로 보내는 action */
        const val ACTION_STOP = "io.wid.dearby.action.LIVE_EVENT_STOP"

        /** "그만 띄우기" 알림 동작이 실어 보낸 활동 id(UUID 모양만). 아니면 null */
        fun stopActivityIdOf(intent: Intent): String? =
            runCatching { intent.getStringExtra(EXTRA_ACTIVITY_ID) }.getOrNull()?.takeIf(::isUuid)

        /** 알림을 누르면 MainActivity가 받는 action과 활동 id */
        const val ACTION_OPEN = "io.wid.dearby.action.OPEN_LIVE_EVENT"
        const val EXTRA_ACTIVITY_ID = "io.wid.dearby.extra.LIVE_ACTIVITY_ID"

        private const val PREFS = "live_event"
        private const val KEY_TODAY = "today"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_PINS = "pins"
        private const val CHANNEL = "event_in_progress"
        private const val TAG = "live-event"
        private const val ID = 1
        private const val REQUEST_OPEN = 7001
        private const val REQUEST_ALARM = 7002
        private const val REQUEST_STOP = 7003
        private const val INEXACT_WINDOW_MS = 60_000L

        /** 진행 중 알림을 눌러 들어왔으면 그 활동 id(UUID 모양만). 아니면 null */
        fun activityIdOf(intent: Intent?): String? {
            if (intent?.action != ACTION_OPEN) return null
            return runCatching { intent.getStringExtra(EXTRA_ACTIVITY_ID) }.getOrNull()
                ?.takeIf(::isUuid)
        }

        private fun parseDate(text: String): LocalDate? = runCatching {
            LocalDate.parse(text)
        }.getOrNull()
    }
}
