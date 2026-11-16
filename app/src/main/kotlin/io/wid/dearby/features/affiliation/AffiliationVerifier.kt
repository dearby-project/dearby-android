package io.wid.dearby.features.affiliation

import io.wid.dearby.entities.affiliation.Affiliation
import io.wid.dearby.entities.affiliation.AffiliationApi
import io.wid.dearby.entities.session.SessionState
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.EmailLinkAuth
import io.wid.dearby.shared.lib.EmailLinkSession
import io.wid.dearby.shared.lib.FirebaseEmailLink
import io.wid.dearby.shared.storage.SecureStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException

/** 인증 메일을 보낸 소속(이 기기에 1시간 둔다). 링크를 열 때 그 주소로 로그인해야 하고, 보낸 계정 · 기기에서 열었다는 뜻이기도 하다 */
@Serializable
data class PendingAffiliation(
    val email: String,
    val organizationId: String,
    val organizationName: String,
    val userId: String,
    /** 보낸 시각(1970년부터의 초) */
    val sentAt: Long,
)

/** 소속 인증이 끝나지 못한 까닭. 화면이 문장으로 바꾼다 */
enum class AffiliationFailure {
    /** 서버(503 `EMAIL_VERIFICATION_DISABLED`)나 이 빌드(Firebase 설정 없음)가 인증을 받지 않는다 */
    Disabled,

    /** 인증한 주소의 도메인이 그 조직 · 상위 조직의 홈페이지 도메인이 아니다 */
    DomainMismatch,

    /** 그 조직과 상위 조직 어디에도 도메인이 없다(메일로 확인할 수 없는 조직) */
    NoDomain,

    /** 최하위 조직이 아니다 */
    NotLeaf,

    /** 동아리는 메일이 아니라 참가 기록으로 소속이 생긴다 */
    Club,

    /** 링크가 만료됐거나 이미 쓰였다(서버의 토큰 오류 포함) */
    LinkExpired,

    /** 이 기기 · 이 계정에서 보낸 링크가 아니다(또는 1시간이 지났다) */
    WrongDevice,

    /** 하루 인증 횟수를 넘었다(429) */
    RateLimited,

    /** 메일 주소가 맞지 않다 */
    InvalidEmail,

    /** 연결 실패 · 502: 같은 인증으로 다시 보낼 수 있다([AffiliationVerifier.retry]) */
    Network,

    Unknown,
}

sealed interface AffiliationFlow {
    data object Idle : AffiliationFlow

    data object Sending : AffiliationFlow

    /** 메일을 보냈다. 링크를 이 기기에서 열면 [AffiliationVerifier.complete]로 끝난다 */
    data class Sent(val pending: PendingAffiliation) : AffiliationFlow

    data object Completing : AffiliationFlow

    /**
     * 이 기기에 보낸 기록이 없는 링크(웹에서 보낸 메일을 휴대폰에서 열었다): 링크의 `organizationId`로 이어 가려면 메일을 받은 주소가
     * 필요하다(Firebase가 그 주소로 로그인한다). 화면이 주소를 받아 [AffiliationVerifier.completeWithEmail]로 넘긴다
     */
    data class NeedEmail(val link: String, val organizationId: String) : AffiliationFlow

    data class Done(val affiliation: Affiliation) : AffiliationFlow

    data class Failed(val failure: AffiliationFailure, val pending: PendingAffiliation?) :
        AffiliationFlow
}

/**
 * 소속 인증(서버 affiliation.md "소속(기관 이메일 인증)", 계약 02 "소속" [미정 D-16]): 조직을 고르고 기관 주소로 Firebase 이메일 링크를
 * 보낸다 → 메일의 링크(앱 링크 `…/verify-affiliation`)를 이 기기에서 열면 그 주소로 Firebase에 로그인해 ID 토큰을 받고
 * `POST /v1/affiliations {organizationId, idToken}` → Firebase 사용자를 지우고 로그아웃한다. 프로필 이메일 인증(웹 contact-verification.md)과
 * 같은 흐름이고, 보낸 주소 · 조직 · 계정 · 시각을 이 기기에 1시간 둔다(Firebase 문서의 권장, 다른 계정이 연 링크를 잇지 않게).
 * 한 번에 한 인증만 돈다
 */
