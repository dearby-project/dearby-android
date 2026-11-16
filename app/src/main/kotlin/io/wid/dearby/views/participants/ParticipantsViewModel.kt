package io.wid.dearby.views.participants

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.R
import io.wid.dearby.entities.card.Card
import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.entities.contactshare.ContactShareApi
import io.wid.dearby.entities.contactshare.MyContactShare
import io.wid.dearby.entities.contactshare.Participant
import io.wid.dearby.shared.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class ParticipantsState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val me: MyContactShare? = null,
    val items: List<Participant> = emptyList(),
    val cards: List<Card> = emptyList(),
    /** 먼저 골라 둘 명함(이 활동에서 마지막으로 건넨 명함 → … → 기본 명함) */
    val suggested: Card? = null,
    val busy: Set<String> = emptySet(),
    /** 처음 들어왔고 아직 나를 보이지 않았으면 켤지 묻는다(한 번) */
    val askShow: Boolean = false,
    @StringRes val message: Int? = null,
    val messageArg: String? = null,
)

/**
 * 참가자 목록(서버 contact-share.md, 계약 02 "참가자 목록에서 공유"): 내 공유 상태를 받고, 나도 켰으면 목록을 받는다(서로 켠 사람끼리만).
 * 처음 들어와 아직 꺼져 있으면 켤지 묻는다. 줄마다 명함 주기(`POST …/card-gifts`, 먼저 골라 둘 명함이 기본)와 바꾸기 · 거두기
 */
class ParticipantsViewModel(
    private val activityId: String,
    private val api: ContactShareApi,
    private val cards: CardApi,
) : ViewModel() {
    private val _state = MutableStateFlow(ParticipantsState())
    val state: StateFlow<ParticipantsState> = _state.asStateFlow()
    private var asked = false

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = it.me == null, failed = false) }
            try {
                val me = api.mine(activityId)
                val items = if (me.shown && !me.closed) api.list(activityId) else emptyList()
                val myCards = runCatching { cards.mine() }.getOrDefault(emptyList())
                val suggested = runCatching { cards.suggested(activityId) }.getOrNull()
                val ask = !asked && me.shouldAsk
                asked = true
                _state.update {
                    it.copy(
                        loading = false,
                        me = me,
                        items = items,
                        cards = myCards,
                        suggested = suggested,
                        askShow = it.askShow || ask,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(loading = false, failed = it.me == null) }
            }
        }
    }

    fun askShown() = _state.update { it.copy(askShow = false) }

    /** 묻기를 "나중에"로 닫았다: 서버에 물었다고 남긴다(실패해도 이 화면에서는 다시 묻지 않는다) */
    fun markAsked() {
        if (_state.value.me?.asked == true) return
        viewModelScope.launch {
            runCatching { api.markAsked(activityId) }.getOrNull()?.let { me ->
                _state.update { it.copy(me = me) }
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null, messageArg = null) }

    /** 목록에 나 보이기를 켜거나 끈다 */
    fun setShown(on: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(busy = it.busy + ME) }
            try {
                val me = api.setShown(activityId, on)
                val items = if (me.shown && !me.closed) api.list(activityId) else emptyList()
                _state.update { it.copy(me = me, items = items) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(message = failureText(e)) }
            } finally {
                _state.update { it.copy(busy = it.busy - ME) }
            }
        }
    }

    /** [participant]에게 [card]를 건넨다(이미 건넸으면 그 명함으로 바꾼다) */
    fun give(participant: Participant, card: Card?) {
        val handle = participant.handle
        val changing = participant.givenCardId != null
        viewModelScope.launch {
            _state.update { it.copy(busy = it.busy + handle) }
            try {
                val row = api.give(activityId, handle, card?.id)
                _state.update { s ->
                    s.copy(
                        items = s.items.map { if (it.handle == handle) row else it },
                        message = givenText(changing),
                        messageArg = participant.name,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(message = failureText(e)) }
            } finally {
                _state.update { it.copy(busy = it.busy - handle) }
            }
        }
    }

    /** 건넨 명함을 거둔다(`DELETE /v1/given-cards/{id}`) */
    fun revoke(participant: Participant) {
        val id = participant.givenCardId ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = it.busy + participant.handle) }
            try {
                cards.revokeGiven(id)
                _state.update { s ->
                    s.copy(
                        items = s.items.map {
                            if (it.handle == participant.handle) it.copy(givenCardId = null) else it
                        },
                        message = R.string.participants_revoked,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(message = failureText(e)) }
            } finally {
                _state.update { it.copy(busy = it.busy - participant.handle) }
            }
        }
    }

    /** 차단한 사람의 줄을 뺀다(서버도 차단한 사이는 서로의 목록에서 뺀다) */
    fun removeBlocked(handle: String) = _state.update { s ->
        s.copy(items = s.items.filterNot { it.handle.equals(handle, true) })
    }

    private companion object {
        const val ME = "@me"

        @StringRes
        fun failureText(error: Exception): Int = when {
            error is IOException -> R.string.stage_record_failed_network

            error is ApiException && error.code == "CONTACT_SHARE_DISABLED" ->
                R.string.participants_disabled

            error is ApiException && error.code == "CONTACT_LIST_CLOSED" ->
                R.string.participants_closed

            error is ApiException && error.code == "NOT_PARTICIPANT" ->
                R.string.participants_not_participant

            error is ApiException && error.code == "CONTACT_SHARE_OFF" ->
                R.string.participants_off

            error is ApiException && error.code == "CONTACT_NOT_IN_LIST" ->
                R.string.participants_not_in_list

            error is ApiException && error.code == "USER_BLOCKED" -> R.string.give_blocked

            error is ApiException && error.status == 429 -> R.string.participants_rate_limited

            else -> R.string.participants_failed
        }
    }
}

private fun givenText(changing: Boolean): Int =
    if (changing) R.string.participants_changed else R.string.participants_given
