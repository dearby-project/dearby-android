package io.wid.dearby.features.editprofile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.category.CategoryApi
import io.wid.dearby.entities.category.CategoryNode
import io.wid.dearby.entities.category.CategoryRef
import io.wid.dearby.entities.category.rows
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfilePatch
import io.wid.dearby.entities.profile.ProfileSaveFailure
import io.wid.dearby.shared.lib.takeCodePoints
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val OPENED = "opened"
private const val ORIGINAL = "original"
private const val SELECTED = "selected"
private const val QUERY = "query"
private const val QUERY_MAX = 30

/** 희망 직무는 5개까지다(서버가 정리한 뒤 넘으면 400) */
const val DESIRED_JOBS_MAX = 5

data class DesiredJobsUiState(val hasChanges: Boolean, val failure: ProfileSaveFailure?)

/**
 * 희망 직무 고르기 시트의 선택 · 검색 · 저장. 시트는 직업 화면 안에서 조건부로 그려져 이 모델이 시트보다 오래 사므로,
 * 시트를 열 때 [open]이 지금 값으로 채우고(이미 열려 있으면 그대로) 닫힐 때 [reset]이 비운다. 고른 id(고른 순서)와 검색어는
 * [SavedStateHandle]에 두어 회전 · 프로세스 재생성에도 남긴다. 저장은 `desiredJobIds` 통째다
 */
class DesiredJobsViewModel(
    private val saved: SavedStateHandle,
    private val store: MyProfileStore,
    private val categories: CategoryApi,
) : ViewModel() {
    private val failure = MutableStateFlow<ProfileSaveFailure?>(null)
    private val tree = MutableStateFlow<List<CategoryNode>?>(null)
    private val treeFailed = MutableStateFlow(false)

    // 입력 칸 값은 연산자를 거치지 않고 StateFlow 그대로 내보낸다
    val query: StateFlow<String> = saved.getStateFlow(QUERY, "")
    val selected: StateFlow<List<String>> = saved.getStateFlow(SELECTED, ArrayList<String>())
    val picker: StateFlow<JobPicker> = combine(tree, treeFailed, query) { nodes, failed, text ->
        when {
            nodes != null -> JobPicker.Rows(nodes.rows(text))
            failed -> JobPicker.Failed
            else -> JobPicker.Loading
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, JobPicker.Loading)
    val uiState: StateFlow<DesiredJobsUiState> =
        combine(selected, failure) { ids, failure ->
            DesiredJobsUiState(ids != saved.get<ArrayList<String>>(ORIGINAL), failure)
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            DesiredJobsUiState(false, null),
        )

    init {
        // 프로세스가 다시 만들어져 시트가 복원됐으면 나무를 다시 받는다(회전은 모델이 살아 이어진다)
        if (saved.get<Boolean>(OPENED) == true) loadTree()
    }

    /** 시트를 열 때 지금 값으로 채운다. 이미 열려 있으면(회전 · 프로세스 재생성) 그대로 둔다 */
    fun open(existing: List<CategoryRef>) {
        if (saved.get<Boolean>(OPENED) == true) return
        val ids = ArrayList(existing.map { it.id })
        saved[OPENED] = true
        saved[ORIGINAL] = ids
        saved[SELECTED] = ids
        saved[QUERY] = ""
        failure.value = null
        loadTree()
    }

    /** 시트가 닫힌다: 입력을 비운다 */
    fun reset() {
        saved[OPENED] = false
        saved[QUERY] = ""
        failure.value = null
    }

    fun onQueryChange(text: String) {
        saved[QUERY] = text.takeCodePoints(QUERY_MAX)
    }

    /** 체크를 켜고 끈다. 5개가 차면 더 켜지 않는다 */
    fun toggle(id: String) {
        val now = selected.value
        val next = when {
            id in now -> now - id
            now.size < DESIRED_JOBS_MAX -> now + id
            else -> return
        }
        saved[SELECTED] = ArrayList(next)
        failure.value = null
    }

    fun retry() = loadTree()

    suspend fun submit(): Boolean = store.runSave({ failure.value = it }) {
        failure.value = null
        update { ProfilePatch(desiredJobIds = selected.value) }
    }

    private fun loadTree() {
        treeFailed.value = false
        viewModelScope.launch {
            try {
                tree.value = categories.jobTree()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                treeFailed.value = true
            }
        }
    }
}
