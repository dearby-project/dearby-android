package io.wid.dearby.views.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.ActivityApi
import io.wid.dearby.entities.activity.ActivityFeedState
import io.wid.dearby.entities.activity.ActivityFeedStore
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.DiscoverApi
import io.wid.dearby.entities.activity.Field
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.program.Program
import io.wid.dearby.entities.program.ProgramApi
import io.wid.dearby.entities.region.Region
import io.wid.dearby.entities.region.RegionApi
import io.wid.dearby.features.follow.SeriesFollowController
import io.wid.dearby.features.follow.messageRes
import io.wid.dearby.features.recruitmentalert.AlertOutcome
import io.wid.dearby.features.recruitmentalert.RecruitmentAlertController
import io.wid.dearby.features.recruitmentalert.messageRes
import io.wid.dearby.shared.lib.singleLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 검색 결과. 세 목록을 함께 받는다(활동 · 시리즈 · 조직의 이름 검색) */
data class DiscoverSearch(
    val loading: Boolean = false,
    val failed: Boolean = false,
    /** 이 검색어의 결과다(입력이 멈춘 뒤에 받는다) */
    val query: String = "",
    val activities: List<ActivitySummary> = emptyList(),
    val programs: List<Program> = emptyList(),
    val organizations: List<Organization> = emptyList(),
) {
    val isEmpty: Boolean
        get() = activities.isEmpty() && programs.isEmpty() && organizations.isEmpty()
}

data class DiscoverUiState(
    /** 발견 목록이 비지 않는 분야(서버 순서) */
    val fields: List<Field> = emptyList(),
    /** 고른 분야. 고른 동안에는 "곧 모집해요" 자리에 그 분야의 활동이 오고 조직도 그 분야 것만 남는다 */
    val field: Field? = null,
    /** "전체" 칩을 골랐다: 분야와 관계없이 모든 공개 시리즈(모집 중 → 모집 예정 → 지난 시리즈). [field]와 함께 고르지 않는다 */
    val allFields: Boolean = false,
    val organizations: List<Organization> = emptyList(),
    /** "지역으로 찾기"의 시 · 도 칩(활동이 많은 순). 받지 못했으면 비어 "내 주변" · "온라인"만 남는다 */
    val regions: List<Region> = emptyList(),
    val query: String = "",
    val search: DiscoverSearch = DiscoverSearch(),
    /** "열리면 알림"을 걸거나 푸는 중인 활동 */
    val alertBusy: Set<String> = emptySet(),
    /** 알릴 말(문자열 리소스). 보였으면 [DiscoverViewModel.noticeShown] */
    val notice: Int? = null,
)

/**
 * 발견 탭(계약 "발견", 서버 discover.md): 검색, 분야로 찾기, 곧 모집해요, 조직. "곧 모집해요" 목록은 앱 범위의 [upcoming]이 쥐고
 * (활동 상세가 그 요약으로 머리를 먼저 그린다) 분야를 고르면 그 분야의 목록을 따로 만든다.
 * 분야 · 조직은 받지 못하면 그 묶음을 그리지 않을 뿐이다(목록의 실패는 목록 자리의 다시 시도가 말한다)
 */
