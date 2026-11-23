package io.wid.dearby.views.regionactivities

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.ActivityFeedState
import io.wid.dearby.entities.activity.ActivityFeedStore
import io.wid.dearby.entities.activity.DiscoverApi
import io.wid.dearby.entities.region.RegionApi
import io.wid.dearby.entities.region.RegionFilter
import io.wid.dearby.entities.region.RegionList
import io.wid.dearby.entities.region.RegionQuery
import io.wid.dearby.shared.lib.ApproxLocation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** "내 주변"의 위치 읽기 */
sealed interface LocationState {
    /** 아직 읽지 않았다(권한을 묻기 전) */
    data object Idle : LocationState

    data object Locating : LocationState

    /** 권한을 거절했거나 위치를 얻지 못했다 */
    data object Unavailable : LocationState

    /** 소수 셋째 자리로 줄인 좌표. 이 화면의 메모리에만 있고 저장하지 않는다 */
    data class Ready(val lat: Double, val lng: Double) : LocationState
}

data class RegionActivitiesUiState(
    val filter: RegionFilter,
    val radiusKm: Int = RegionQuery.DEFAULT_RADIUS_KM,
    val location: LocationState = LocationState.Idle,
    /** 시 · 도 · 시 · 군 · 구 칩의 원천. 받지 못했으면 null(칩이 시 · 도 없이 "내 주변" · "온라인"만 남는다) */
    val regions: RegionList? = null,
)

/**
 * "지역으로 찾기" 목록 한 화면(계약 "발견" › "지역으로 찾기"): 조건 하나(내 주변 · 온라인 · 시 · 도[와 시 · 군 · 구] · 조직 주변)의 활동을
 * 발견 목록으로 받아 커서로 이어 받는다. 조건을 바꾸면 목록을 새로 만든다. 고른 조건은 기억하지 않는다(화면을 닫으면 사라진다).
 * 위치는 [locate]가 한 번 읽고(저장하지 않는다), 반경만 바꿀 때는 읽은 좌표를 그대로 쓴다
 */
class RegionActivitiesViewModel(
    initial: RegionFilter,
    private val discover: DiscoverApi,
    private val regionApi: RegionApi,
) : ViewModel() {
    private val _ui = MutableStateFlow(RegionActivitiesUiState(filter = initial))
    val ui: StateFlow<RegionActivitiesUiState> = _ui.asStateFlow()

    private val _feed = MutableStateFlow(ActivityFeedState())
    val feed: StateFlow<ActivityFeedState> = _feed.asStateFlow()

    private var store: ActivityFeedStore? = null
    private var feedJob: Job? = null
    private var locateJob: Job? = null

    init {
        // 내 주변은 화면이 권한을 확인한 뒤 locate를 불러 받는다. 그 밖의 조건은 바로 받는다
        if (initial is RegionFilter.Nearby) {
            _ui.update { it.copy(location = LocationState.Locating) }
        } else {
            rebuild()
        }
        if (initial !is RegionFilter.Organization) loadRegions()
    }

    fun loadRegions() {
        viewModelScope.launch {
            try {
                val list = regionApi.regions()
                _ui.update { it.copy(regions = list) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 칩만 줄어든다
            }
        }
    }

    /** 온라인 · 시 · 도 · 시 · 군 · 구를 골랐다. 이미 고른 것이면 아무것도 하지 않는다 */
    fun choose(filter: RegionFilter) {
        if (filter == _ui.value.filter) return
        locateJob?.cancel()
        _ui.update { it.copy(filter = filter, location = LocationState.Idle) }
        rebuild()
    }

    /** "내 주변"을 골랐다. 목록은 위치를 읽은 뒤에 받는다(화면이 권한을 확인해 [locate]나 [locationDenied]를 부른다) */
    fun chooseNearby() {
        locateJob?.cancel()
        feedJob?.cancel()
        store = null
        _feed.value = ActivityFeedState()
        _ui.update { it.copy(filter = RegionFilter.Nearby, location = LocationState.Locating) }
    }

    /** 권한이 있다: 위치를 한 번 읽어 목록을 받는다 */
    fun locate(context: Context) {
        val app = context.applicationContext
        locateJob?.cancel()
        _ui.update { it.copy(location = LocationState.Locating) }
        locateJob = viewModelScope.launch {
            val found = ApproxLocation.current(app)
            if (found == null) {
                _ui.update { it.copy(location = LocationState.Unavailable) }
            } else {
                _ui.update { it.copy(location = LocationState.Ready(found.first, found.second)) }
                rebuild()
            }
        }
    }

    /** 권한을 거절했다 */
    fun locationDenied() {
        locateJob?.cancel()
        _ui.update { it.copy(location = LocationState.Unavailable) }
    }

    fun chooseRadius(km: Int) {
        if (km == _ui.value.radiusKm) return
        _ui.update { it.copy(radiusKm = km) }
        rebuild()
    }

    /** 다음 반경(3 → 10 → 30). 가장 넓으면 null이다 */
    fun widerRadius(): Int? = RegionQuery.RADII.firstOrNull { it > _ui.value.radiusKm }

    fun retry() {
        viewModelScope.launch { store?.refresh() }
    }

    suspend fun refresh(): Boolean = store?.refresh() ?: true

    fun loadMore() = store?.loadMore()

    fun retryLoadMore() = store?.retryLoadMore()

    // 지금 조건으로 목록을 처음부터 만든다
    private fun rebuild() {
        feedJob?.cancel()
        store = null
        _feed.value = ActivityFeedState()
        val state = _ui.value
        val near = (state.location as? LocationState.Ready)?.let { it.lat to it.lng }
        if (state.filter is RegionFilter.Nearby && near == null) return
        val where = RegionQuery(state.filter, near, state.radiusKm)
        val next = ActivityFeedStore(
            { cursor, size -> discover.activitiesIn(where, size = size, cursor = cursor) },
            status = null,
            scope = viewModelScope,
        )
        store = next
        feedJob = viewModelScope.launch {
            launch { next.state.collect { _feed.value = it } }
            next.refresh()
        }
    }
}
