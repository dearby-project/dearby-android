package io.wid.dearby.views.receivedcard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.card.CARD_MEMO_LIMIT
import io.wid.dearby.entities.card.Card
import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.entities.card.MeetingPlace
import io.wid.dearby.entities.card.ReceivedCard
import io.wid.dearby.entities.card.meetingPlace
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.DetailState
import io.wid.dearby.shared.lib.isUuid
import io.wid.dearby.shared.lib.load
import io.wid.dearby.shared.lib.takeCodePoints
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 화면이 한 번 알리고 비우는 말 */
enum class ReceivedNotice {
    MemoSaved,
    MemoFailed,
    PlaceFailed,
    PlaceNotParticipated,
    RemoveFailed,

    /** "○○님에게 명함을 줬어요" */
    Gave,

    /** "건넨 명함을 바꿨어요" */
    GivenChanged,

    /** "건넨 명함을 거뒀어요" */
    GivenRevoked,
    GiveFailed,
    GiveCardMissing,
    GiveRateLimited,

    /** 내가 차단한 사람이다(409 `USER_BLOCKED`, 서버 block.md) */
    GiveBlocked,
    RevokeFailed,
}

data class ReceivedCardUiState(
    /** 메모 초안. 저장한 값과 다르면 "메모 저장"이 켜진다 */
    val memo: String = "",
    /** 메모 · 만난 곳을 고치거나 빼는 요청이 가는 중 */
    val busy: Boolean = false,
    /** 만난 곳으로 붙일 수 있는 활동(내가 참가한 활동). 아직 받지 않았으면 null */
    val places: List<MeetingPlace>? = null,
    val notice: ReceivedNotice? = null,
    /** 받은 명함에서 뺐다: 화면을 닫는다 */
    val removed: Boolean = false,
    /** 내 명함 목록(줄 명함 고르기 · `바꾸기`를 보일지). 아직 받지 않았으면 null */
    val myCards: List<Card>? = null,
    /** "나도 명함 주기"로 나갈 명함: 서버가 먼저 골라 둘 명함이고, 고르기 시트에서 바꾸면 그 명함이다. 모르면 null */
    val cardToGive: Card? = null,
)

/**
 * 받은 명함 하나: 건네받은 항목 보기, 나도 명함 주기 · 건넨 명함 바꾸기 · 거두기, 본인만 보는 메모(300자), 만난 곳 바꾸기, 빼기
 */
