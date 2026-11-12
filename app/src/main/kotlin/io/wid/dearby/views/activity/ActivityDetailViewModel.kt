package io.wid.dearby.views.activity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.ActivityChoices
import io.wid.dearby.entities.activity.ActivityDetailState
import io.wid.dearby.entities.activity.ActivityDetailStore
import io.wid.dearby.entities.activity.ActivityHead
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.ActivityTrack
import io.wid.dearby.entities.activity.PendingChoices
import io.wid.dearby.entities.activity.ResolvedActivity
import io.wid.dearby.entities.activity.ScheduleRow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 받은 활동과 고른 구분으로 정한 화면 값. 구분이 없는 활동은 모두 기본값이다 */
data class ActivityChoicesView(
    val resolved: ResolvedActivity,
    val pending: PendingChoices,
    val scheduleRows: List<ScheduleRow>,
    /** 묶음마다 고른 항목(묶음 순서, 고르지 않으면 null) */
    val chosen: List<ActivityTrack?>,
    /** 머리의 구분 표시 `서울 · 트랙을 선택해주세요` */
    val pickerText: String,
)

data class ActivityDetailUiState(
    val detail: ActivityDetailState = ActivityDetailState.Loading,
    /** 머리. 상세가 오기 전에는 목록에서 가진 요약으로 그린다 */
    val head: ActivityHead? = null,
    /** 상세가 왔을 때만 있다 */
    val choices: ActivityChoicesView? = null,
    val refreshing: Boolean = false,
    /** 구분을 바꿔 달라진 칸 알림(시안 ③-i). 보였으면 [ActivityDetailViewModel.noticeShown] */
    val notice: String? = null,
) {
    val activity: Activity? get() = (detail as? ActivityDetailState.Loaded)?.activity
}

/**
 * 활동 상세(시안 ③ ④)의 상태. 상세는 앱 범위 [ActivityDetailStore]가 받아 나눠 쓰고, 이 화면은 고른 구분을 들고 해석한다.
 * 고른 구분은 항목 id 목록이라 회전 · 프로세스 복원에도 남는다(SavedStateHandle). 내 활동에 담으면 그 기록의 구분을 쓰게 된다.
 * 고를 때마다 해석 전후를 견줘 화면 값이 달라진 칸을 알린다(모두 풀기는 알리지 않는다)
 */
class ActivityDetailViewModel(
    private val activityId: String,
    private val details: ActivityDetailStore,
    private val summary: ActivitySummary?,
    private val handle: SavedStateHandle,
) : ViewModel() {
    private val trackIds = handle.getStateFlow<List<String>>(TRACK_IDS, arrayListOf())
    private val local = MutableStateFlow(Local())

    private data class Local(val refreshing: Boolean = false, val notice: String? = null)

    val uiState: StateFlow<ActivityDetailUiState> = combine(
        details.states.map { it[activityId] ?: ActivityDetailState.Loading }
            .distinctUntilChanged(),
        trackIds,
        local,
        ::state,
    ).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        state(
            details.states.value[activityId] ?: ActivityDetailState.Loading,
            trackIds.value,
            local.value,
        ),
    )

    init {
        viewModelScope.launch { details.load(activityId) }
    }

    fun refresh() {
        viewModelScope.launch {
            local.update { it.copy(refreshing = true) }
            try {
                details.load(activityId)
            } finally {
                local.update { it.copy(refreshing = false) }
            }
        }
    }

    /** [groupId] 묶음에서 [trackId]를 고른다 */
    fun choose(groupId: String, trackId: String) {
        val activity =
            (details.states.value[activityId] as? ActivityDetailState.Loaded)?.activity ?: return
        val group = activity.trackGroups.firstOrNull { it.id == groupId } ?: return
        val track = group.tracks.firstOrNull { it.id == trackId } ?: return
        val before = trackIds.value
        val others = before.filterNot { id -> group.tracks.any { it.id == id } }
        // 묶음 순서로 맞춰 둔다(참가 기록의 trackIds와 같은 순서)
        val after = ActivityChoices.chosen(activity, others + trackId).mapNotNull { it?.id }
        if (after == before) return
        handle[TRACK_IDS] = ArrayList(after)
        val changed = ActivityChoices.changedFields(activity, before, after)
        ActivityChoices.changeText(changed, "${track.name} ${group.name}")?.let { text ->
            local.update { it.copy(notice = text) }
        }
    }

    /** 모든 묶음을 고르지 않은 것으로 되돌린다(시안 "선택 안 함") */
    fun clearChoices() {
        handle[TRACK_IDS] = arrayListOf<String>()
    }

    fun noticeShown() = local.update { it.copy(notice = null) }

    // 해석 · 남은 묶음은 한 번만 계산해 머리와 카드가 나눠 쓴다
    private fun state(
        detail: ActivityDetailState,
        ids: List<String>,
        local: Local,
    ): ActivityDetailUiState {
        val activity = (detail as? ActivityDetailState.Loaded)?.activity
        val choices = activity?.let {
            val pending = ActivityChoices.pending(it, ids)
            ActivityChoicesView(
                resolved = ActivityChoices.resolve(it, ids),
                pending = pending,
                scheduleRows = ActivityChoices.scheduleRows(it, ids, pending),
                chosen = ActivityChoices.chosen(it, ids),
                pickerText = ActivityChoices.pickerText(it, ids),
            )
        }
        return ActivityDetailUiState(
            detail = detail,
            head = if (activity != null && choices != null) {
                ActivityHead.of(activity, choices.resolved, choices.pending)
            } else {
                summary?.let(ActivityHead::of)
            },
            choices = choices,
            refreshing = local.refreshing,
            notice = local.notice,
        )
    }

    private companion object {
        const val TRACK_IDS = "trackIds"
    }
}
