package io.wid.dearby.features.editprofile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.category.CategoryApi
import io.wid.dearby.entities.category.CategoryNode
import io.wid.dearby.entities.category.CategoryRow
import io.wid.dearby.entities.category.OrganizationRanks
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
import kotlinx.coroutines.Job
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
private const val CATEGORY_QUERY = "categoryQuery"
private const val SEARCH_DEBOUNCE_MS = 300L

/** 현직업 시트의 쪽: 폼과 세 고르기(조직 · 직무 · 직급). 시트 안에서 본문을 갈아끼운다 */
enum class JobPage { Form, Organization, Job, Rank }

/**
 * 폼에 고른 값. 조직은 목록에서 고르면 [organizationId]가 있고, 목록에 없어 이름으로 더하면 id 없이 [organizationName]만 있다.
 * [organizationNote]는 같은 이름을 가르는 부제다. 직무 · 직급은 선택이다(현직업을 통째로 보내므로 [rankId]를 빼면 직급이 지워진다)
 */
@Serializable
data class JobForm(
    val organizationId: String? = null,
    val organizationName: String = "",
    val organizationNote: String? = null,
    val jobId: String? = null,
    val jobName: String? = null,
    val rankId: String? = null,
    val rankName: String? = null,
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
            rankName = rankName.takeUnless { changed },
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
            rankName = job.rank?.name,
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

/** 직급 좁힌 보기의 출처 한 줄: 조직에 붙인 직급이면 [name]은 그 조직 이름, 종류 기본값이면 갈래 이름(회사 · 대학교 …)이다 */
data class RankSource(val name: String, val ofOrganization: Boolean)

/**
 * 직무 · 직급 나무 고르기 상태. [Rows]는 지금 검색어에 맞는 줄이다. 직급은 조직에서 쓸 직급 조각으로 좁힌 보기이면
 * [Rows.source]가 있고 그때만 `다른 직급 찾기`로 전체 나무로 넓힌다. [Rows.headers]이면 맨 위 단계(갈래)는
 * 소제목이라 고르지 않는다
 */
sealed interface TreePicker {
    data object Loading : TreePicker

    data object Failed : TreePicker

    data class Rows(
        val rows: List<CategoryRow>,
        val source: RankSource? = null,
        val headers: Boolean = false,
    ) : TreePicker
}

data class CurrentJobUiState(
    val editing: Boolean,
    val hasChanges: Boolean,
    val canSave: Boolean,
    /** 저장 · 지우기가 실패한 까닭(문장은 화면이 만든다). 폼을 고치면 지워진다 */
    val failure: ProfileSaveFailure?,
)

/**
 * 현직업 한 건을 더하거나 고치는 시트의 폼 · 조직 검색 · 직무 · 직급 고르기와 저장. 시트는 프로필 수정 화면 안에서 조건부로 그려져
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
    private val jobTree = MutableStateFlow<List<CategoryNode>?>(null)
    private val jobTreeFailed = MutableStateFlow(false)

    // 직급: 고른 조직에서 쓸 직급 조각(없으면 null) · 전체 나무 · 전체 나무로 넓혔는가 · 받기 실패
    private val organizationRanks = MutableStateFlow<OrganizationRanks?>(null)
    private val rankTree = MutableStateFlow<List<CategoryNode>?>(null)
    private val rankBroadened = MutableStateFlow(false)
    private val rankFailed = MutableStateFlow(false)
    private var ranksJob: Job? = null
    private val searchState = MutableStateFlow<OrganizationSearch>(OrganizationSearch.Idle)

    // 입력 칸 값은 연산자를 거치지 않고 StateFlow 그대로 내보낸다(한글 조합 중 한 프레임 늦으면 커서가 튄다)
    val orgQuery: StateFlow<String> = saved.getStateFlow(ORG_QUERY, "")
    val categoryQuery: StateFlow<String> = saved.getStateFlow(CATEGORY_QUERY, "")
    val form: StateFlow<JobForm> = formState.asStateFlow()
    val page: StateFlow<JobPage> = saved.getStateFlow(PAGE, JobPage.Form.name)
        .map { JobPage.valueOf(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            JobPage.valueOf(saved.get<String>(PAGE) ?: JobPage.Form.name),
        )
    val organizationSearch: StateFlow<OrganizationSearch> = searchState.asStateFlow()
    val jobPicker: StateFlow<TreePicker> =
        combine(jobTree, jobTreeFailed, categoryQuery) { nodes, failed, query ->
            when {
                nodes != null -> TreePicker.Rows(nodes.rows(query))
                failed -> TreePicker.Failed
                else -> TreePicker.Loading
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, TreePicker.Loading)
    val rankPicker: StateFlow<TreePicker> = combine(
        organizationRanks,
        rankTree,
        rankBroadened,
        rankFailed,
        categoryQuery,
        ::rankPickerOf,
    ).stateIn(viewModelScope, SharingStarted.Eagerly, TreePicker.Loading)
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
        // 프로세스가 다시 만들어져 고르기 쪽이 복원됐으면 목록을 다시 받는다(회전은 모델이 살아 이어진다)
        when (page.value) {
            JobPage.Job -> loadJobTree()
            JobPage.Rank -> loadRanks()
            else -> Unit
        }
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
        saved[CATEGORY_QUERY] = ""
        failure.value = null
    }

    fun showOrganizations() {
        saved[PAGE] = JobPage.Organization.name
    }

    fun showJobs() {
        saved[PAGE] = JobPage.Job.name
        if (jobTree.value == null) loadJobTree()
    }

    /** 직급 고르기를 연다: 목록에서 고른 조직이면 그 조직에서 쓸 직급을 먼저, 아니면(이름으로 더하는 중) 전체 나무 */
    fun showRanks() {
        saved[PAGE] = JobPage.Rank.name
        organizationRanks.value = null
        rankBroadened.value = false
        loadRanks()
    }

    /** `다른 직급 찾기`: 조직에서 쓸 직급 조각에서 전체 나무로 넓힌다 */
    fun broadenRanks() {
        rankBroadened.value = true
        loadRanks()
    }

    /** 고르기에서 폼으로 돌아간다 */
    fun backToForm() {
        saved[PAGE] = JobPage.Form.name
        saved[ORG_QUERY] = ""
        saved[CATEGORY_QUERY] = ""
    }

    fun onOrgQueryChange(text: String) {
        saved[ORG_QUERY] = text.takeCodePoints(ORG_QUERY_MAX)
    }

    fun onCategoryQueryChange(text: String) {
        saved[CATEGORY_QUERY] = text.takeCodePoints(CATEGORY_QUERY_MAX)
    }

    fun pickOrganization(organization: Organization) {
        editForm {
            it.withOrganization(organization.id, organization.name, organization.subtitle())
        }
        backToForm()
    }

    /** 목록에 없는 조직을 검색어 그대로 이름으로 더한다(id 없이 보낸다) */
    fun addOrganizationByName() {
        // 줄에 보인 검색어(결과가 온 검색어)로 더한다: 그 뒤에 더 친 글자가 섞이지 않게
        val name = (searchState.value as? OrganizationSearch.Loaded)?.query ?: return
        editForm { it.withOrganization(null, name, null) }
        backToForm()
    }

    fun pickJob(node: CategoryNode) {
        editForm { it.copy(jobId = node.id, jobName = node.name) }
        backToForm()
    }

    fun clearJob() = editForm { it.copy(jobId = null, jobName = null) }

    fun pickRank(node: CategoryNode) {
        editForm { it.copy(rankId = node.id, rankName = node.name) }
        backToForm()
    }

    fun clearRank() = editForm { it.copy(rankId = null, rankName = null) }

    fun retryOrganizations() {
        val query = orgQuery.value.trim()
        viewModelScope.launch { search(query) }
    }

    fun retryJobs() = loadJobTree()

    fun retryRanks() = loadRanks()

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

    private fun loadJobTree() {
        jobTreeFailed.value = false
        viewModelScope.launch {
            try {
                jobTree.value = categories.jobTree()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                jobTreeFailed.value = true
            }
        }
    }

    // 좁힌 보기를 아직 안 받았으면 조직에서 쓸 직급부터(조직 id가 없거나 쓸 직급이 없으면 전체 나무로 넓힌다), 넓혔으면 전체 나무를 받는다
    private fun loadRanks() {
        // 앞의 받기가 끝나기 전에 다시 열면 낡은 응답이 새 상태를 덮지 않게 앞의 것을 취소한다
        ranksJob?.cancel()
        rankFailed.value = false
        ranksJob = viewModelScope.launch {
            try {
                if (!rankBroadened.value && organizationRanks.value == null) {
                    val narrow = formState.value.organizationId?.let { ranksOf(it) }
                    organizationRanks.value = narrow
                    if (narrow?.rankCategory == null) rankBroadened.value = true
                }
                if (rankBroadened.value && rankTree.value == null) {
                    rankTree.value = categories.rankTree()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                rankFailed.value = true
            }
        }
    }

    // 조직에서 쓸 직급을 못 받아도 막지 않는다: null이면 전체 나무로 간다
    private suspend fun ranksOf(organizationId: String): OrganizationRanks? = try {
        categories.ranksFor(organizationId)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun rankPickerOf(
        narrow: OrganizationRanks?,
        tree: List<CategoryNode>?,
        broadened: Boolean,
        failed: Boolean,
        query: String,
    ): TreePicker {
        val root = narrow?.rankCategory
        return when {
            failed -> TreePicker.Failed

            !broadened && root != null -> {
                // 뿌리 자신은 소제목 자리라 고르지 않는다(자손이 없으면 뿌리가 곧 직급이다)
                val rows = root.children.ifEmpty { listOf(root) }.rows(query)
                val source =
                    narrow.sourceOrganization?.let { RankSource(it.name, ofOrganization = true) }
                        ?: RankSource(root.name, ofOrganization = false)
                TreePicker.Rows(rows, source)
            }

            broadened && tree != null -> {
                // 자식이 있는 맨 위 단계(갈래)는 소제목이다: 둘러볼 때만 보이고 검색 결과에서는 뺀다.
                // 자식이 없는 맨 위 노드(잎)는 그것이 곧 직급이라 고를 수 있다
                val rows = tree.rows(query).filter {
                    query.isBlank() || it.path.isNotEmpty() || it.node.children.isEmpty()
                }
                TreePicker.Rows(rows, headers = true)
            }

            else -> TreePicker.Loading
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

    // 앞뒤 공백을 지우고 한글은 조합형으로 맞춰 대소문자 없이 견준다(서버가 이름을 정리하는 규칙과 같다)
    private fun sameName(a: String, b: String): Boolean =
        Normalizer.normalize(a.trim(), Normalizer.Form.NFC)
            .equals(Normalizer.normalize(b.trim(), Normalizer.Form.NFC), ignoreCase = true)

    private companion object {
        const val EDITING = "editing"
        const val ORG_QUERY_MAX = 100
        const val ORG_NAME_MAX = 100
        const val CATEGORY_QUERY_MAX = 30
    }
}
