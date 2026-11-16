package io.wid.dearby.views.contacts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.card.CardApi
import io.wid.dearby.entities.card.ReceivedCard
import io.wid.dearby.entities.profile.jobHeadline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReceivedUiState(
    val loading: Boolean = true,
    val items: List<ReceivedCard> = emptyList(),
    val error: Throwable? = null,
)

/** 연락처 탭: 받은 명함 목록(`GET /v1/received-cards`, 최근에 처음 만난 순)과 화면에서 거르기 */
class ContactsViewModel(private val api: CardApi) : ViewModel() {
    private val _received = MutableStateFlow(ReceivedUiState())
    val received: StateFlow<ReceivedUiState> = _received.asStateFlow()

    private var load: Job? = null

    fun load() {
        load?.cancel()
        load = viewModelScope.launch {
            _received.update { it.copy(loading = true, error = null) }
            try {
                _received.value = ReceivedUiState(loading = false, items = api.received())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 받아 둔 목록은 남긴다
                _received.update { it.copy(loading = false, error = e) }
            }
        }
    }
}

/**
 * 찾는 글([query])이 닉네임 · 실명 · 소속(받은 현직업의 조직 · 직무 줄)에 들어 있는 받은 명함만. 대소문자와 앞뒤 공백은 가리지 않는다.
 * 목록이 작아 화면에서 거른다(서버 card-exchange.md "목록": 검색은 지금은 클라이언트가 한다)
 */
fun List<ReceivedCard>.matching(query: String): List<ReceivedCard> {
    val needle = query.trim()
    if (needle.isEmpty()) return this
    return filter { card ->
        val profile = card.profile
        listOfNotNull(profile.name, profile.realName, profile.handle, profile.jobHeadline())
            .any { it.contains(needle, ignoreCase = true) }
    }
}
