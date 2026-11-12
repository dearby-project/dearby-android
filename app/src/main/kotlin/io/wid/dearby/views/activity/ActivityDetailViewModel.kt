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
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.myactivity.SaveType
import io.wid.dearby.entities.profile.ProfileSaveFailure
import io.wid.dearby.entities.profile.toSaveFailure
import io.wid.dearby.entities.session.SessionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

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

/** 담기 · 바꾸기 · 빼기의 결과 알림 */
sealed interface SaveMessage {
    data class Saved(val type: SaveType) : SaveMessage

    data object Removed : SaveMessage

    /** 화면이 프로필 저장과 같은 문구로 바꾼다(400 · 409는 서버 문장, iOS와 같다) */
    data class Failed(val failure: ProfileSaveFailure) : SaveMessage
}

data class ActivityDetailUiState(
    val detail: ActivityDetailState = ActivityDetailState.Loading,
    /** 머리. 상세가 오기 전에는 목록에서 가진 요약으로 그린다 */
    val head: ActivityHead? = null,
    /** 상세가 왔을 때만 있다 */
    val choices: ActivityChoicesView? = null,
    val refreshing: Boolean = false,
    /** 구분을 바꿔 달라진 칸 알림(시안 ③-i). 보였으면 [ActivityDetailViewModel.noticeShown] */
    val notice: String? = null,
    /** 내 활동에 담은 방식(지원함 · 찜). 담지 않았거나 캘린더에만 넣었으면 null */
    val saved: SaveType? = null,
    /** 내 기록을 받는 중이거나 바꾸는 중이라 담기를 막는다 */
    val saveBusy: Boolean = false,
    /** 앱 참여 신청으로 담긴 기록이라 여기서 방식을 바꾸거나 뺄 수 없다(서버 409 `APPLICATION_EXISTS`) */
    val saveLocked: Boolean = false,
    /** 지원함에 남긴 선발 결과가 있어 빼기 전에 묻는다(빼면 함께 지워진다) */
    val removeNeedsConfirm: Boolean = false,
    /** 지원함을 누를 때 고르지 않은 묶음이 있어 구분 메뉴를 열어야 한다. 열었으면 [ActivityDetailViewModel.tracksAsked] */
    val askTracks: Boolean = false,
    /** 보였으면 [ActivityDetailViewModel.saveMessageShown] */
    val saveMessage: SaveMessage? = null,
) {
    val activity: Activity? get() = (detail as? ActivityDetailState.Loaded)?.activity
}

/**
 * 활동 상세(시안 ③ ④)의 상태. 상세는 앱 범위 [ActivityDetailStore]가 받아 나눠 쓰고, 이 화면은 고른 구분을 들고 해석한다.
 * 고른 구분은 항목 id 목록이라 회전 · 프로세스 복원에도 남는다(SavedStateHandle). 고를 때마다 해석 전후를 견줘 화면 값이 달라진 칸을 알린다
 * (모두 풀기는 알리지 않는다).
 *
 * 내 활동 담기(participation.md "담은 방식과 전이" · "고른 구분"): 로그인 상태면 내 기록을 받아 담은 방식과 고른 구분을 채운다(기록이 화면 선택보다 먼저다).
 * 담기는 [requireSignIn]으로 로그인을 거쳐 이어 가고, 지원함인데 고르지 않은 묶음이 있으면 구분 메뉴를 열어 그 메뉴가 닫힐 때 그때의 구분으로 담는다
 * (선택 안 함 · 바깥 누름도 닫힘이다. 서버는 고르지 않은 담기를 막지 않는다). 담은 활동은 구분을 바꿀 때마다 같은 방식으로 다시 저장한다(전체 바꾸기).
 * 기록 받기와 쓰기는 [io] 하나로 차례대로 하고 보낼 구분은 차례가 왔을 때 읽는다. 쓰기는 화면을 떠나도 끝까지 간다
 */
