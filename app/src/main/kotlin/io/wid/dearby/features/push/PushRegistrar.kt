package io.wid.dearby.features.push

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import io.wid.dearby.entities.notification.NotificationApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume

/**
 * 이 기기의 FCM 등록 토큰을 서버에 올리고 지운다(서버 notification.md "기기 토큰", README "푸시").
 *
 * - 로그인해 있고 시스템 알림이 허용돼 있으면 올린다(앱이 시작할 때 · 로그인할 때 · 권한이 바뀌었을 때 · FCM이 새 토큰을 줄 때).
 *   같은 토큰을 다시 올려도 서버는 덮어쓴다
 * - 알림 권한이 꺼져 있으면 올려 둔 토큰을 지운다(보이지 않는 data 메시지가 쌓이지 않게)
 * - 로그아웃 · 탈퇴 전에 지운다(세션이 끝나기 전이라야 지울 수 있다). 다른 계정으로 로그인하면 같은 토큰을 다시 올려 옮긴다
 *
 * Firebase 설정 파일 없이 빌드했으면(CI 등) [available]이 false이고 아무것도 하지 않는다. 토큰 값은 저장하지도 로그에 남기지도 않고
 * 서버가 돌려준 id만 둔다. 서버의 푸시가 꺼져 있으면(503) 조용히 넘어간다
 */
class PushRegistrar(context: Context, private val api: NotificationApi) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val lock = Mutex()

    val available: Boolean get() = FirebaseApp.getApps(app).isNotEmpty()

    /** 시스템이 이 앱의 알림을 띄우는가(Android 13+는 POST_NOTIFICATIONS 허용, 그 아래는 앱 알림 설정) */
    fun notificationsAllowed(): Boolean =
        NotificationManagerCompat.from(app).areNotificationsEnabled()

    /**
     * 시스템 알림 권한을 물어도 되는가: Android 13+이고 아직 허용하지 않았고 앱이 한 번도 묻지 않았다. 앱은 한 번만 묻고(알림이 필요한 동작
     * 바로 뒤, "열리면 알림"을 처음 걸 때 · 알림 설정의 켜기) 그 뒤로는 시스템 설정을 연다
     */
    fun shouldAskPermission(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED &&
        !prefs.getBoolean(KEY_ASKED, false)

    fun markPermissionAsked() {
        prefs.edit { putBoolean(KEY_ASKED, true) }
    }

    /** 지금 상태에 맞춘다: 로그인 + 알림 허용이면 올리고, 로그인했지만 알림이 꺼져 있으면 지운다 */
    suspend fun sync(signedIn: Boolean) {
        if (!available || !signedIn) return
        lock.withLock {
            val allowed = notificationsAllowed()
            prefs.edit { putBoolean(KEY_ALLOWED, allowed) }
            if (allowed) register() else deleteSaved()
        }
    }

    /** 권한을 설정 앱에서 바꾸고 돌아왔을 수 있다. 지난번과 달라졌을 때만 맞춘다 */
    suspend fun syncIfPermissionChanged(signedIn: Boolean) {
        if (!available || !signedIn) return
        if (prefs.getBoolean(KEY_ALLOWED, !notificationsAllowed()) != notificationsAllowed()) {
            sync(signedIn)
        }
    }

    /** 로그아웃 · 탈퇴 전에 부른다. 실패해도 넘어간다(다음에 다른 계정이 같은 토큰을 올리면 서버가 옮긴다) */
    suspend fun unregister() {
        lock.withLock { deleteSaved() }
    }

    /** 세션이 서버에 알릴 수 없이 끝났다(refresh 거절 등). 지운 것으로 보고 id만 잊는다 */
    fun forget() {
        prefs.edit { remove(KEY_ID) }
    }

    private suspend fun register() {
        val token = fcmToken() ?: return
        try {
            val id = api.registerPushToken(token)
            prefs.edit { putString(KEY_ID, id) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 503 PROVIDER_DISABLED · 네트워크 실패: 다음 시작 때 다시 올린다
        }
    }

    private suspend fun deleteSaved() {
        val id = prefs.getString(KEY_ID, null) ?: return
        try {
            api.deletePushToken(id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 서버는 다시 불러도 204다. 다음 기회에 지운다
            return
        }
        prefs.edit { remove(KEY_ID) }
    }

    // Play 서비스가 없거나 FCM이 토큰을 주지 못하면 null
    private suspend fun fcmToken(): String? = try {
        FirebaseMessaging.getInstance().token.awaitOrNull()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val PREFS = "push"
        const val KEY_ID = "tokenId"
        const val KEY_ALLOWED = "allowed"
        const val KEY_ASKED = "permissionAsked"
    }
}

private suspend fun <T> Task<T>.awaitOrNull(): T? = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        continuation.resume(if (task.isSuccessful) task.result else null)
    }
}
