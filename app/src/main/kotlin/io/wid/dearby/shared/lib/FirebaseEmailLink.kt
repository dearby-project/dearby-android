package io.wid.dearby.shared.lib

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 이메일 링크 인증(Debug의 가짜 모드는 Firebase를 부르지 않는 구현을 끼운다) */
interface EmailLinkAuth {
    val available: Boolean

    suspend fun send(email: String, continueUrl: String)

    fun isLink(link: String): Boolean

    suspend fun signIn(email: String, link: String): EmailLinkSession
}

/** 인증을 마친 사용자: 서버에 보낼 [token]과, 다 쓴 뒤 사용자를 지우고 로그아웃하는 [dispose](실패해도 던지지 않는다) */
class EmailLinkSession(val token: String, val dispose: suspend () -> Unit)

/**
 * Firebase 이메일 링크 로그인의 얇은 감쌈(웹 `src/shared/lib/firebase.ts`와 같은 흐름, 웹 docs/flows/contact-verification.md).
 * 메일 발송과 링크 확인은 Firebase가 하고, 앱은 인증을 마친 Firebase 사용자의 ID 토큰을 Dearby 서버에 보낸다. Firebase 로그인은
 * Dearby 로그인과 따로이고, 서버가 토큰을 받아 준 뒤에는 그 Firebase 사용자를 지우고 로그아웃한다([EmailLinkSession.dispose]).
 *
 * Firebase 설정 파일(google-services.json) 없이 빌드했으면 [available]이 false다(CI 등).
 * 링크는 [continueUrl]로 돌아온다: 웹 주소의 앱 링크라 이 앱이 받는다(README "앱 링크")
 */
class FirebaseEmailLink(private val context: Context) : EmailLinkAuth {
    override val available: Boolean get() = FirebaseApp.getApps(context).isNotEmpty()

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance().apply { setLanguageCode("ko") }

    /** [email]로 로그인 링크를 보낸다. 실패하면 [FirebaseAuthException] 등을 던진다 */
    override suspend fun send(email: String, continueUrl: String) {
        val settings = ActionCodeSettings.newBuilder()
            .setUrl(continueUrl)
            .setHandleCodeInApp(true)
            .build()
        auth.sendSignInLinkToEmail(email, settings).await()
    }

    /** 이 주소가 Firebase 이메일 로그인 링크인지(`oobCode` · `mode=signIn`) */
    override fun isLink(link: String): Boolean = available && auth.isSignInWithEmailLink(link)

    /** 링크로 로그인해 ID 토큰을 받는다. 링크를 보낸 주소와 [email]이 다르면 Firebase가 오류를 준다 */
    override suspend fun signIn(email: String, link: String): EmailLinkSession {
        val result = auth.signInWithEmailLink(email, link).await()
        val user = result.user ?: error("no user")
        val token = user.getIdToken(true).await().token ?: error("no token")
        return EmailLinkSession(token) {
            runCatching { user.delete().await() }
            runCatching { auth.signOut() }
        }
    }

    companion object {
        /** Firebase 오류 code(`ERROR_INVALID_ACTION_CODE` 등). Firebase 오류가 아니면 null */
        fun errorCode(error: Throwable): String? = (error as? FirebaseAuthException)?.errorCode
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        val error = task.exception
        if (error != null) {
            continuation.resumeWithException(error)
        } else if (task.isCanceled) {
            continuation.cancel()
        } else {
            continuation.resume(task.result)
        }
    }
}
