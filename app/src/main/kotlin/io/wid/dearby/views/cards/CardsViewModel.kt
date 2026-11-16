package io.wid.dearby.views.cards

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.card.Card
import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.entities.card.CardPerson
import io.wid.dearby.entities.card.ExchangeCodeStatus
import io.wid.dearby.entities.card.ExchangeQr
import io.wid.dearby.entities.card.MeetingPlace
import io.wid.dearby.entities.card.ReceivedCard
import io.wid.dearby.entities.card.meetingPlace
import io.wid.dearby.entities.card.ongoingToday
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.shared.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.time.Instant
import java.time.OffsetDateTime

/** 내 QR의 지금 모습 */
enum class QrPhase {
    /** 명함을 고르거나 새 코드를 받는 중 */
    Loading,

    /** 코드가 떠 있다 */
    Ready,

    /** 새 코드를 받지 못했다(통신 끊김 등). "새로 고침"을 보인다 */
    Failed,

    /** 코드를 너무 자주 만들었다(429). 잠시 뒤 "새로 고침" */
    RateLimited,
}

/**
 * 내 QR이 찍혀 상대가 내 명함을 받았다. [person]은 찍은 사람(그 사이 탈퇴했거나 게스트면 null), [guest]는 가입하지 않은 사람이
 * 웹에서 받은 것이다. [receivedCardId]는 그 사람에게서 받은 명함(전에 받은 사이면 처음부터 있다)이고, [gaveBack]은 찍힌 뒤에
 * 그 사람이 "나도 명함 주기"를 해서 받은 명함이 새로 생겼다는 뜻이다
 */
data class Redeemed(
    val person: CardPerson?,
    val receivedCardId: String?,
    val givenCardId: String?,
    val guest: Boolean = false,
    val gaveBack: Boolean = false,
    val revoking: Boolean = false,
    val revoked: Boolean = false,
    val revokeFailed: Boolean = false,
)

data class QrUiState(
    val phase: QrPhase = QrPhase.Loading,
    val cards: List<Card> = emptyList(),
    /** 건넬 명함. 마지막으로 건넨 명함이 먼저 골라져 있다 */
    val card: Card? = null,
    val places: List<MeetingPlace> = emptyList(),
    /** 만난 곳으로 남길 활동. null이면 날짜만 남는다 */
    val place: MeetingPlace? = null,
    /** QR에 넣을 주소 */
    val qrText: String? = null,
    /** 이 코드가 끝나는 때(`SystemClock.elapsedRealtime` 기준 밀리초) */
    val deadline: Long? = null,
    val redeemed: Redeemed? = null,
)

enum class ExchangeFailure { InvalidCode, Self, NoProfile, RateLimited, Network, Generic }

/**
 * 찍기: 읽은 코드로 바로 받는다(고르거나 확인하는 단계가 없다). [receiving]이면 받는 요청이 가는 중이라 카메라를 멈춘다.
 * [failure]는 카메라 아래에 남는 실패 까닭이고 [failureId]가 바뀔 때마다 토스트로도 한 번 알린다
 */
data class ScanUiState(
    val receiving: Boolean = false,
    val failure: ExchangeFailure? = null,
    val failureId: Int = 0,
    /** Dearby 명함 QR이 아닌 것을 찍었다(잠깐 알린다) */
    val foreign: Boolean = false,
    /** 받은 명함. 화면이 열고 [CardsViewModel.exchangedHandled]로 비운다 */
    val exchanged: ReceivedCard? = null,
)

data class ReceivedUiState(
    val loading: Boolean = true,
    val items: List<ReceivedCard> = emptyList(),
    val error: Throwable? = null,
)

/**
 * 명함 탭: 내 QR의 일회용 코드(계약 "QR 교환"), 찍어서 상대의 명함 받기, 받은 명함 목록.
 * 코드는 탭이 보이고 "내 QR"일 때([show] ~ [hide])에만 만든다. 60초마다, 찍힐 때마다, 명함이나 만난 곳을 바꿀 때마다 새 코드를 받고
 * 숨으면 안 쓴 코드를 끈다. 코드 값은 로그에 남기지 않는다
 */
