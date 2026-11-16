package io.wid.dearby.views.receivedcard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.card.CARD_MEMO_LIMIT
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
enum class ReceivedNotice { MemoSaved, MemoFailed, PlaceFailed, PlaceNotParticipated, RemoveFailed }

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
)

/** 받은 명함 하나: 건네받은 항목 보기, 본인만 보는 메모(300자), 만난 곳 바꾸기, 빼기 */
class ReceivedCardViewModel(
    private val id: String,
    private val api: CardApi,
    private val myActivities: MyActivityApi,
) : ViewModel() {
    private val _card = MutableStateFlow<DetailState<ReceivedCard>>(DetailState.Loading)
    val card: StateFlow<DetailState<ReceivedCard>> = _card.asStateFlow()

    private val _ui = MutableStateFlow(ReceivedCardUiState())
    val ui: StateFlow<ReceivedCardUiState> = _ui.asStateFlow()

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
            if (first && loaded != null) _ui.update { it.copy(memo = loaded.memo.orEmpty()) }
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
                (all.participating + all.past).map { it.meetingPlace() }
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
