package io.wid.dearby.views.activity

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.ActivityChoices
import io.wid.dearby.entities.activity.ActivityDetailState
import io.wid.dearby.entities.activity.ActivityDetailStore
import io.wid.dearby.entities.activity.ActivityHead
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.ActivityTrack
import io.wid.dearby.entities.activity.JoinMode
import io.wid.dearby.entities.activity.PendingChoices
import io.wid.dearby.entities.activity.ResolvedActivity
import io.wid.dearby.entities.activity.SchedulePhase
import io.wid.dearby.entities.activity.ScheduleRow
import io.wid.dearby.entities.myactivity.ApprovalStatus
import io.wid.dearby.entities.myactivity.Completion
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.myactivity.MyActivitySchedule
import io.wid.dearby.entities.myactivity.SaveType
import io.wid.dearby.entities.myactivity.SelectionStatus
import io.wid.dearby.entities.profile.ProfileSaveFailure
import io.wid.dearby.entities.profile.toSaveFailure
import io.wid.dearby.entities.session.SessionState
import io.wid.dearby.shared.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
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
import java.io.IOException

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

/** 수료 묶음의 값. [canRecord]면 수집한 활동의 참가자라 본인이 남기거나 지울 수 있다 */
data class CompletionView(val completion: Completion?, val canRecord: Boolean)

/** 담기 · 바꾸기 · 빼기의 결과 알림 */
sealed interface SaveMessage {
    data class Saved(val type: SaveType) : SaveMessage

    data object Removed : SaveMessage

    /** 앱 참여 신청을 취소했다 */
    data object ApplicationCancelled : SaveMessage

    /** 선발 결과를 남기지 못했다(문구는 iOS와 같다) */
    data class StageFailed(@StringRes val text: Int) : SaveMessage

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
    /**
     * 본인이 결과를 남길 선발 일정(계약 02 "본인 기록"): 지원함에 담은 외부(수집한) 활동에서 합격 · 불합격 선택지가 있는 것.
     * 앱 참여 신청이거나 지원함이 아니면 비어 있다
     */
    val stageRecords: List<MyActivitySchedule> = emptyList(),
    /** 수료 묶음(participation.md "수료"). 수료도 아니고 본인이 남길 수도 없으면 null */
    val completion: CompletionView? = null,
    /** 내 기록(앱 참여 신청의 상태와 고른 트랙). 로그아웃이거나 담지 않았으면 null */
    val record: MyActivity? = null,
    /**
     * 고를 수 없게 잠근 구분: 확정된 참가자에게 "다른 트랙의 일정 가리기"가 켜진 구분(계약 02 "켜면 확정된 참가자에게는 공통인 것과 자기 트랙의
     * 것만 보입니다"). 서버도 다른 트랙을 주지 않는다
     */
    val lockedGroupIds: Set<String> = emptySet(),
) {
    val activity: Activity? get() = (detail as? ActivityDetailState.Loaded)?.activity
}

