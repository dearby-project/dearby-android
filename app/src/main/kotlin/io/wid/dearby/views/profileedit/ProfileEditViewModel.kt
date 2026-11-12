package io.wid.dearby.views.profileedit

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.profile.EmploymentStatus
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.PhotoFailure
import io.wid.dearby.entities.profile.ProfileEditing
import io.wid.dearby.entities.profile.ProfileInput
import io.wid.dearby.entities.profile.ProfileLimits
import io.wid.dearby.entities.profile.ProfilePatch
import io.wid.dearby.entities.profile.ProfileSaveFailure
import io.wid.dearby.entities.profile.toPhotoFailure
import io.wid.dearby.entities.project.MyProjectsState
import io.wid.dearby.entities.project.MyProjectsStore
import io.wid.dearby.features.editprofile.runSave
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.api.UploadApi
import io.wid.dearby.shared.api.UploadPurpose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private const val DRAFT = "draft"
private const val BASELINE = "baseline"

/**
 * 이름 · 소개와 소개 공개의 초안. 완료가 한 번에 저장한다. 직업(지금 상태 · 현직업)은 초안이 아니라 줄을 누르면 열리는 시트가
 * 바로 저장한다
 */
@Serializable
data class Draft(val name: String, val bio: String, val bioPublic: Boolean) {
    /** 앞뒤 공백을 지우고 값이 없는 소개의 공개는 끈다(서버 규칙과 같다). 바뀐 것을 가를 때와 보낼 때 쓴다 */
    fun normalized(): Draft {
        val trimmedBio = bio.trim()
        return Draft(
            name = name.trim(),
            bio = trimmedBio,
            bioPublic = bioPublic && trimmedBio.isNotEmpty(),
        )
    }

    companion object {
        fun of(profile: MyProfile) = Draft(
            name = profile.name,
            bio = profile.bio.orEmpty(),
            bioPublic = profile.bioPublic,
        ).normalized()
    }
}

enum class PhotoNotice { Changed, Removed }

data class ProfileEditUiState(
    val saving: Boolean = false,
    val failure: ProfileSaveFailure? = null,
    /** 저장이 끝났거나 저장할 것이 없다: 화면을 닫고 [ProfileEditViewModel.closedHandled]로 비운다 */
    val closed: Boolean = false,
    /** 저장 중이거나 사진을 올리는 중이거나 프로필 · 프로젝트를 고치는 요청이 가는 중(입력을 막는다) */
    val busy: Boolean = false,
    val projectUpdating: Boolean = false,
    /** 고른 사진을 줄여 올리고 붙이는 중이거나 사진을 지우는 중(완료 저장과 따로 간다) */
    val photoBusy: Boolean = false,
    /** false이면 사진 바꾸기를 숨긴다: 이 서버에 파일 저장소 설정이 없다(503 `STORAGE_DISABLED`) */
    val photoAvailable: Boolean = true,
    /** 사진 바꾸기가 실패한 까닭: 화면이 알림을 띄우고 [ProfileEditViewModel.photoFailureShown]으로 비운다 */
    val photoFailure: PhotoFailure? = null,
    /** 사진을 바꾸거나 지웠다: 화면이 알리고 [ProfileEditViewModel.photoNoticeShown]으로 비운다 */
    val photoNotice: PhotoNotice? = null,
    /** 지금 상태 · 공개 바꾸기가 실패한 까닭: 화면이 알림을 띄우고 [ProfileEditViewModel.jobFailureShown]으로 비운다 */
    val jobFailure: ProfileSaveFailure? = null,
    val dirty: Boolean = false,
    val canSave: Boolean = false,
)

/** 올릴 사진: 줄인 JPEG와, 올렸으면 그 업로드 id(다시 시도할 때 쓴다). 메모리에만 두고 프로세스가 죽으면 다시 고른다 */
private class PendingPhoto(val jpeg: ByteArray, var uploadId: String? = null)

/**
 * 프로필 수정의 초안과 저장. 초안과 연 때의 기준은 [SavedStateHandle]에 두어 회전 · 프로세스 재생성에도 남긴다(기준이 바뀌면
 * 바뀐 칸 판정이 흔들린다): 이미 있으면 덮지 않고, 없을 때만 프로필이 처음 불러와진 순간에 함께 찍는다.
 * 사진은 초안에 들지 않는다: 고르면 [changePhoto]가 완료와 따로 바로 올려 붙인다. [prepare]는 고른 그림을 올릴 JPEG 바이트로
 * 줄이고(읽을 수 없으면 null), 이 모델이 안드로이드 문맥을 쥐지 않게 화면이 만들어 넘긴다
 */