class AffiliationVerifier(
    private val api: AffiliationApi,
    private val emailLink: EmailLinkAuth,
    private val storage: SecureStorage,
    private val session: StateFlow<SessionState>,
    private val continueUrl: String,
    private val now: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    private val _flow = MutableStateFlow<AffiliationFlow>(AffiliationFlow.Idle)
    val flow: StateFlow<AffiliationFlow> = _flow.asStateFlow()

    // 서버에 보내지 못한(연결 실패) 인증. 같은 토큰으로 다시 보낸다(링크는 이미 쓰였다)
    private var unsent: Pair<PendingAffiliation, EmailLinkSession>? = null

    /** 이 빌드가 인증을 할 수 있는지(Firebase 설정). false면 화면은 "지금은 소속 인증을 할 수 없어요" */
    val available: Boolean get() = emailLink.available

    /** 화면이 열릴 때: 이 계정이 보낸 메일이 1시간 안이면 보낸 상태로 되돌린다 */
    fun restore() {
        if (_flow.value !is AffiliationFlow.Idle) return
        pending()?.let { _flow.value = AffiliationFlow.Sent(it) }
    }

    /** [organizationId] 조직을 [email]로 인증하는 링크를 보낸다(다시 보내기도 같다) */
    suspend fun start(organizationId: String, organizationName: String, email: String) {
        val userId = (session.value as? SessionState.SignedIn)?.userId ?: return
        if (!emailLink.available) {
            _flow.value = AffiliationFlow.Failed(AffiliationFailure.Disabled, null)
            return
        }
        _flow.value = AffiliationFlow.Sending
        val pending =
            PendingAffiliation(email.trim(), organizationId, organizationName, userId, now())
        try {
            // 돌아올 주소에 조직을 싣는다(웹과 같다): 이 기기에 기록이 없어도 링크만으로 조직을 안다
            emailLink.send(pending.email, "$continueUrl?organizationId=$organizationId")
            storage.write(KEY, Json.encodeToString(PendingAffiliation.serializer(), pending))
            _flow.value = AffiliationFlow.Sent(pending)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _flow.value = AffiliationFlow.Failed(firebaseFailure(e), null)
        }
    }

    /** 메일의 링크를 열었다. 이 기기 · 이 계정이 보낸 링크면 바로 이어 간다 */
    suspend fun complete(link: String) {
        if (_flow.value is AffiliationFlow.Completing) return
        if (!emailLink.available) {
            _flow.value = AffiliationFlow.Failed(AffiliationFailure.Disabled, null)
            return
        }
        if (!emailLink.isLink(link)) {
            _flow.value = AffiliationFlow.Failed(AffiliationFailure.LinkExpired, null)
            return
        }
        // 링크의 조직(`?organizationId=`)이 있으면 그 조직으로, 없으면 이 기기가 기억한 조직으로 잇는다
        val linkOrganization = OrganizationParam.find(link)?.groupValues?.get(1)
        val stored = pending()
        val pending = stored?.let { saved ->
            linkOrganization?.takeIf { it != saved.organizationId }
                ?.let { saved.copy(organizationId = it, organizationName = "") } ?: saved
        }
        if (pending == null) {
            _flow.value = if (linkOrganization != null) {
                AffiliationFlow.NeedEmail(link, linkOrganization)
            } else {
                AffiliationFlow.Failed(AffiliationFailure.WrongDevice, null)
            }
            return
        }
        signInAndSubmit(pending, link)
    }

    /** 이 기기에 보낸 기록이 없는 링크를 메일을 받은 [email]로 잇는다([AffiliationFlow.NeedEmail]) */
    suspend fun completeWithEmail(email: String) {
        val need = _flow.value as? AffiliationFlow.NeedEmail ?: return
        val userId = (session.value as? SessionState.SignedIn)?.userId ?: return
        signInAndSubmit(
            PendingAffiliation(email.trim(), need.organizationId, "", userId, now()),
            need.link,
        )
    }

    private suspend fun signInAndSubmit(pending: PendingAffiliation, link: String) {
        _flow.value = AffiliationFlow.Completing
        val signedIn = try {
            emailLink.signIn(pending.email, link)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _flow.value = AffiliationFlow.Failed(firebaseFailure(e), pending)
            return
        }
        submit(pending, signedIn)
    }

    /** 연결 실패로 보내지 못한 인증을 다시 보낸다 */
    suspend fun retry() {
        val (pending, signedIn) = unsent ?: return
        _flow.value = AffiliationFlow.Completing
        submit(pending, signedIn)
    }

    /** 보낸 메일을 잊고 처음으로 돌아간다 */
    suspend fun cancel() {
        storage.write(KEY, null)
        unsent?.second?.dispose?.invoke()
        unsent = null
        _flow.value = AffiliationFlow.Idle
    }

    /** 끝난 상태(성공 · 실패)를 화면이 보였다 */
    fun shown() {
        val current = _flow.value
        if (current is AffiliationFlow.Done || current is AffiliationFlow.Failed) {
            _flow.value = pending()?.let { AffiliationFlow.Sent(it) } ?: AffiliationFlow.Idle
        }
    }

    private suspend fun submit(pending: PendingAffiliation, signedIn: EmailLinkSession) {
        try {
            val affiliation = api.verify(pending.organizationId, signedIn.token)
            finish(signedIn)
            _flow.value = AffiliationFlow.Done(affiliation)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val failure = serverFailure(e)
            if (failure == AffiliationFailure.Network) {
                unsent = pending to signedIn
            } else {
                // 처음부터 다시 해야 하는 오류: 링크는 쓰였고 보낸 주소도 다시 쓸 수 없다
                finish(signedIn)
            }
            _flow.value = AffiliationFlow.Failed(failure, pending)
        }
    }

    private suspend fun finish(signedIn: EmailLinkSession) {
        unsent = null
        storage.write(KEY, null)
        signedIn.dispose()
    }

    // 이 계정이 1시간 안에 보낸 것만
    private fun pending(): PendingAffiliation? {
        val userId = (session.value as? SessionState.SignedIn)?.userId ?: return null
        val stored = storage.read(KEY) ?: return null
        val pending = runCatching {
            Json.decodeFromString(PendingAffiliation.serializer(), stored)
        }.getOrNull()
        return pending?.takeIf { it.userId == userId && now() - it.sentAt < PENDING_SECONDS }
    }

    private fun firebaseFailure(error: Exception): AffiliationFailure =
        when (FirebaseEmailLink.errorCode(error)) {
            "ERROR_INVALID_ACTION_CODE", "ERROR_EXPIRED_ACTION_CODE" ->
                AffiliationFailure.LinkExpired

            "ERROR_INVALID_EMAIL" -> AffiliationFailure.InvalidEmail

            "ERROR_OPERATION_NOT_ALLOWED" -> AffiliationFailure.Disabled

            "ERROR_TOO_MANY_REQUESTS" -> AffiliationFailure.RateLimited

            null -> if (error is IOException) {
                AffiliationFailure.Network
            } else {
                AffiliationFailure.Unknown
            }

            else -> if (error.javaClass.simpleName.contains("Network")) {
                AffiliationFailure.Network
            } else {
                AffiliationFailure.Unknown
            }
        }

    private fun serverFailure(error: Exception): AffiliationFailure {
        if (error is IOException) return AffiliationFailure.Network
        val api = error as? ApiException ?: return AffiliationFailure.Unknown
        return when {
            api.code == AffiliationApi.DISABLED || api.status == 503 -> AffiliationFailure.Disabled
            api.code == "EMAIL_DOMAIN_MISMATCH" -> AffiliationFailure.DomainMismatch
            api.code == "ORGANIZATION_HAS_NO_DOMAIN" -> AffiliationFailure.NoDomain
            api.code == "ORGANIZATION_NOT_LEAF" -> AffiliationFailure.NotLeaf
            api.code == "CLUB_USES_PARTICIPATION" -> AffiliationFailure.Club
            api.code?.startsWith("EMAIL_TOKEN_") == true -> AffiliationFailure.LinkExpired
            api.status == 429 -> AffiliationFailure.RateLimited
            api.status == 502 -> AffiliationFailure.Network
            else -> AffiliationFailure.Unknown
        }
    }

    companion object {
        private const val KEY = "affiliation_pending"
        private const val PENDING_SECONDS = 60 * 60L
        private val OrganizationParam =
            Regex("""[?&]organizationId=([0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12})""")

        /** 메일 링크가 돌아오는 웹 경로(앱 링크로 이 앱이 받는다) */
        const val RETURN_PATH = "/verify-affiliation"
    }
}
