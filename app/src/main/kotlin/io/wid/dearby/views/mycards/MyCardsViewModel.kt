package io.wid.dearby.views.mycards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.card.CARD_NAME_LIMIT
import io.wid.dearby.entities.card.Card
import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.entities.card.CardItem
import io.wid.dearby.entities.card.sameAs
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.DetailState
import io.wid.dearby.shared.lib.isUuid
import io.wid.dearby.shared.lib.load
import io.wid.dearby.shared.lib.singleLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/** 내 명함 목록(기본 명함이 맨 앞, 나머지는 만든 순서) */
class MyCardsViewModel(private val api: CardApi) : ViewModel() {
    private val _cards = MutableStateFlow<DetailState<List<Card>>>(DetailState.Loading)
    val cards: StateFlow<DetailState<List<Card>>> = _cards.asStateFlow()

    fun load() {
        viewModelScope.launch { _cards.load { api.mine() } }
    }
}

enum class CardSaveFailure { Limit, ItemGone, Network, Generic }

data class CardEditUiState(
    val name: String = "",
    val items: List<CardItem> = emptyList(),
    val isDefault: Boolean = false,
    val busy: Boolean = false,
    val failure: CardSaveFailure? = null,
    /** 저장했거나 지웠다: 화면을 닫는다 */
    val closed: Boolean = false,
    /** 지우려는 명함을 받은 사람이 있다(409 `CARD_IN_USE`): 다른 명함으로 바꿀지 거둘지 고르게 한다 */
    val inUse: Boolean = false,
)

/**
 * 명함 하나 만들기 · 고치기 · 지우기(서버 card.md). [cardId]가 null이면 새 명함이다. 이름과 담을 항목은 초안이고 "완료"가 한 번에 저장한다.
 * [original]은 연 때의 명함(새 명함이면 null), [others]는 지울 때 옮겨 갈 수 있는 내 다른 명함이다
 */
class CardEditViewModel(private val cardId: String?, private val api: CardApi) : ViewModel() {
    private val _loaded = MutableStateFlow<DetailState<List<Card>>>(DetailState.Loading)

    /** 내 명함 목록을 받은 상태. 고치는 명함이 그 안에 없으면 NotFound다 */
    val loaded: StateFlow<DetailState<List<Card>>> = _loaded.asStateFlow()

    private val _ui = MutableStateFlow(CardEditUiState())
    val ui: StateFlow<CardEditUiState> = _ui.asStateFlow()

    var original: Card? = null
        private set

    val others: List<Card>
        get() = (_loaded.value as? DetailState.Loaded)?.value.orEmpty().filter { it.id != cardId }

    init {
        load()
    }

    fun load() {
        if (cardId != null && !isUuid(cardId)) {
            _loaded.value = DetailState.NotFound
            return
        }
        viewModelScope.launch {
            val first = _loaded.value !is DetailState.Loaded
            _loaded.load { api.mine() }
            val cards = (_loaded.value as? DetailState.Loaded)?.value ?: return@launch
            if (!first || cardId == null) return@launch
            val card = cards.find { it.id == cardId }
            if (card == null) {
                _loaded.value = DetailState.NotFound
            } else {
                original = card
                _ui.update {
                    it.copy(name = card.name, items = card.items, isDefault = card.isDefault)
                }
            }
        }
    }

    fun onNameChange(text: String) = _ui.update { it.copy(name = text.singleLine(CARD_NAME_LIMIT)) }

    fun toggle(item: CardItem) = _ui.update { state ->
        val has = state.items.any { it.sameAs(item) }
        state.copy(
            items = if (has) {
                state.items.filterNot { it.sameAs(item) }
            } else {
                state.items +
                    item
            },
        )
    }

    fun onDefaultChange(isDefault: Boolean) = _ui.update { it.copy(isDefault = isDefault) }

    /** 연 때와 달라졌는가(새 명함은 이름을 적었으면) */
    fun changed(state: CardEditUiState): Boolean {
        val card = original ?: return state.name.isNotBlank()
        return state.name.trim() != card.name || state.isDefault != card.isDefault ||
            itemsChanged(state, card)
    }

    /** 담겨 있던 항목을 뺐는가. 빼면 이 명함을 받은 사람의 화면에서도 사라진다 */
    fun removesItems(state: CardEditUiState): Boolean =
        original?.items.orEmpty().any { before -> state.items.none { it.sameAs(before) } }

    fun save() = submit {
        val state = _ui.value
        val name = state.name.trim()
        val card = original
        if (card == null) {
            api.create(name, state.items, state.isDefault)
        } else {
            // 바꾼 칸만 보낸다. 기본 명함은 켜는 것만 된다(끄려면 다른 명함을 기본으로 정한다)
            api.update(
                card.id,
                name = name.takeIf { it != card.name },
                items = state.items.takeIf { itemsChanged(state, card) },
                isDefault = true.takeIf { state.isDefault && !card.isDefault },
            )
        }
        _ui.update { it.copy(closed = true) }
    }

    /** 지운다. 받은 사람이 있으면 [moveTo](내 다른 명함으로 바꾼다)나 [revoke](거둔다)를 함께 정한다 */
    fun delete(moveTo: String? = null, revoke: Boolean = false) = submit {
        val id = original?.id ?: return@submit
        try {
            api.delete(id, moveTo, revoke)
            _ui.update { it.copy(closed = true, inUse = false) }
        } catch (e: ApiException) {
            if (e.code != "CARD_IN_USE") throw e
            _ui.update { it.copy(inUse = true) }
        }
    }

    fun inUseDismissed() = _ui.update { it.copy(inUse = false) }

    fun failureShown() = _ui.update { it.copy(failure = null) }

    private fun itemsChanged(state: CardEditUiState, card: Card): Boolean =
        state.items.size != card.items.size ||
            state.items.any { item -> card.items.none { it.sameAs(item) } }

    private fun submit(block: suspend () -> Unit) {
        if (_ui.value.busy) return
        _ui.update { it.copy(busy = true, failure = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val failure = when {
                    e is IOException -> CardSaveFailure.Network
                    e !is ApiException -> CardSaveFailure.Generic
                    e.code == "CARD_LIMIT_REACHED" -> CardSaveFailure.Limit
                    e.code == "CARD_ITEM_NOT_IN_PROFILE" -> CardSaveFailure.ItemGone
                    else -> CardSaveFailure.Generic
                }
                _ui.update { it.copy(failure = failure) }
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }
}
