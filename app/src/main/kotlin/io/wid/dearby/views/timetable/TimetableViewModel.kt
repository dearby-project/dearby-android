package io.wid.dearby.views.timetable

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.ActivityDetailState
import io.wid.dearby.entities.activity.ActivityDetailStore
import io.wid.dearby.entities.timetable.MySchedule
import io.wid.dearby.entities.timetable.Timetable
import io.wid.dearby.entities.timetable.TimetableApi
import io.wid.dearby.entities.timetable.TimetableItem
import io.wid.dearby.entities.timetable.TimetableSection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** "내 일정"(내 항목과 고를 시간대) · "전체"(고르는 화면) */
enum class TimetableMode { Mine, All }

/** 전체 보기의 모양: 격자(일간 타임라인) · 목록 */
enum class TimetableView { Grid, List }

/** 전체 보기의 한 쪽: 전체 시간 하나의 하루 */
data class TimetablePage(
    val sectionIndex: Int,
    val day: Int,
    val date: LocalDate?,
    val title: String?,
)

/** 격자의 가로 열(트랙) */
data class TrackColumn(val id: String, val name: String, val groupName: String)

/** 화면에 알릴 것 */
enum class TimetableNotice { Overlap, PickFailed, Picked, Unpicked }

data class TimetableUiState(
    val loading: Boolean = true,
    val failed: Throwable? = null,
    val timetable: Timetable? = null,
    val mine: MySchedule? = null,
    val activityName: String? = null,
    /** 활동 상세(일정의 회차 예외 · 보강을 읽는다). 받기 전에는 null */
    val activity: Activity? = null,
    val columns: List<TrackColumn> = emptyList(),
    val mode: TimetableMode = TimetableMode.All,
    val view: TimetableView = TimetableView.List,
    val pages: List<TimetablePage> = emptyList(),
    val page: Int = 0,
    /** 고르기에서 넘어왔을 때 보일 시각(그날 0시부터의 분). 보였으면 [TimetableViewModel.focusShown] */
    val focusMinutes: Int? = null,
    val busy: Set<String> = emptySet(),
    val notice: TimetableNotice? = null,
) {
    val participant: Boolean get() = timetable?.participant == true

    /** 격자를 그릴 수 있는지: 항목이 붙은 트랙 열이 있다 */
    val gridAvailable: Boolean get() = columns.isNotEmpty()

    val currentPage: TimetablePage? get() = pages.getOrNull(page)

    /** 지금 쪽의 항목(시작 순서) */
    val pageItems: List<TimetableItem>
        get() {
            val p = currentPage ?: return emptyList()
            val section = timetable?.sections?.getOrNull(p.sectionIndex) ?: return emptyList()
            return section.items.filter { it.start.day == p.day }
        }
}

/**
 * 활동의 시간표 화면(서버 timetable.md, 계약 "일정과 시간표"): "전체"(`GET …/timetable`)와 확정된 참가자의 "내 일정"(`…/timetable/mine`).
 * 처음 모드: 참가자이고 담은 항목이 있으면(`pickedCount > 0`) 내 일정, 아니면 전체. 처음 보기: 호스트가 고른 [Timetable.view](격자를 그릴
 * 트랙이 없으면 목록). 담기 · 빼기(`PUT` · `DELETE /v1/timetable-picks/{itemId}`)는 답을 기다리지 않고 바로 표시를 바꾸고 실패하면 되돌린다.
 * 격자의 열은 활동 응답의 `trackGroups`에서 항목이 붙은 트랙만 묶음 순서대로 쓴다
 */
