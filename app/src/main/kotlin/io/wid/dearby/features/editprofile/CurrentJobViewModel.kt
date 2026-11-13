package io.wid.dearby.features.editprofile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.category.CategoryApi
import io.wid.dearby.entities.category.CategoryNode
import io.wid.dearby.entities.category.CategoryRow
import io.wid.dearby.entities.category.rows
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.organization.subtitle
import io.wid.dearby.entities.profile.CurrentJob
import io.wid.dearby.entities.profile.CurrentJobInput
import io.wid.dearby.entities.profile.CurrentJobKey
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileEditing
import io.wid.dearby.entities.profile.ProfileSaveFailure
import io.wid.dearby.entities.profile.key
import io.wid.dearby.shared.lib.takeCodePoints
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.Normalizer

private const val OPENED = "opened"
private const val ORIGINAL = "original"
private const val KEY = "key"
private const val FORM = "form"
private const val PAGE = "page"
private const val ORG_QUERY = "orgQuery"
private const val JOB_QUERY = "jobQuery"
private const val PENDING = "pending"

/** 조직 고르기에서 `이름으로 넣기` 줄을 가리키는 값(조직 id는 UUID라 겹치지 않는다) */
const val NEW_ORGANIZATION = "new"

/** 직무 고르기에서 `선택 안 함` 줄을 가리키는 값(학생처럼 직무가 없는 현직업) */
const val NO_JOB = "none"
private const val SEARCH_DEBOUNCE_MS = 300L

/** 현직업 시트의 쪽: 폼과 두 고르기. 시트 안에서 본문을 갈아끼운다 */
enum class JobPage { Form, Organization, Job }

/**
 * 폼에 고른 값. 조직은 목록에서 고르면 [organizationId]가 있고, 목록에 없어 이름으로 더하면 id 없이 [organizationName]만 있다.
 * [organizationNote]는 같은 이름을 가르는 부제다. [rankId]는 이 폼에서 고치지 않고 열 때의 값을 그대로 싣는다
 * (현직업을 통째로 보내므로 빼면 직급이 지워진다)
 */
@Serializable
data class JobForm(
    val organizationId: String? = null,
    val organizationName: String = "",
    val organizationNote: String? = null,
    val jobId: String? = null,
    val jobName: String? = null,
    val rankId: String? = null,
) {
    val hasOrganization: Boolean get() = organizationId != null || organizationName.isNotBlank()

    /** 조직을 바꾼다. 다른 조직(다른 id 또는 다른 이름)이면 직급은 비우고(직급은 조직 맥락에 붙는다) 직무는 둔다 */
    fun withOrganization(id: String?, name: String, note: String?): JobForm {
        val changed = id != organizationId || name != organizationName
        return copy(
            organizationId = id,
            organizationName = name,
            organizationNote = note,
            rankId = rankId.takeUnless { changed },
        )
    }

    fun toInput(): CurrentJobInput? {
        if (!hasOrganization) return null
        return CurrentJobInput(
            organizationId = organizationId,
            organizationName = organizationName.trim().takeIf { organizationId == null },
            jobId = jobId,
            rankId = rankId,
        )
    }

    companion object {
        fun of(job: CurrentJob) = JobForm(
            organizationId = job.organization.id,
            organizationName = job.organization.name,
            organizationNote = job.organization.subtitle(),
            jobId = job.job?.id,
            jobName = job.job?.name,
            rankId = job.rank?.id,
        )
    }
}

/** 조직 이름 검색 결과. [Idle]은 검색어가 비어 목록 없이 검색창만 보이는 상태다 */
sealed interface OrganizationSearch {
    data object Idle : OrganizationSearch

    data object Loading : OrganizationSearch

    data object Failed : OrganizationSearch

    /**
     * 첫 쪽(20개)뿐이다: 더 찾으려면 검색어를 좁힌다. [query]는 결과가 온 검색어이고, [canAdd]이면 같은 이름의 결과가 없어
     * `새로 더하기` 줄을 보인다
     */
    data class Loaded(val query: String, val items: List<Organization>, val canAdd: Boolean) :
        OrganizationSearch
}

/** 직무 나무 고르기 상태. [Rows]는 지금 검색어에 맞는 줄이다 */
sealed interface JobPicker {
    data object Loading : JobPicker

    data object Failed : JobPicker

    data class Rows(val rows: List<CategoryRow>) : JobPicker
}

data class CurrentJobUiState(
    val editing: Boolean,
    val hasChanges: Boolean,
    val canSave: Boolean,
    /** 저장 · 지우기가 실패한 까닭(문장은 화면이 만든다). 폼을 고치면 지워진다 */
    val failure: ProfileSaveFailure?,
)