class ReceivedCardViewModel(
    private val id: String,
    private val api: CardApi,
    private val myActivities: MyActivityApi,
) : ViewModel() {
    private val _card = MutableStateFlow<DetailState<ReceivedCard>>(DetailState.Loading)
    val card: StateFlow<DetailState<ReceivedCard>> = _card.asStateFlow()

    private val _ui = MutableStateFlow(ReceivedCardUiState())
    val ui: StateFlow<ReceivedCardUiState> = _ui.asStateFlow()

    // 고르기 시트에서 직접 골랐다(그때만 cardId를 보낸다. 아니면 본문 없이 보내 서버가 고른다)
    private var cardChosen = false

    init {
        load()
    }

    fun load() {
        // id는 링크 · 알림에서도 올 수 있는 믿을 수 없는 입력이다
        if (!isUuid(id)) {
            _card.value = DetailState.NotFound
            return
        }
        viewModelScope.launch {
            val first = _card.value !is DetailState.Loaded
            _card.load { api.received(id) }
            val loaded = (_card.value as? DetailState.Loaded)?.value
            if (first && loaded != null) {
                _ui.update { it.copy(memo = loaded.memo.orEmpty()) }
                loadCardToGive(loaded)
            }
        }
    }

    /** 내 명함 목록. 화면이 보일 때마다 부른다(명함 관리에서 돌아왔을 수 있다). 받지 못하면 모르는 채로 둔다 */
    fun loadMyCards() {
        viewModelScope.launch {
            val cards = runCatching { api.mine() }
                .getOrElse { if (it is CancellationException) throw it else return@launch }
            _ui.update { state ->
                // 골라 둔 명함이 지워졌으면 서버가 다시 고르게 비운다
                val kept = state.cardToGive?.let { give -> cards.find { it.id == give.id } }
                if (kept == null) cardChosen = false
                state.copy(myCards = cards, cardToGive = kept)
            }
            if (_ui.value.cardToGive == null) {
                (_card.value as? DetailState.Loaded)?.value?.let { loadCardToGive(it) }
            }
        }
    }

    // 나갈 명함을 미리 받아 단추 위에 이름을 보인다. 받지 못하면 이름 없이 둔다(누르면 서버가 고른다)
    private fun loadCardToGive(card: ReceivedCard) {
        if (_ui.value.cardToGive != null) return
        viewModelScope.launch {
            val suggested = runCatching { api.suggested(card.activity?.id) }
                .getOrElse { if (it is CancellationException) throw it else return@launch }
            _ui.update { if (it.cardToGive == null) it.copy(cardToGive = suggested) else it }
        }
    }

    /** 고르기 시트에서 고른 명함. 아직 건네지 않았으면 나갈 명함만 바꾸고, 이미 건넸으면 그 명함으로 바꾼다 */
    fun choose(card: Card) {
        cardChosen = true
        _ui.update { it.copy(cardToGive = card) }
        val given = (_card.value as? DetailState.Loaded)?.value?.givenCard
        if (given != null && given.cardId != card.id) give()
    }

    /** 나도 명함 주기 · 건넨 명함 바꾸기(`PUT /v1/received-cards/{id}/given-card`). 응답의 받은 명함에 `givenCard`가 온다 */
    fun give() {
        val before = (_card.value as? DetailState.Loaded)?.value ?: return
        val wasGiven = before.givenCard != null
        val cardId = if (cardChosen) _ui.value.cardToGive?.id else null
        change(ReceivedNotice.GiveFailed) {
            try {
                val updated = api.give(id, cardId)
                _card.value = DetailState.Loaded(updated)
                val notice = if (wasGiven) ReceivedNotice.GivenChanged else ReceivedNotice.Gave
                _ui.update { it.copy(notice = notice) }
            } catch (e: ApiException) {
                when {
                    e.code == "RECEIVED_CARD_NOT_FOUND" -> _card.value = DetailState.NotFound

                    e.code == "CARD_NOT_FOUND" -> {
                        cardChosen = false
                        _ui.update {
                            it.copy(cardToGive = null, notice = ReceivedNotice.GiveCardMissing)
                        }
                        loadMyCards()
                    }

                    e.status == 429 -> _ui.update {
                        it.copy(notice = ReceivedNotice.GiveRateLimited)
                    }

                    // 상대가 나를 차단했으면 서버는 404 RECEIVED_CARD_NOT_FOUND로 답한다(위, 상대가 없는 것처럼)
                    e.code == "USER_BLOCKED" -> _ui.update {
                        it.copy(notice = ReceivedNotice.GiveBlocked)
                    }

                    else -> throw e
                }
            }
        }
    }

    /** 건넨 명함을 거둔다(`DELETE /v1/given-cards/{id}`). 거둔 뒤에는 "나도 명함 주기"가 다시 나온다 */
    fun revokeGiven() {
        val givenId = (_card.value as? DetailState.Loaded)?.value?.givenCard?.id ?: return
        change(ReceivedNotice.RevokeFailed) {
            try {
                api.revokeGiven(givenId)
            } catch (e: ApiException) {
                // 상대가 그 사이 받은 명함을 뺐다: 건넨 기록이 이미 없다
                if (e.status != 404) throw e
            }
            cardChosen = false
            _card.update { state ->
                val card = (state as? DetailState.Loaded)?.value ?: return@update state
                DetailState.Loaded(card.copy(givenCard = null))
            }
            _ui.update { it.copy(notice = ReceivedNotice.GivenRevoked) }
            // 상대가 그 사이 프로필을 바꿨을 수 있어 다시 받는다
            _card.load { api.received(id) }
        }
    }

    /** 줄바꿈은 두고 다른 제어 문자는 빼며 300자(유니코드 문자)까지 */
    fun onMemoChange(text: String) {
        val cleaned = text.replace("\r\n", "\n")
            .filter { it == '\n' || !Character.isISOControl(it) }
            .takeCodePoints(CARD_MEMO_LIMIT)
        _ui.update { it.copy(memo = cleaned) }
    }

    fun saveMemo() = change(ReceivedNotice.MemoFailed) {
        val saved = api.setMemo(id, _ui.value.memo.trim())
        _card.value = DetailState.Loaded(saved)
        _ui.update { it.copy(memo = saved.memo.orEmpty(), notice = ReceivedNotice.MemoSaved) }
    }

    /** 만난 곳 고르기를 열 때 내가 참가한 활동(참여 중 · 지난 활동)을 받는다 */
    fun loadPlaces() {
        if (_ui.value.places != null) return
        viewModelScope.launch {
            val activities = runCatching { myActivities.forProfile() }
                .getOrElse { if (it is CancellationException) throw it else null }
            val places = activities?.let { all ->
                (all.participatingActivities + all.pastActivities).map { it.meetingPlace() }
            }
            _ui.update { it.copy(places = places ?: emptyList()) }
        }
    }

    /** 만난 활동을 붙이거나(null이면 뗀다) 바꾼다. 받은 사람의 기록이라 건넨 사람에게 보이지 않는다 */
    fun setPlace(activityId: String?) = change(ReceivedNotice.PlaceFailed) {
        try {
            _card.value = DetailState.Loaded(api.setMetActivity(id, activityId))
        } catch (e: ApiException) {
            if (e.code != "MET_ACTIVITY_NOT_PARTICIPATED") throw e
            _ui.update { it.copy(notice = ReceivedNotice.PlaceNotParticipated) }
        }
    }

    fun remove() = change(ReceivedNotice.RemoveFailed) {
        api.removeReceived(id)
        _ui.update { it.copy(removed = true) }
    }

    fun noticeShown() = _ui.update { it.copy(notice = null) }

    // 한 번에 하나만 보낸다. 실패하면 [failure]를 알린다
    private fun change(failure: ReceivedNotice, block: suspend () -> Unit) {
        if (_ui.value.busy) return
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _ui.update { it.copy(notice = failure) }
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }
}