class DiscoverViewModel(
    private val discover: DiscoverApi,
    private val activities: ActivityApi,
    private val programs: ProgramApi,
    private val organizations: OrganizationApi,
    val upcoming: ActivityFeedStore,
    private val alerts: RecruitmentAlertController,
    private val regionApi: RegionApi,
    private val series: SeriesFollowController,
) : ViewModel() {
    /** 내가 팔로우한 시리즈 id(지난 시리즈 줄의 "시리즈 팔로우" 단추) */
    val followedSeries = series.followed

    /** 팔로우를 보내는 중인 시리즈 id */
    val seriesBusy = series.busy

    private val _ui = MutableStateFlow(DiscoverUiState())
    val ui: StateFlow<DiscoverUiState> = _ui.asStateFlow()

    private val _fieldFeed = MutableStateFlow(ActivityFeedState())

    /** 고른 분야의 활동(모집 중 → 모집 예정 → 지난 시리즈) */
    val fieldFeed: StateFlow<ActivityFeedState> = _fieldFeed.asStateFlow()

    private var fieldStore: ActivityFeedStore? = null
    private var fieldJob: Job? = null
    private var searchJob: Job? = null
    private var signedIn: Boolean? = null

    /** 탭에 올 때: 처음이거나 오래됐을 때만 다시 받는다 */
    fun appear() {
        viewModelScope.launch { upcoming.loadIfNeeded() }
        if (_ui.value.fields.isEmpty()) loadFields()
        if (_ui.value.organizations.isEmpty()) loadOrganizations()
        if (_ui.value.regions.isEmpty()) loadRegions()
    }

    /** 로그인 상태가 바뀌면 줄마다의 "열리면 알림" 표시가 달라지므로 목록을 다시 받는다 */
    fun onSession(nowSignedIn: Boolean) {
        val before = signedIn
        signedIn = nowSignedIn
        if (before != null && before != nowSignedIn) {
            viewModelScope.launch { upcoming.refresh() }
            viewModelScope.launch { fieldStore?.refresh() }
        }
    }

    /** 당겨서 새로 고침. 보이던 목록을 다시 받지 못했으면 false */
    suspend fun refresh(): Boolean = coroutineScope {
        val feed = async { fieldStore?.refresh() ?: upcoming.refresh() }
        loadFields()
        loadOrganizations()
        loadRegions()
        feed.await()
    }

    fun retryFeed() {
        viewModelScope.launch { fieldStore?.refresh() ?: upcoming.refresh() }
    }

    fun loadMore() = fieldStore?.loadMore() ?: upcoming.loadMore()

    fun retryLoadMore() = fieldStore?.retryLoadMore() ?: upcoming.retryLoadMore()

    /** 분야 칩을 눌렀다. 고른 칩을 다시 누르면 푼다 */
    fun selectField(field: Field) {
        val next = field.takeIf { it.id != _ui.value.field?.id }
        _ui.update { it.copy(field = next, allFields = false) }
        showFeed(next?.id, active = next != null)
    }

    /** "전체" 칩을 눌렀다. 고른 칩을 다시 누르면 푼다(처음 상태로) */
    fun selectAll() {
        val next = !_ui.value.allFields
        _ui.update { it.copy(field = null, allFields = next) }
        showFeed(null, active = next)
    }

    // 분야(없으면 전체)의 목록을 새로 만든다. [active]가 false면 처음 상태(곧 모집해요)로 돌아간다
    private fun showFeed(fieldId: String?, active: Boolean) {
        fieldJob?.cancel()
        fieldStore = null
        _fieldFeed.value = ActivityFeedState()
        if (active) {
            val store = ActivityFeedStore(
                { cursor, size ->
                    discover.activities(fieldId = fieldId, size = size, cursor = cursor)
                },
                status = null,
                scope = viewModelScope,
                firstSize = DiscoverApi.PREVIEW_SIZE,
            )
            fieldStore = store
            fieldJob = viewModelScope.launch {
                launch { store.state.collect { _fieldFeed.value = it } }
                store.refresh()
            }
        }
        loadOrganizations()
    }

    /** 검색어가 바뀌었다. 입력이 멈춘 뒤에 세 목록을 함께 찾는다(100자를 넘으면 서버가 400이라 자른다) */
    fun onQueryChange(text: String) {
        val query = text.singleLine(QUERY_LIMIT)
        _ui.update { it.copy(query = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _ui.update { it.copy(search = DiscoverSearch()) }
            return
        }
        _ui.update { it.copy(search = it.search.copy(loading = true, failed = false)) }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DELAY)
            search(trimmed)
        }
    }

    fun retrySearch() = onQueryChange(_ui.value.query)

    /** 줄의 "열리면 알림"을 걸거나 푼다. 로그아웃 상태면 로그인 시트를 먼저 올린다 */
    fun toggleAlert(activity: ActivitySummary) {
        val id = activity.id
        if (id in _ui.value.alertBusy) return
        val next = activity.recruitmentAlert != true
        _ui.update { it.copy(alertBusy = it.alertBusy + id) }
        viewModelScope.launch {
            try {
                val outcome = alerts.set(id, next)
                if (outcome == AlertOutcome.Changed) setAlert(id, next)
                // 그 사이 모집이 시작됐으면 목록에서 빠져야 한다
                if (outcome == AlertOutcome.NotUpcoming) retryFeed()
                outcome.messageRes()?.let { res -> _ui.update { it.copy(notice = res) } }
            } finally {
                _ui.update { it.copy(alertBusy = it.alertBusy - id) }
            }
        }
    }

    /** 지난 시리즈 줄의 "시리즈 팔로우"를 걸거나 푼다. 로그아웃 상태면 로그인 시트를 먼저 올린다 */
    fun toggleSeriesFollow(activity: ActivitySummary) {
        viewModelScope.launch {
            series.toggle(activity.program.id).messageRes()?.let { res ->
                _ui.update { it.copy(notice = res) }
            }
        }
    }

    /** 활동 상세에서 바꾼 알림을 목록의 같은 줄에 맞춘다 */
    fun setAlert(activityId: String, alerted: Boolean) {
        upcoming.setAlert(activityId, alerted)
        fieldStore?.setAlert(activityId, alerted)
    }

    fun noticeShown() = _ui.update { it.copy(notice = null) }

    private fun loadFields() {
        viewModelScope.launch {
            quietly { discover.fields() }?.let { fields ->
                _ui.update { state ->
                    // 고른 분야가 목록에서 없어졌어도 고른 것은 그대로 둔다(칩에서만 빠진다)
                    state.copy(fields = fields)
                }
            }
        }
    }

    // 활동이 있는 시 · 도만, 많은 순으로(활동이 하나도 없는 시 · 도는 칩을 그리지 않는다)
    private fun loadRegions() {
        viewModelScope.launch {
            quietly { regionApi.regions() }?.let { list ->
                val regions = list.items.filter { it.programCount > 0 }
                    .sortedByDescending { it.programCount }
                _ui.update { it.copy(regions = regions) }
            }
        }
    }

    private fun loadOrganizations() {
        val fieldId = _ui.value.field?.id
        viewModelScope.launch {
            val page = quietly { organizations.discover(fieldId) }
            // 받는 사이 분야를 바꿨으면 버린다
            if (_ui.value.field?.id != fieldId) return@launch
            _ui.update { it.copy(organizations = page?.items.orEmpty()) }
        }
    }

    private suspend fun search(query: String) {
        try {
            val found = coroutineScope {
                val a = async { activities.search(query).items }
                val p = async { programs.search(query) }
                val o = async { organizations.search(query).items }
                DiscoverSearch(
                    query = query,
                    activities = a.await(),
                    programs = p.await(),
                    organizations = o.await(),
                )
            }
            _ui.update { it.copy(search = found) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _ui.update { it.copy(search = DiscoverSearch(failed = true, query = query)) }
        }
    }

    private suspend fun <T> quietly(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val SEARCH_DELAY = 300L
        const val QUERY_LIMIT = 100
    }
}