/**
 * 현직업 한 건을 더하거나 고치는 시트의 폼 · 조직 검색 · 직무 고르기와 저장. 시트는 프로필 수정 화면 안에서 조건부로 그려져
 * 이 모델이 시트보다 오래 사므로, 시트를 열 때 [open]이 연 때의 줄로 채우고(이미 열려 있으면 그대로) 닫힐 때 [reset]이 비운다.
 * 폼 · 쪽 · 검색어는 [SavedStateHandle]에 두어 회전 · 프로세스 재생성에도 남긴다. 저장은 보내는 순간의 프로필에 얹어
 * 배열 전체를 만든다([ProfileEditing.settingCurrentJob])
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CurrentJobViewModel(
    private val saved: SavedStateHandle,
    private val store: MyProfileStore,
    private val organizations: OrganizationApi,
    private val categories: CategoryApi,
) : ViewModel() {
    private val formState = MutableStateFlow(readForm(FORM))
    private val original = MutableStateFlow(readForm(ORIGINAL))
    private val failure = MutableStateFlow<ProfileSaveFailure?>(null)
    private val tree = MutableStateFlow<List<CategoryNode>?>(null)
    private val treeFailed = MutableStateFlow(false)
    private val searchState = MutableStateFlow<OrganizationSearch>(OrganizationSearch.Idle)

    // 입력 칸 값은 연산자를 거치지 않고 StateFlow 그대로 내보낸다(한글 조합 중 한 프레임 늦으면 커서가 튄다)
    val orgQuery: StateFlow<String> = saved.getStateFlow(ORG_QUERY, "")
    val jobQuery: StateFlow<String> = saved.getStateFlow(JOB_QUERY, "")

    // 고르기 쪽에서 라디오로 골라 둔 것(조직 id · NEW_ORGANIZATION · 직무 id). `고르기` 단추가 폼에 반영한다
    val pending: StateFlow<String?> = saved.getStateFlow<String?>(PENDING, null)
    val form: StateFlow<JobForm> = formState.asStateFlow()
    val page: StateFlow<JobPage> = saved.getStateFlow(PAGE, JobPage.Form.name)
        .map { JobPage.valueOf(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            JobPage.valueOf(saved.get<String>(PAGE) ?: JobPage.Form.name),
        )
    val organizationSearch: StateFlow<OrganizationSearch> = searchState.asStateFlow()
    val jobPicker: StateFlow<JobPicker> = combine(tree, treeFailed, jobQuery) {
            nodes,
            failed,
            query,
        ->
        when {
            nodes != null -> JobPicker.Rows(nodes.rows(query))
            failed -> JobPicker.Failed
            else -> JobPicker.Loading
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, JobPicker.Loading)

    /** `고르기` 단추를 누를 수 있는가: 고른 것이 지금 목록에 보일 때만 */
    val canApply: StateFlow<Boolean> = combine(pending, searchState, tree, page) {
            id,
            search,
            nodes,
            page,
        ->
        when {
            id == null -> false

            page == JobPage.Organization -> (search as? OrganizationSearch.Loaded)?.let { loaded ->
                if (id == NEW_ORGANIZATION) loaded.canAdd else loaded.items.any { it.id == id }
            } == true

            page == JobPage.Job -> id == NO_JOB || nodes?.flatten()?.any { it.id == id } == true

            else -> false
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val uiState: StateFlow<CurrentJobUiState> =
        combine(formState, original, failure) { form, base, failure ->
            val editing = saved.get<Boolean>(EDITING) ?: false
            derive(form, base, failure, editing)
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            derive(formState.value, original.value, null, saved.get<Boolean>(EDITING) ?: false),
        )

    init {
        // 검색어가 멈춘 뒤에 부른다. 비면 목록 없이 검색창만 둔다
        viewModelScope.launch {
            orgQuery.map {
                it.trim()
            }.distinctUntilChanged().debounce { if (it.isEmpty()) 0 else SEARCH_DEBOUNCE_MS }
                .collectLatest { search(it) }
        }
        // 프로세스가 다시 만들어져 직무 고르기 쪽이 복원됐으면 나무를 다시 받는다(회전은 모델이 살아 이어진다)
        if (page.value == JobPage.Job) loadTree()
    }

    /** 시트를 열 때 연 때의 줄(null이면 추가)로 채운다. 이미 열려 있으면(회전 · 프로세스 재생성) 그대로 둔다 */
    fun open(existing: CurrentJob?) {
        if (saved.get<Boolean>(OPENED) == true) return
        val base = existing?.let(JobForm::of) ?: JobForm()
        saved[OPENED] = true
        saved[EDITING] = existing != null
        saved[KEY] = existing?.key?.let { Json.encodeToString(it) }
        saved[PAGE] = JobPage.Form.name
        writeForm(ORIGINAL, original, base)
        writeForm(FORM, formState, base)
        failure.value = null
    }

    /** 시트가 닫힌다: 입력을 비운다 */
    fun reset() {
        saved[OPENED] = false
        saved[PAGE] = JobPage.Form.name
        saved[ORG_QUERY] = ""
        saved[JOB_QUERY] = ""
        saved[PENDING] = null
        failure.value = null
    }

    fun showOrganizations() {
        saved[PENDING] = form.value.organizationId
        saved[PAGE] = JobPage.Organization.name
    }

    fun showJobs() {
        saved[PENDING] = form.value.jobId
        saved[PAGE] = JobPage.Job.name
        if (tree.value == null) loadTree()
    }

    /** 고르기에서 폼으로 돌아간다 */
    fun backToForm() {
        saved[PAGE] = JobPage.Form.name
        saved[PENDING] = null
        saved[ORG_QUERY] = ""
        saved[JOB_QUERY] = ""
    }

    fun onOrgQueryChange(text: String) {
        saved[ORG_QUERY] = text.takeCodePoints(ORG_QUERY_MAX)
    }

    fun onJobQueryChange(text: String) {
        saved[JOB_QUERY] = text.takeCodePoints(JOB_QUERY_MAX)
    }

    /** 라디오로 고른다(아직 폼에 반영하지 않는다) */
    fun select(id: String) {
        saved[PENDING] = id
    }

    /** `고르기`: 고른 것을 폼에 반영하고 폼으로 돌아간다. 고른 것이 목록에 보이지 않으면 아무것도 바꾸지 않는다 */
    fun applyPick() {
        val id = pending.value ?: return
        when (page.value) {
            JobPage.Organization -> applyOrganization(id)

            JobPage.Job ->
                if (id == NO_JOB) {
                    clearJob()
                } else {
                    tree.value?.flatten()?.firstOrNull { it.id == id }?.let { node ->
                        editForm { it.copy(jobId = node.id, jobName = node.name) }
                    }
                }

            JobPage.Form -> Unit
        }
        backToForm()
    }

    private fun applyOrganization(id: String) {
        val loaded = searchState.value as? OrganizationSearch.Loaded ?: return
        if (id == NEW_ORGANIZATION) {
            // 줄에 보인 검색어(결과가 온 검색어)로 더한다: 그 뒤에 더 친 글자가 섞이지 않게
            if (loaded.canAdd) editForm { it.withOrganization(null, loaded.query, null) }
        } else {
            loaded.items.firstOrNull { it.id == id }?.let { organization ->
                editForm {
                    it.withOrganization(organization.id, organization.name, organization.subtitle())
                }
            }
        }
    }

    fun clearJob() = editForm { it.copy(jobId = null, jobName = null) }

    fun retryOrganizations() {
        val query = orgQuery.value.trim()
        viewModelScope.launch { search(query) }
    }

    fun retryJobs() = loadTree()

    suspend fun submit(): Boolean = save(form.value.toInput())

    suspend fun remove(): Boolean = save(null)

    private suspend fun save(entry: CurrentJobInput?): Boolean {
        val key = saved.get<String>(KEY)?.let { Json.decodeFromString<CurrentJobKey>(it) }
        return store.runSave({ failure.value = it }) {
            failure.value = null
            update { ProfileEditing.settingCurrentJob(entry, key, it) }
        }
    }

    private suspend fun search(query: String) {
        if (query.isEmpty()) {
            searchState.value = OrganizationSearch.Idle
            return
        }
        searchState.value = OrganizationSearch.Loading
        try {
            val page = organizations.search(query)
            val canAdd = page.items.none { sameName(it.name, query) }
            searchState.value = OrganizationSearch.Loaded(query, page.items, canAdd)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            searchState.value = OrganizationSearch.Failed
        }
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

    private fun editForm(change: (JobForm) -> JobForm) {
        writeForm(FORM, formState, change(formState.value))
        failure.value = null
    }

    private fun readForm(key: String): JobForm = saved.get<String>(key)?.let {
        runCatching { Json.decodeFromString<JobForm>(it) }.getOrNull()
    }
        ?: JobForm()

    private fun writeForm(key: String, state: MutableStateFlow<JobForm>, value: JobForm) {
        saved[key] = Json.encodeToString(value)
        state.value = value
    }

    private fun derive(
        form: JobForm,
        base: JobForm,
        failure: ProfileSaveFailure?,
        editing: Boolean,
    ): CurrentJobUiState {
        val hasChanges = form != base
        return CurrentJobUiState(
            editing = editing,
            hasChanges = hasChanges,
            canSave = form.hasOrganization && (hasChanges || !editing),
            failure = failure,
        )
    }

    private fun List<CategoryNode>.flatten(): List<CategoryNode> =
        flatMap { listOf(it) + it.children.flatten() }

    // 앞뒤 공백을 지우고 한글은 조합형으로 맞춰 대소문자 없이 견준다(서버가 이름을 정리하는 규칙과 같다)
    private fun sameName(a: String, b: String): Boolean =
        Normalizer.normalize(a.trim(), Normalizer.Form.NFC)
            .equals(Normalizer.normalize(b.trim(), Normalizer.Form.NFC), ignoreCase = true)

    private companion object {
        const val EDITING = "editing"
        const val ORG_QUERY_MAX = 100
        const val ORG_NAME_MAX = 100
        const val JOB_QUERY_MAX = 30
    }
}