class CardsViewModel(
    private val api: CardApi,
    private val myActivities: MyActivityApi,
    private val webOrigin: String,
    private val elapsed: () -> Long = SystemClock::elapsedRealtime,
) : ViewModel() {
    private val _qr = MutableStateFlow(QrUiState())
    val qr: StateFlow<QrUiState> = _qr.asStateFlow()

    private val _scan = MutableStateFlow(ScanUiState())
    val scan: StateFlow<ScanUiState> = _scan.asStateFlow()

    private val _received = MutableStateFlow(ReceivedUiState())
    val received: StateFlow<ReceivedUiState> = _received.asStateFlow()

    private var visible = false
    private var session: Job? = null
    private var revoke: Job? = null
    private var receivedLoad: Job? = null
    private var gaveBackWatch: Job? = null

    // 탭이 맨 앞에 있는가(찍힌 사람이 명함을 줬는지 받은 명함 목록을 다시 읽는 것은 이때만 한다)
    private var resumed = false

    // 이미 실패한 코드는 같은 QR이 카메라에 계속 보여도 다시 보내지 않는다(틀린 코드를 10번 넣으면 서버가 10분 동안 막는다).
    // 코드 값이라 메모리에만 둔다
    private val failedCodes = mutableSetOf<String>()

    // 횟수 제한(429)에 걸리면 이때(elapsed 기준)까지 읽지 않는다
    private var blockedUntil = 0L

    // 명함 목록 · 만난 곳 후보 · 먼저 골라 둘 명함은 한 번만 받는다
    private val preparing = Mutex()
    private var prepared = false

    // 사용자가 명함을 직접 골랐으면 만난 곳을 바꿔도 그 명함을 지킨다
    private var cardPicked = false

    /** 내 QR이 보이기 시작했다 */
    fun show() {
        visible = true
        if (session?.isActive != true) start()
    }

    /** 내 QR이 가려졌다(다른 탭 · 찍기 · 앱이 뒤로 감). 안 쓴 코드를 그 자리에서 끈다 */
    fun hide() {
        if (!visible) return
        visible = false
        session?.cancel()
        val hadCode = _qr.value.qrText != null
        _qr.update { it.copy(phase = QrPhase.Loading, qrText = null, deadline = null) }
        if (hadCode) {
            val before = revoke
            revoke = viewModelScope.launch {
                before?.join()
                runCatching { api.revokeCode() }
            }
        }
    }

    /** "새로 고침" */
    fun refresh() {
        // 고른 명함이 다른 기기에서 지워졌을 수도 있어 명함과 만난 곳부터 다시 받는다
        prepared = false
        cardPicked = false
        if (visible) start()
    }

    fun selectCard(card: Card) {
        cardPicked = true
        if (_qr.value.card?.id == card.id) return
        _qr.update { it.copy(card = card) }
        if (visible) start()
    }

    fun selectPlace(place: MeetingPlace?) {
        if (_qr.value.place == place) return
        _qr.update { it.copy(place = place) }
        if (!visible) return
        session?.cancel()
        session = viewModelScope.launch {
            // 활동마다 마지막에 건넨 명함을 먼저 고른다(직접 고른 명함이 있으면 그대로)
            if (!cardPicked) {
                runCatching { api.suggested(place?.activityId) }.getOrNull()?.let { suggested ->
                    _qr.update { state ->
                        state.copy(card = state.cards.find { it.id == suggested.id } ?: suggested)
                    }
                }
            }
            run()
        }
    }

    /** 명함 관리에서 돌아왔을 때: 이름 · 장수가 달라졌을 수 있어 목록을 다시 받는다 */
    fun reloadCards() {
        if (!prepared) return
        viewModelScope.launch {
            val cards = runCatching { api.mine() }.getOrNull() ?: return@launch
            val before = _qr.value.card
            val kept = cards.find { it.id == before?.id }
            _qr.update { it.copy(cards = cards, card = kept ?: cards.firstOrNull()) }
            // 고른 명함이 지워졌으면 그 코드도 서버에서 없어졌다
            if (kept == null && visible) start()
        }
    }

    fun dismissRedeemed() {
        gaveBackWatch?.cancel()
        _qr.update { it.copy(redeemed = null) }
    }

    /** 탭이 맨 앞에 왔다 · 가려졌다 */
    fun setResumed(value: Boolean) {
        resumed = value
    }

    /** 모르는 사람이 찍었을 때 그 자리에서 건넨 명함을 거둔다 */
    fun revokeRedeemed() {
        val redeemed = _qr.value.redeemed ?: return
        val id = redeemed.givenCardId ?: return
        if (redeemed.revoking) return
        _qr.update { it.copy(redeemed = redeemed.copy(revoking = true, revokeFailed = false)) }
        viewModelScope.launch {
            val done = runCatching { api.revokeGiven(id) }.isSuccess
            _qr.update { state ->
                val now = state.redeemed?.takeIf { it.givenCardId == id } ?: return@update state
                state.copy(
                    redeemed = now.copy(revoking = false, revoked = done, revokeFailed = !done),
                )
            }
        }
    }

    /** 받은 명함 목록을 다시 받는다. [quiet]면 받는 동안의 표시 없이 바꾼다(찍힌 뒤 몇 초마다 다시 읽을 때) */
    fun loadReceived(quiet: Boolean = false) {
        receivedLoad?.cancel()
        receivedLoad = viewModelScope.launch {
            if (!quiet) _received.update { it.copy(loading = true, error = null) }
            try {
                val items = api.received()
                _received.value = ReceivedUiState(loading = false, items = items)
                noteReceived(items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 받아 둔 목록은 남긴다
                if (!quiet) _received.update { it.copy(loading = false, error = e) }
            }
        }
    }

    /**
     * 카메라가 QR 하나를 읽었다. 이 빌드의 명함 QR이면 그 자리에서 받는다. 받는 중이거나, 이미 실패한 코드이거나,
     * 횟수 제한으로 쉬는 동안은 무시한다
     */
    fun onScanned(text: String) {
        val now = _scan.value
        if (now.receiving || now.exchanged != null) return
        val code = ExchangeQr.codeFrom(text, webOrigin)
        if (code == null) {
            _scan.update { it.copy(foreign = true) }
            return
        }
        receive(code)
    }

    /** 앱 링크로 받은 코드(이미 코어가 모양을 확인했다). 찍은 것과 같이 바로 받는다 */
    fun receiveCode(code: String) = receive(code)

    fun foreignShown() = _scan.update { it.copy(foreign = false) }

    fun exchangedHandled() {
        _scan.value = ScanUiState()
    }

    /** QR을 띄운 사람의 명함을 받는다(`POST /v1/card-exchanges` `{code}`). 내 명함은 건네지지 않는다 */
    private fun receive(code: String) {
        val now = _scan.value
        if (now.receiving || code in failedCodes || elapsed() < blockedUntil) return
        _scan.value = now.copy(receiving = true, failure = null, foreign = false)
        viewModelScope.launch {
            try {
                val card = api.exchange(code)
                _scan.value = ScanUiState(exchanged = card)
                loadReceived()
            } catch (e: CancellationException) {
                _scan.update { it.copy(receiving = false) }
                throw e
            } catch (e: Exception) {
                val failure = e.toExchangeFailure()
                when (failure) {
                    // 못 쓰는 코드 · 내 코드는 다시 보내도 같다. 프로필 없음 · 통신 끊김은 코드가 남아 다시 보낼 수 있다
                    ExchangeFailure.InvalidCode, ExchangeFailure.Self -> failedCodes += code

                    ExchangeFailure.RateLimited -> blockedUntil = elapsed() + RATE_LIMIT_PAUSE

                    else -> Unit
                }
                _scan.update {
                    it.copy(receiving = false, failure = failure, failureId = it.failureId + 1)
                }
            }
        }
    }

    // 찍힌 순간에는 그 사람에게서 받은 명함이 없었는데 목록에 그 사람이 생겼다: "나도 명함 주기"를 했다
    private fun noteReceived(items: List<ReceivedCard>) {
        val redeemed = _qr.value.redeemed ?: return
        if (redeemed.receivedCardId != null) return
        val handle = redeemed.person?.handle ?: return
        val card = items.firstOrNull { it.profile.handle == handle } ?: return
        gaveBackWatch?.cancel()
        _qr.update { state ->
            val current = state.redeemed?.takeIf { it.person?.handle == handle }
                ?: return@update state
            state.copy(redeemed = current.copy(receivedCardId = card.id, gaveBack = true))
        }
    }

    // 찍힌 알림이 떠 있는 동안 몇 초마다 받은 명함 목록을 다시 읽어 그 사람이 명함을 줬는지 본다
    // (새 코드로 바뀐 뒤에는 코드 상태로 알 수 없다)
    private fun watchGaveBack() {
        gaveBackWatch?.cancel()
        val redeemed = _qr.value.redeemed ?: return
        if (redeemed.receivedCardId != null || redeemed.person == null) return
        gaveBackWatch = viewModelScope.launch {
            while (true) {
                delay(GAVE_BACK_INTERVAL)
                if (resumed) loadReceived(quiet = true)
            }
        }
    }

    private fun start() {
        session?.cancel()
        session = viewModelScope.launch { run() }
    }

    private suspend fun run() {
        _qr.update { it.copy(phase = QrPhase.Loading, qrText = null, deadline = null) }
        try {
            // 앞서 숨으며 보낸 끄기 요청이 새 코드를 끄지 않게 끝난 뒤에 받는다
            revoke?.join()
            prepare()
            while (true) {
                issue()
                watch()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val limited = e is ApiException && e.status == 429
            _qr.update {
                it.copy(
                    phase = if (limited) QrPhase.RateLimited else QrPhase.Failed,
                    qrText = null,
                    deadline = null,
                )
            }
        }
    }

    private suspend fun prepare() = preparing.withLock {
        if (prepared) return@withLock
        // 만난 곳 후보(참여 중인 활동)는 받지 못해도 QR은 띄운다(날짜만 남는다)
        val participating = runCatching { myActivities.forProfile().participating }
            .getOrElse { if (it is CancellationException) throw it else emptyList() }
        val ongoing = participating.ongoingToday(Instant.now())
        // 오늘 진행 중인 활동이 하나면 그 활동이 만난 곳이다. 여럿이면 화면에서 고른다
        val place = ongoing.singleOrNull()?.meetingPlace()
        val cards = api.mine()
        val suggested = api.suggested(place?.activityId)
        _qr.update {
            it.copy(
                cards = cards,
                card = cards.find { card -> card.id == suggested.id } ?: suggested,
                places = participating.map { mine -> mine.meetingPlace() },
                place = place,
            )
        }
        prepared = true
    }

    private suspend fun issue() {
        val state = _qr.value
        val code = api.createCode(state.card?.id, state.place?.activityId)
        // 남은 시간은 서버의 끝나는 시각에서 구하되 기기 시계가 틀려도 0~60초를 벗어나지 않게 한다
        val left = runCatching {
            OffsetDateTime.parse(code.expiresAt).toInstant().toEpochMilli() -
                System.currentTimeMillis()
        }.getOrDefault(CODE_LIFETIME).coerceIn(MIN_LIFETIME, CODE_LIFETIME)
        _qr.update {
            it.copy(
                phase = QrPhase.Ready,
                qrText = ExchangeQr.url(webOrigin, code.code),
                deadline = elapsed() + left,
            )
        }
    }

    // 코드가 찍히거나 끝날 때까지 가끔 상태를 묻는다. 돌아오면 새 코드를 받는다
    private suspend fun watch() {
        val deadline = _qr.value.deadline ?: return
        while (true) {
            val left = deadline - elapsed()
            delay(left.coerceIn(0, POLL_INTERVAL))
            val status = try {
                api.codeStatus()
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                null
            } catch (_: ApiException) {
                null
            }
            when {
                status?.status == ExchangeCodeStatus.USED -> {
                    _qr.update {
                        it.copy(
                            redeemed = Redeemed(
                                person = status.redeemedBy,
                                receivedCardId = status.receivedCardId,
                                givenCardId = status.givenCardId,
                                guest = status.redeemedByGuest,
                            ),
                        )
                    }
                    loadReceived()
                    watchGaveBack()
                    return
                }

                // 지났거나 꺼졌으면 새로 받는다. 묻지 못했으면(null) 끝나는 때까지 그대로 둔다
                status != null && status.status != ExchangeCodeStatus.ACTIVE -> return

                left <= 0 -> return
            }
        }
    }

    private fun Exception.toExchangeFailure(): ExchangeFailure = when {
        this is IOException -> ExchangeFailure.Network
        this !is ApiException -> ExchangeFailure.Generic
        code == "CARD_EXCHANGE_CODE_INVALID" -> ExchangeFailure.InvalidCode
        code == "CARD_EXCHANGE_SELF" -> ExchangeFailure.Self
        code == "PROFILE_NOT_FOUND" -> ExchangeFailure.NoProfile
        status == 429 -> ExchangeFailure.RateLimited
        else -> ExchangeFailure.Generic
    }

    private companion object {
        const val CODE_LIFETIME = 60_000L
        const val MIN_LIFETIME = 5_000L
        const val POLL_INTERVAL = 2_000L
        const val GAVE_BACK_INTERVAL = 5_000L

        // 429의 Retry-After를 읽지 않고 1분 쉰다(iOS와 같다)
        const val RATE_LIMIT_PAUSE = 60_000L
    }
}