class ProfileEditViewModel(
    private val saved: SavedStateHandle,
    private val store: MyProfileStore,
    private val projectsStore: MyProjectsStore,
    private val uploads: UploadApi,
    private val prepare: suspend (Uri) -> ByteArray?,
) : ViewModel() {
    private val rest = MutableStateFlow(ProfileEditUiState())
    private var pendingPhoto: PendingPhoto? = null

    // 입력 칸 값은 연산자를 거치지 않고 바로 내보낸다(한글 조합 중에 한 프레임 늦으면 커서가 튄다)
    // 값은 StateFlow가 들고 바뀔 때마다 SavedStateHandle에 문자열(JSON)로 함께 적는다. 그 꼴은 받는 쪽이 확실하다
    private val draftState = MutableStateFlow(read(DRAFT))
    private val baseline = MutableStateFlow(read(BASELINE))
    val draft: StateFlow<Draft?> = draftState.asStateFlow()

    val uiState: StateFlow<ProfileEditUiState> = combine(
        rest,
        draft,
        baseline,
        store.updating,
        projectsStore.updating,
        ::derive,
    ).stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        derive(
            rest.value,
            draft.value,
            baseline.value,
            store.updating.value,
            projectsStore.updating.value,
        ),
    )

    init {
        // 진입은 Loaded일 때만 열리지만, 프로세스가 다시 만들어져 아직 비어 있으면 한 번 묻는다
        if (store.state.value is MyProfileState.Loading) viewModelScope.launch { store.load() }
        // 설정에서 곧바로 열려 프로젝트 목록을 아직 묻지 않았으면 한 번 묻는다
        if (projectsStore.state.value is MyProjectsState.Loading) {
            viewModelScope.launch { projectsStore.load() }
        }
        if (baseline.value == null) {
            viewModelScope.launch {
                val loaded = store.state.first { it is MyProfileState.Loaded }
                    as MyProfileState.Loaded
                if (baseline.value == null) {
                    val opened = Draft.of(loaded.profile)
                    write(BASELINE, baseline, opened)
                    write(DRAFT, draftState, opened)
                }
            }
        }
    }

    fun onNameChange(text: String) = edit {
        it.copy(name = ProfileInput.line(text, ProfileLimits.NAME))
    }

    fun onBioChange(text: String) = edit {
        val bio = ProfileInput.bio(text)
        it.copy(bio = bio, bioPublic = it.bioPublic && bio.isNotBlank())
    }

    fun onBioPublicChange(isPublic: Boolean) = edit {
        it.copy(bioPublic = isPublic)
    }

    fun reloadProjects() {
        viewModelScope.launch { projectsStore.load() }
    }

    fun save() {
        if (rest.value.saving) return
        val next = draftState.value?.normalized() ?: return
        val base = baseline.value ?: return
        if (next == base) return rest.update { it.copy(closed = true) }
        rest.update { it.copy(saving = true, failure = null) }
        viewModelScope.launch {
            try {
                // 바꾼 칸만 보낸다: 건드리지 않은 칸을 다른 기기에서 바뀐 값 위에 덮어쓰지 않는다
                val patch = ProfilePatch(
                    name = next.name.takeIf { it != base.name },
                    bio = next.bio.takeIf { it != base.bio },
                    bioPublic = next.bioPublic.takeIf { it != base.bioPublic },
                )
                val done = store.runSave(
                    onFailure = { failure -> rest.update { it.copy(failure = failure) } },
                ) {
                    update { patch }
                }
                if (done) rest.update { it.copy(closed = true) }
            } finally {
                rest.update { it.copy(saving = false) }
            }
        }
    }

    /**
     * 지금 상태를 바로 바꾼다(null이면 비운다). 무직으로 바꾸면 현직업도 함께 지운다. 다른 저장이 가는 중이면 무시하고,
     * 실패하면 [ProfileEditUiState.jobFailure]로 알린다
     */
    fun changeEmployment(status: EmploymentStatus?) =
        saveJob { update { ProfileEditing.settingEmployment(status, it) } }

    /** 직업(지금 상태 · 현직업 · 희망 직무)의 공개를 바로 바꾼다 */
    fun changeJobPublic(isPublic: Boolean) =
        saveJob { update { ProfilePatch(jobPublic = isPublic) } }

    private fun saveJob(block: suspend MyProfileStore.() -> Unit) {
        if (rest.value.saving || store.updating.value) return
        rest.update { it.copy(jobFailure = null) }
        viewModelScope.launch {
            store.runSave(onFailure = { failure ->
                rest.update { it.copy(jobFailure = failure) }
            }, block)
        }
    }

    fun jobFailureShown() = rest.update { it.copy(jobFailure = null) }

    /**
     * 고른 사진을 줄여 올리고 프로필에 붙인다(서버 profile.md "사진", 웹 photo.ts와 같은 흐름). 이미 올리는 중이거나 다른 저장이
     * 가는 중이면 무시한다. 실패하면 [retryPhoto]가 실패한 단계부터 다시 한다. 저장소 설정이 없으면(503) 사진 바꾸기를 숨긴다
     */
    fun changePhoto(uri: Uri) = startPhoto {
        pendingPhoto = null
        val jpeg = prepare(uri)
        if (jpeg == null) photoFailed(PhotoFailure.Unusable) else send(PendingPhoto(jpeg))
    }

    /** 사진을 지운다(`PATCH /v1/profiles/me {imageUploadId: null}`). 실패해도 올리던 사진은 없으므로 다시 시도는 없다 */
    fun removePhoto() = startPhoto {
        pendingPhoto = null
        try {
            store.update { ProfilePatch.withoutPhoto() }
            rest.update { it.copy(photoNotice = PhotoNotice.Removed) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            photoFailed(PhotoFailure.RemoveFailed((e as? ApiException)?.detail))
        }
    }

    /** 실패한 사진을 다시 올린다: 저장(PATCH)만 실패했으면 같은 업로드 id로 저장만, 그 밖에는 올릴 주소부터 새로 한다 */
    fun retryPhoto() {
        pendingPhoto?.let { photo -> startPhoto { send(photo) } }
    }

    private fun startPhoto(work: suspend () -> Unit) {
        if (rest.value.photoBusy || rest.value.saving || store.updating.value) return
        rest.update { it.copy(photoBusy = true, photoFailure = null) }
        viewModelScope.launch {
            try {
                work()
            } finally {
                rest.update { it.copy(photoBusy = false) }
            }
        }
    }

    private suspend fun send(photo: PendingPhoto) {
        pendingPhoto = photo
        try {
            val uploadId = photo.uploadId ?: uploads
                .upload(UploadPurpose.PROFILE_IMAGE, "image/jpeg", photo.jpeg)
                .also { photo.uploadId = it }
            store.update { ProfilePatch.photo(uploadId) }
            pendingPhoto = null
            rest.update { it.copy(photoNotice = PhotoNotice.Changed) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 올린 id는 한 번만 붙는다: 저장이 연결 실패 · 5xx로 끝났을 때만 다시 쓰고 그 밖에는 새로 올린다
            if (!(e is IOException || (e is ApiException && e.status >= 500))) photo.uploadId = null
            photoFailed(e.toPhotoFailure())
        }
    }

    private fun photoFailed(failure: PhotoFailure) = rest.update {
        it.copy(
            photoFailure = failure,
            photoAvailable = it.photoAvailable && failure != PhotoFailure.StorageDisabled,
        )
    }

    fun photoFailureShown() = rest.update { it.copy(photoFailure = null) }

    fun photoNoticeShown() = rest.update { it.copy(photoNotice = null) }

    fun failureShown() = rest.update { it.copy(failure = null) }

    fun closedHandled() = rest.update { it.copy(closed = false) }

    private fun edit(change: (Draft) -> Draft) {
        val current = draftState.value ?: return
        write(DRAFT, draftState, change(current))
    }

    private fun read(key: String): Draft? =
        saved.get<String>(key)?.let { runCatching { Json.decodeFromString<Draft>(it) }.getOrNull() }

    private fun write(key: String, state: MutableStateFlow<Draft?>, value: Draft) {
        saved[key] = Json.encodeToString(value)
        state.value = value
    }

    private fun derive(
        rest: ProfileEditUiState,
        draft: Draft?,
        baseline: Draft?,
        profileUpdating: Boolean,
        projectUpdating: Boolean,
    ): ProfileEditUiState {
        val busy = rest.saving || rest.photoBusy || profileUpdating
        val next = draft?.normalized()
        return rest.copy(
            busy = busy,
            projectUpdating = projectUpdating,
            dirty = next != baseline,
            canSave = next != null && next.name.isNotEmpty() && !busy,
        )
    }
}