/**
 * 활동 상세(시안 ③ ④)의 상태. 상세는 앱 범위 [ActivityDetailStore]가 받아 나눠 쓰고, 이 화면은 고른 구분을 들고 해석한다.
 * 고른 구분은 항목 id 목록이라 회전 · 프로세스 복원에도 남는다(SavedStateHandle). 고를 때마다 해석 전후를 견줘 화면 값이 달라진 칸을 알린다
 * (모두 풀기는 알리지 않는다).
 *
 * 내 활동 담기(participation.md "담은 방식과 전이" · "고른 구분", iOS `ActivitySaveModel`과 같은 흐름): 로그인 상태면 내 기록을 받아 담은 방식과 고른 구분을
 * 채운다(기록이 화면 선택보다 먼저다). 담기는 [requireSignIn]으로 로그인을 거쳐 이어 간다. 지원함은 바로 담고, 고르지 않은 묶음이 남았으면 구분 메뉴를
 * 열어 준다(시안 ③ 설명 "지원함을 누를 때 아직 고르지 않았으면 이 드롭다운을 열어 주고", 서버는 고르지 않은 담기를 막지 않는다). 담은 활동은 구분을 바꿀
 * 때마다 같은 방식으로 다시 저장한다(전체 바꾸기). 기록 받기와 쓰기는 [io] 하나로 차례대로 하고, 쓰기는 화면을 떠나도 끝까지 간다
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
        /** 받는 중인 내 기록 조회 수(첫 받기와 새로 고침이 겹칠 수 있다) */
        val recordLoads: Int = 0,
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
            session.collect { state ->
                if (state is SessionState.SignedIn) {
                    loadRecord()
                } else {
                    local.update { it.copy(record = null) }
                }
            }
        }
    }

    /** 상세와 (로그인 상태면) 내 기록을 다시 받는다 */
    fun refresh() {
        viewModelScope.launch {
            local.update { it.copy(refreshing = true) }
            try {
                coroutineScope {
                    launch { details.load(activityId) }
                    if (session.value is SessionState.SignedIn) launch { loadRecord() }
                }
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
        if (group.id in lockedGroups(activity, local.value.record)) return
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
        // 잠근 구분(확정된 참가자의 가리기)의 내 트랙은 남긴다
        val activity = loadedActivity()
        val locked = lockedGroups(activity, local.value.record)
        val kept = activity?.trackGroups.orEmpty().filter { it.id in locked }
            .flatMap { g -> g.tracks.map { it.id } }
            .let { ids -> trackIds.value.filter { it in ids } }
        if (kept == trackIds.value) return
        handle[TRACK_IDS] = ArrayList(kept)
        saveTracks()
    }

    fun noticeShown() = local.update { it.copy(notice = null) }

    /** 내 활동에 지원함([SaveType.Applied]) · 찜([SaveType.Bookmarked])으로 담거나 담은 방식을 바꾼다 */
    fun save(type: SaveType) {
        viewModelScope.launch {
            val picked = trackIds.value
            val signedInBefore = session.value is SessionState.SignedIn
            if (!requireSignIn()) return@launch
            val result = send {
                if (signedInBefore) {
                    return@send myActivities.put(activityId, type, trackIds.value) to
                        SaveMessage.Saved(type)
                }
                // 로그인을 거쳐 왔다: 다른 기기에서 담았을 수 있어 기록부터 묻고 같은 방식이면 그 기록 그대로 둔다.
                // 아니면 로그인 전에 여기서 고른 구분을, 없으면 기록의 구분을 보낸다(iOS saveAfterLogin)
                val current = myActivities.get(activityId)
                val ids = if (current?.saveType == type) {
                    current.trackIds
                } else {
                    picked.ifEmpty { current?.trackIds.orEmpty() }
                }
                handle[TRACK_IDS] = ArrayList(ids)
                if (current?.saveType == type) return@send current to null
                myActivities.put(activityId, type, ids) to SaveMessage.Saved(type)
            }
            // 지원함에 담았는데 고르지 않은 묶음이 남았으면 구분 메뉴를 열어 준다. 고르면 같은 방식으로 다시 저장한다
            val activity = loadedActivity() ?: return@launch
            val unchosen = ActivityChoices.chosen(activity, trackIds.value).any { it == null }
            if (result is SaveMessage.Saved && type == SaveType.Applied && unchosen) {
                local.update { it.copy(askTracks = true) }
            }
        }
    }

    fun tracksAsked() = local.update { it.copy(askTracks = false) }

    /** 앱 참여 신청이 끝났다(신청 응답의 내 활동): 기록과 고른 트랙을 바꾼다 */
    fun applied(record: MyActivity) {
        if (signedInUser() == null) return
        local.update { it.copy(record = record) }
        handle[TRACK_IDS] = ArrayList(record.trackIds)
    }

    /** 앱 참여 신청을 취소한다(`DELETE /v1/my-activities/{id}`, 낸 답도 지워진다) */
    fun cancelApplication() {
        viewModelScope.launch {
            send {
                myActivities.delete(activityId)
                null to SaveMessage.ApplicationCancelled
            }
        }
    }

    /** 내 활동에서 뺀다(고른 구분과 단계 기록도 서버에서 지워진다). 화면의 구분은 그대로 둔다 */
    fun remove() {
        viewModelScope.launch {
            send {
                myActivities.delete(activityId)
                null to SaveMessage.Removed
            }
        }
    }

    fun saveMessageShown() = local.update { it.copy(saveMessage = null) }

    private fun loadedActivity() =
        (details.states.value[activityId] as? ActivityDetailState.Loaded)?.activity

    private fun signedInUser() = (session.value as? SessionState.SignedIn)?.userId

    /**
     * 내 기록을 받는다. 담은 활동은 기록의 구분이 화면 선택이다(알림 없이). 받는 사이 사용자가 구분을 골랐으면 그것을 같은 방식으로 저장하고,
     * 그사이 로그아웃했거나 다른 계정이면 반영하지 않는다. 받지 못하면 담지 않은 것으로 둔다(당겨서 새로 고침으로 다시 받는다)
     */
    private suspend fun loadRecord() {
        val user = signedInUser() ?: return
        local.update { it.copy(recordLoads = it.recordLoads + 1) }
        try {
            val before = trackIds.value
            val record = io.withLock { myActivities.get(activityId) }
            if (signedInUser() != user) return
            local.update { it.copy(record = record) }
            // 받는 사이 사용자가 구분을 고르지 않았으면 기록의 구분을 보이고, 골랐으면 그것을 저장한다
            val untouched = trackIds.value == before
            if (record != null && untouched) handle[TRACK_IDS] = ArrayList(record.trackIds)
            if (record != null && !untouched) saveTracks()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        } finally {
            local.update { it.copy(recordLoads = it.recordLoads - 1) }
        }
    }

    // 담은 활동이면 바뀐 구분을 같은 방식으로 저장한다(알림은 구분 알림만, 실패하면 서버의 구분으로 되돌린다).
    // 담은 방식을 모르거나(서버가 값을 늘림) 서버의 구분과 같으면 보내지 않는다
    private fun saveTracks() {
        if (local.value.record == null) return
        viewModelScope.launch {
            send(revertTracks = true) {
                val record = local.value.record
                // 앱 참여 신청의 트랙은 신청 시트로만 바꾼다(트랙 정원 · 모집 마감을 서버가 거기서 본다)
                if (record == null || record.saveType == SaveType.Unknown ||
                    record.approvalStatus != null ||
                    record.trackIds == trackIds.value
                ) {
                    return@send record to null
                }
                myActivities.put(activityId, record.saveType, trackIds.value) to null
            }
        }
    }

    /**
     * 차례가 오면 [request]를 보내고(화면을 떠나도 끝까지) 돌려준 기록과 알림으로 바꾼다. 실패하면 저장 실패 문구를 알리고, 구분 저장이면
     * ([revertTracks]) 화면의 구분을 마지막으로 받은 기록의 것으로 되돌린다. 참여 방식이 바뀌어 거절됐으면(409 `USE_APPLICATION` ·
     * `ACTIVITY_CHANGED`) 상세를 다시 받아 메뉴를 맞춘다. 그사이 로그아웃했거나 다른 계정이면 아무것도 반영하지 않는다.
     * 반영한 알림(건너뛰었거나 반영하지 않았으면 null)을 돌려준다
     */
    private suspend fun send(
        revertTracks: Boolean = false,
        request: suspend () -> Pair<MyActivity?, SaveMessage?>,
    ): SaveMessage? {
        val user = signedInUser() ?: return null
        local.update { it.copy(writes = it.writes + 1) }
        return try {
            val (record, message) = withContext(NonCancellable) { io.withLock { request() } }
            if (signedInUser() != user) return null
            local.update { it.copy(record = record, saveMessage = message ?: it.saveMessage) }
            message
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (signedInUser() != user) return null
            if (revertTracks) local.value.record?.let { handle[TRACK_IDS] = ArrayList(it.trackIds) }
            val failed = SaveMessage.Failed(e.toSaveFailure())
            local.update { it.copy(saveMessage = failed) }
            if (e is ApiException && e.code in JOIN_MODE_CHANGED) {
                viewModelScope.launch { details.load(activityId) }
            }
            failed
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
            saveBusy = local.recordLoads > 0 || local.writes > 0,
            saveLocked = local.record?.approvalStatus != null,
            removeNeedsConfirm = local.record?.saveType == SaveType.Applied &&
                local.record.resolved.schedules.any { it.record != null },
            askTracks = local.askTracks,
            saveMessage = local.saveMessage,
            stageRecords = recordableStages(activity, local.record),
            completion = completionView(activity, local.record),
            record = local.record,
            lockedGroupIds = lockedGroups(activity, local.record),
        )
    }

    /**
     * 선발 단계에 본인 결과를 남기거나([optionId]) 지운다(null). 서버가 돌려준 내 활동으로 상태를 바꾸고 [onDone]을 부른다(타임라인을 다시 받는다).
     * 화면을 떠나도 끝까지 보낸다
     */
    fun recordStage(scheduleId: String, optionId: String?, onDone: () -> Unit) {
        viewModelScope.launch {
            val user = signedInUser() ?: return@launch
            local.update { it.copy(writes = it.writes + 1) }
            try {
                val record = withContext(NonCancellable) {
                    io.withLock {
                        if (optionId == null) {
                            myActivities.clearStage(scheduleId)
                        } else {
                            myActivities.recordStage(scheduleId, optionId)
                        }
                    }
                }
                if (signedInUser() != user) return@launch
                local.update { it.copy(record = record) }
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (signedInUser() != user) return@launch
                local.update { it.copy(saveMessage = SaveMessage.StageFailed(stageFailureText(e))) }
            } finally {
                local.update { it.copy(writes = it.writes - 1) }
            }
        }
    }

    /** 수집한 활동에서 본인이 수료를 남기거나([on]) 지운다. 서버가 돌려준 내 활동으로 바꾼다 */
    fun recordCompletion(on: Boolean) {
        viewModelScope.launch {
            val user = signedInUser() ?: return@launch
            local.update { it.copy(writes = it.writes + 1) }
            try {
                val record = withContext(NonCancellable) {
                    io.withLock { myActivities.setCompletion(activityId, on) }
                }
                if (signedInUser() != user) return@launch
                local.update { it.copy(record = record) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (signedInUser() != user) return@launch
                local.update {
                    it.copy(saveMessage = SaveMessage.StageFailed(completionFailureText(e)))
                }
            } finally {
                local.update { it.copy(writes = it.writes - 1) }
            }
        }
    }

    private companion object {
        const val TRACK_IDS = "trackIds"
        val JOIN_MODE_CHANGED = setOf("USE_APPLICATION", "ACTIVITY_CHANGED")
    }
}

// 확정된 참가자이고 가리기가 켜진 구분 가운데 내 트랙이 있는 것
private fun lockedGroups(activity: Activity?, record: MyActivity?): Set<String> {
    if (activity == null || record?.approvalStatus != ApprovalStatus.Approved) return emptySet()
    return activity.trackGroups.filter { group ->
        group.hideOtherTracks && group.tracks.any { it.id in record.trackIds }
    }.map { it.id }.toSet()
}

// 결과를 남길 수 있는 선발 일정: 지원함에 담은 외부 활동(앱 참여 신청이 아님)에서 합격이나 불합격 선택지가 있는 것
private fun recordableStages(activity: Activity?, record: MyActivity?): List<MyActivitySchedule> {
    if (activity == null || record == null ||
        record.saveType != SaveType.Applied
    ) {
        return emptyList()
    }
    if (record.approvalStatus != null) return emptyList()
    if (activity.joinMode != JoinMode.External &&
        activity.joinMode != JoinMode.Unknown
    ) {
        return emptyList()
    }
    return record.resolved.schedules.filter { schedule ->
        schedule.phase == SchedulePhase.Selection &&
            schedule.statusOptions.any { it.kind == "PASSED" || it.kind == "FAILED" }
    }
}

@StringRes
private fun stageFailureText(error: Exception): Int = when {
    error is IOException -> R.string.stage_record_failed_network

    error is ApiException && error.code == "NOT_APPLIED" -> R.string.stage_record_failed_not_applied

    error is ApiException && error.code == "STAGE_NOT_IN_MY_SCHEDULES" ->
        R.string.stage_record_failed_not_mine

    error is ApiException && error.status == 404 -> R.string.stage_record_failed_not_found

    else -> R.string.stage_record_failed
}

// 수료 묶음: 수료가 있으면(호스트 · 본인) 보이고, 수집한 활동을 지원함에 담은 참가자(선발을 모두 지남)이고 이벤트가 아니면 본인이 남긴다
private fun completionView(activity: Activity?, record: MyActivity?): CompletionView? {
    if (activity == null || record == null || record.saveType != SaveType.Applied) return null
    val canRecord =
        (activity.joinMode == JoinMode.External || activity.joinMode == JoinMode.Unknown) &&
            record.approvalStatus == null &&
            record.selectionStatus == SelectionStatus.Done &&
            activity.program.mode != "EVENT"
    if (record.completion == null && !canRecord) return null
    return CompletionView(record.completion, canRecord)
}

@StringRes
private fun completionFailureText(error: Exception): Int = when {
    error is IOException -> R.string.stage_record_failed_network

    error is ApiException && error.code == "NOT_PARTICIPANT" ->
        R.string.completion_failed_not_participant

    error is ApiException && error.code == "NOT_PROGRAM" -> R.string.completion_failed_event

    error is ApiException && error.code == "APP_JOIN_ACTIVITY" -> R.string.completion_failed_host

    error is ApiException && error.status == 404 -> R.string.stage_record_failed_not_found

    else -> R.string.completion_failed
}
