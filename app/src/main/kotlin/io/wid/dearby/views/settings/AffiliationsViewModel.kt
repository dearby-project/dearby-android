package io.wid.dearby.views.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.affiliation.AffiliationApi
import io.wid.dearby.entities.affiliation.ClubRequest
import io.wid.dearby.entities.affiliation.MyAffiliations
import io.wid.dearby.features.affiliation.AffiliationFlow
import io.wid.dearby.features.affiliation.AffiliationVerifier
import io.wid.dearby.shared.lib.DetailState
import io.wid.dearby.shared.lib.load
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 화면에 한 번 알릴 것 */
enum class AffiliationNotice { Removed, RemoveFailed, Requested }

data class AffiliationsUiState(
    val mine: DetailState<MyAffiliations> = DetailState.Loading,
    val requests: DetailState<List<ClubRequest>> = DetailState.Loading,
    val flow: AffiliationFlow = AffiliationFlow.Idle,
    val busy: Set<String> = emptySet(),
    val notice: AffiliationNotice? = null,
)

/**
 * 설정 › 소속(서버 affiliation.md): 내 소속(`GET /v1/affiliations/me`)과 동아리 등록 요청(`GET /v1/club-requests/me`)을 받고, 인증은
 * 앱 범위의 [AffiliationVerifier]가 맡는다(메일 링크가 화면 밖에서 돌아오므로). 인증이 끝나면 목록을 다시 받는다
 */
class AffiliationsViewModel(
    private val api: AffiliationApi,
    private val verifier: AffiliationVerifier,
) : ViewModel() {
    private val mine = MutableStateFlow<DetailState<MyAffiliations>>(DetailState.Loading)
    private val requests = MutableStateFlow<DetailState<List<ClubRequest>>>(DetailState.Loading)
    private val local = MutableStateFlow(AffiliationsUiState())

    val state: StateFlow<AffiliationsUiState> = combine(
        mine,
        requests,
        verifier.flow,
        local,
    ) { mine, requests, flow, ui ->
        ui.copy(mine = mine, requests = requests, flow = flow)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AffiliationsUiState())

    val available: Boolean get() = verifier.available

    init {
        verifier.restore()
        refresh()
        viewModelScope.launch {
            verifier.flow.collect { if (it is AffiliationFlow.Done) loadMine() }
        }
    }

    fun refresh() {
        loadMine()
        viewModelScope.launch { requests.load { api.myClubRequests() } }
    }

    private fun loadMine() {
        viewModelScope.launch { mine.load { api.mine() } }
    }

    fun start(organizationId: String, organizationName: String, email: String) {
        viewModelScope.launch { verifier.start(organizationId, organizationName, email) }
    }

    fun completeWithEmail(email: String) {
        viewModelScope.launch { verifier.completeWithEmail(email) }
    }

    fun retry() {
        viewModelScope.launch { verifier.retry() }
    }

    fun cancel() {
        viewModelScope.launch { verifier.cancel() }
    }

    fun flowShown() = verifier.shown()

    fun noticeShown() = local.update { it.copy(notice = null) }

    fun remove(id: String) {
        if (id in local.value.busy) return
        local.update { it.copy(busy = it.busy + id) }
        viewModelScope.launch {
            try {
                api.remove(id)
                mine.update { current ->
                    if (current is DetailState.Loaded) {
                        DetailState.Loaded(
                            current.value.copy(
                                verified = current.value.verified.filterNot { it.id == id },
                            ),
                        )
                    } else {
                        current
                    }
                }
                local.update { it.copy(notice = AffiliationNotice.Removed) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                local.update { it.copy(notice = AffiliationNotice.RemoveFailed) }
            } finally {
                local.update { it.copy(busy = it.busy - id) }
            }
        }
    }

    /** 동아리 등록 요청. 성공하면 목록 맨 앞에 넣는다. 실패는 던진다(시트가 문장을 보인다) */
    suspend fun requestClub(
        name: String,
        description: String?,
        officialUrl: String,
        parentOrganizationId: String?,
    ) {
        val created = api.requestClub(name, description, officialUrl, parentOrganizationId)
        requests.update { current ->
            DetailState.Loaded(
                listOf(created) + ((current as? DetailState.Loaded)?.value.orEmpty()),
            )
        }
        local.update { it.copy(notice = AffiliationNotice.Requested) }
    }
}