class TimetableViewModel(
    private val activityId: String,
    private val api: TimetableApi,
    private val details: ActivityDetailStore,
    initialMode: TimetableMode?,
) : ViewModel() {
    private val local = MutableStateFlow(TimetableUiState())
    private var requestedMode = initialMode

    val state: StateFlow<TimetableUiState> = combine(
        local,
        details.states.map { it[activityId] },
    ) { ui, detail ->
        val activity = (detail as? ActivityDetailState.Loaded)?.activity
        val timetable = ui.timetable
        val used = timetable?.sections.orEmpty().flatMap { s ->
            s.items.flatMap { it.trackIds }
        }.toSet()
        val columns = activity?.trackGroups.orEmpty().flatMap { group ->
            group.tracks.filter { it.id in used }.map { TrackColumn(it.id, it.name, group.name) }
        }
        val view = if (columns.isEmpty()) TimetableView.List else ui.view
        ui.copy(
            activityName = activity?.name ?: ui.activityName,
            activity = activity ?: ui.activity,
            columns = columns,
            view = view,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimetableUiState())

    init {
        viewModelScope.launch { details.load(activityId) }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            local.update { it.copy(loading = it.timetable == null, failed = null) }
            try {
                val timetable = api.timetable(activityId)
                val mine = if (timetable.participant) {
                    runCatching { api.mine(activityId) }.getOrNull()
                } else {
                    null
                }
                local.update { ui ->
                    val first = ui.timetable == null
                    val mode =
                        requestedMode?.takeIf { timetable.participant || it == TimetableMode.All }
                            ?: if (timetable.participant && timetable.pickedCount > 0) {
                                TimetableMode.Mine
                            } else {
                                TimetableMode.All
                            }
                    requestedMode = null
                    ui.copy(
                        loading = false,
                        timetable = timetable,
                        mine = mine,
                        pages = pagesOf(timetable.sections),
                        mode = if (first) mode else ui.mode,
                        view = if (first) {
                            if (timetable.view == "GRID") TimetableView.Grid else TimetableView.List
                        } else {
                            ui.view
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                local.update {
                    it.copy(
                        loading = false,
                        failed = if (it.timetable ==
                            null
                        ) {
                            e
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    fun setMode(mode: TimetableMode) = local.update { it.copy(mode = mode) }

    fun setView(view: TimetableView) = local.update { it.copy(view = view) }

    fun setPage(page: Int) = local.update { it.copy(page = page) }

    /** 내 일정의 "고르기": 전체의 그 시간대로 간다 */
    fun choose(scheduleId: String?, day: Int, minutes: Int) {
        local.update { ui ->
            val sectionIndex =
                ui.timetable?.sections?.indexOfFirst { it.scheduleId == scheduleId } ?: -1
            val page = ui.pages.indexOfFirst { it.sectionIndex == sectionIndex && it.day == day }
            ui.copy(
                mode = TimetableMode.All,
                page = if (page >= 0) page else ui.page,
                focusMinutes = minutes - day * MINUTES_IN_DAY,
            )
        }
    }

    fun focusShown() = local.update { it.copy(focusMinutes = null) }

    fun noticeShown() = local.update { it.copy(notice = null) }

    /** 담거나 뺀다(골라 담는 항목만, 확정된 참가자만) */
    fun togglePick(item: TimetableItem) {
        if (item.id in local.value.busy) return
        val next = !item.picked
        setPicked(item.id, next)
        local.update { it.copy(busy = it.busy + item.id) }
        viewModelScope.launch {
            try {
                if (next) {
                    val result = api.pick(item.id)
                    local.update {
                        it.copy(
                            notice = if (result.overlapItemIds.isNotEmpty()) {
                                TimetableNotice.Overlap
                            } else {
                                TimetableNotice.Picked
                            },
                        )
                    }
                } else {
                    api.unpick(item.id)
                    local.update { it.copy(notice = TimetableNotice.Unpicked) }
                }
                // 내 일정(고를 시간대)이 달라진다
                val mine = runCatching { api.mine(activityId) }.getOrNull()
                if (mine != null) local.update { it.copy(mine = mine) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                setPicked(item.id, !next)
                local.update { it.copy(notice = TimetableNotice.PickFailed) }
            } finally {
                local.update { it.copy(busy = it.busy - item.id) }
            }
        }
    }

    private fun setPicked(itemId: String, picked: Boolean) {
        local.update { ui ->
            val timetable = ui.timetable ?: return@update ui
            val delta = if (picked) 1 else -1
            ui.copy(
                timetable = timetable.copy(
                    pickedCount = (timetable.pickedCount + delta).coerceAtLeast(0),
                    sections = timetable.sections.map { section ->
                        section.copy(
                            items = section.items.map {
                                if (it.id == itemId) it.copy(picked = picked) else it
                            },
                        )
                    },
                ),
            )
        }
    }

    private companion object {
        const val MINUTES_IN_DAY = 24 * 60

        // 전체 시간마다, 항목이 있는 날마다 한 쪽
        fun pagesOf(sections: List<TimetableSection>): List<TimetablePage> =
            sections.flatMapIndexed { index, section ->
                section.items.map { it.start.day }.distinct().sorted().map { day ->
                    TimetablePage(
                        sectionIndex = index,
                        day = day,
                        date = section.from?.date?.plusDays(day.toLong()),
                        title = section.title,
                    )
                }
            }
    }
}