class ActivityDetailViewModel(
    private val activityId: String,
    private val details: ActivityDetailStore,
    private val summary: ActivitySummary?,
    private val handle: SavedStateHandle,
    private val myActivities: MyActivityApi,
    private val session: StateFlow<SessionState>,
    private val requireSignIn: suspend () -> Boolean,
) : ViewModel() {
    private val trackIds = handle.getStateFlow<List<String>>(TRACK_IDS, arrayListOf())
    private val local = MutableStateFlow(Local())
    private val io = Mutex()

    private data class Local(
        val refreshing: Boolean = false,
        val notice: String? = null,
        /** 내 기록(캘린더에만 넣은 것 포함). 로그아웃이거나 담지 않았으면 null */
        val record: MyActivity? = null,
        val recordLoading: Boolean = false,
        /** 차례를 기다리거나 보내는 중인 쓰기 수 */
        val writes: Int = 0,
        val askTracks: Boolean = false,
        val saveMessage: SaveMessage? = null,
    )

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
        // 로그인하면 내 기록을 받고, 로그아웃하면 잊는다(차례대로라 늦게 온 기록이 로그아웃 뒤에 되살아나지 않는다)
        viewModelScope.launch {
            session.map { it is SessionState.SignedIn }.distinctUntilChanged().collect { signedIn ->
                if (signedIn) loadRecord() else local.update { it.copy(record = null) }
            }
        }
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
        saveTracks()
    }

    /** 모든 묶음을 고르지 않은 것으로 되돌린다(시안 "선택 안 함") */
    fun clearChoices() {
        if (trackIds.value.isEmpty()) return
        handle[TRACK_IDS] = arrayListOf<String>()
        saveTracks()
    }

    fun noticeShown() = local.update { it.copy(notice = null) }

    /** 내 활동에 지원함([SaveType.Applied]) · 찜([SaveType.Bookmarked])으로 담거나 담은 방식을 바꾼다 */
    fun save(type: SaveType) {
        viewModelScope.launch {
            val picked = trackIds.value
            val signedInBefore = session.value is SessionState.SignedIn
            if (!requireSignIn()) return@launch
            // 방금 로그인했으면 내 기록부터 받는다(다른 기기에서 담았을 수 있다). 로그인 전에 여기서 고른 구분이 있으면
            // 그것을 지키고, 없으면 기록의 구분을 쓴다(iOS와 같다)
            io.withLock { }
            if (!signedInBefore && picked.isNotEmpty()) handle[TRACK_IDS] = ArrayList(picked)
            val activity = loadedActivity() ?: return@launch
            // 로그인해 보니 이미 같은 방식으로 담겨 있으면 그대로 둔다
            if (local.value.record?.saveType == type) return@launch
            val unchosen = ActivityChoices.chosen(activity, trackIds.value).any { it == null }
            if (type == SaveType.Applied && unchosen) {
                handle[APPLY_AFTER_TRACKS] = true
                local.update { it.copy(askTracks = true) }
            } else {
                write(type)
            }
        }
    }

    fun tracksAsked() = local.update { it.copy(askTracks = false) }

    /** 구분 메뉴가 닫혔다. 지원함이 구분을 기다리고 있었으면 지금 구분으로 담는다 */
    fun pickerClosed() {
        if (handle.get<Boolean>(APPLY_AFTER_TRACKS) != true) return
        handle[APPLY_AFTER_TRACKS] = false
        viewModelScope.launch { write(SaveType.Applied) }
    }

    /** 내 활동에서 뺀다(고른 구분과 단계 기록도 서버에서 지워진다). 화면의 구분은 그대로 둔다 */
    fun remove() {
        viewModelScope.launch {
            send(SaveMessage.Removed) {
                myActivities.delete(activityId)
                null
            }
        }
    }

    fun saveMessageShown() = local.update { it.copy(saveMessage = null) }

    private fun loadedActivity() =
        (details.states.value[activityId] as? ActivityDetailState.Loaded)?.activity

    private suspend fun loadRecord() {
        local.update { it.copy(recordLoading = true) }
        try {
            val record = io.withLock { myActivities.get(activityId) }
            local.update { it.copy(record = record) }
            // 담은 활동은 기록의 구분이 화면 선택이다(알림 없이)
            record?.let { handle[TRACK_IDS] = ArrayList(it.trackIds) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 받지 못하면 담지 않은 것으로 둔다
        } finally {
            local.update { it.copy(recordLoading = false) }
        }
    }

    private suspend fun write(type: SaveType) = send(SaveMessage.Saved(type)) {
        myActivities.put(activityId, type, trackIds.value)
    }

    // 담은 활동이면 바뀐 구분을 같은 방식으로 저장한다. 알림은 구분 알림만 보이고, 실패하면 서버의 구분으로 되돌린다
    private fun saveTracks() {
        if (local.value.record == null) return
        viewModelScope.launch {
            send(success = null) {
                val record = local.value.record ?: return@send null
                myActivities.put(activityId, record.saveType, trackIds.value)
            }
        }
    }

    /**
     * 차례가 오면 [request]를 보내고(화면을 떠나도 끝까지) 돌려준 기록으로 바꾼다. 실패하면 서버의 문장(없으면 일반 문구)을 알리고
     * 화면의 구분을 마지막으로 받은 기록의 것으로 되돌린다
     */
    private suspend fun send(success: SaveMessage?, request: suspend () -> MyActivity?) {
        local.update { it.copy(writes = it.writes + 1) }
        try {
            val record = withContext(NonCancellable) { io.withLock { request() } }
            local.update { it.copy(record = record, saveMessage = success ?: it.saveMessage) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            local.value.record?.let { handle[TRACK_IDS] = ArrayList(it.trackIds) }
            local.update { it.copy(saveMessage = SaveMessage.Failed(e.toSaveFailure())) }
        } finally {
            local.update { it.copy(writes = it.writes - 1) }
        }
    }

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
            saved = local.record?.saveType
                ?.takeIf { it == SaveType.Applied || it == SaveType.Bookmarked },
            saveBusy = local.recordLoading || local.writes > 0,
            saveLocked = local.record?.approvalStatus != null,
            removeNeedsConfirm = local.record?.saveType == SaveType.Applied &&
                local.record.resolved.schedules.any { it.record != null },
            askTracks = local.askTracks,
            saveMessage = local.saveMessage,
        )
    }

    private companion object {
        const val TRACK_IDS = "trackIds"
        const val APPLY_AFTER_TRACKS = "applyAfterTracks"
    }
}
