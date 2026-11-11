package io.wid.dearby.features.editprofile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.profile.LinkEntry
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileEditing
import io.wid.dearby.entities.profile.ProfileInput
import io.wid.dearby.entities.profile.ProfileLimits
import io.wid.dearby.entities.profile.ProfileLink
import io.wid.dearby.entities.profile.ProfileSaveFailure
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val URL = "url"
private const val TITLE = "title"
private const val PUBLIC = "public"
private const val SAVED_URL = "savedUrl"
private const val SAVED_TITLE = "savedTitle"
private const val SAVED_PUBLIC = "savedPublic"

data class ProfileLinkUiState(
    val editing: Boolean,
    val hasChanges: Boolean,
    val canSave: Boolean,
    /** 저장 · 지우기가 실패한 까닭(문장은 화면이 만든다). 폼을 고치면 지워진다 */
    val failure: ProfileSaveFailure?,
)

/**
 * 링크 한 개를 더하거나 고치는 시트의 입력과 저장. 연 때의 링크(주소 · 이름 · 공개)와 입력은 [SavedStateHandle]에 두어 회전 ·
 * 프로세스 재생성에도 남긴다. 고치기 · 지우기는 보내는 순간 연 때의 주소로 링크를 다시 찾는다. 시트를 열 때마다 새 키로 만들어진다
 */
class ProfileLinkViewModel(
    private val saved: SavedStateHandle,
    original: ProfileLink?,
    private val store: MyProfileStore,
) : ViewModel() {
    // 연 때의 값(주소가 비었으면 추가). 한 번만 적고 다시 덮지 않는다
    private val savedUrl: String = saved.get<String>(SAVED_URL) ?: original?.url.orEmpty().also {
        saved[SAVED_URL] = it
        saved[SAVED_TITLE] = original?.title.orEmpty()
        saved[SAVED_PUBLIC] = original?.isPublic ?: false
    }
    private val savedTitle: String = saved.get<String>(SAVED_TITLE).orEmpty()
    private val savedPublic: Boolean = saved.get<Boolean>(SAVED_PUBLIC) ?: false
    private val editing = savedUrl.isNotEmpty()
    private val failure = MutableStateFlow<ProfileSaveFailure?>(null)

    // 입력 칸 값은 연산자를 거치지 않고 StateFlow 그대로 내보낸다
    val url: StateFlow<String> = saved.getStateFlow(URL, savedUrl)
    val title: StateFlow<String> = saved.getStateFlow(TITLE, savedTitle)
    val isPublic: StateFlow<Boolean> = saved.getStateFlow(PUBLIC, savedPublic)
    val uiState: StateFlow<ProfileLinkUiState> =
        combine(url, title, isPublic, failure, ::derive).stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            derive(url.value, title.value, isPublic.value, failure.value),
        )

    fun onUrlChange(text: String) {
        saved[URL] = ProfileInput.line(text, ProfileLimits.LINK_URL)
        failure.value = null
    }

    fun onTitleChange(text: String) {
        saved[TITLE] = ProfileInput.line(text, ProfileLimits.LINK_TITLE)
        failure.value = null
    }

    fun onPublicChange(isPublic: Boolean) {
        saved[PUBLIC] = isPublic
        failure.value = null
    }

    suspend fun submit(): Boolean {
        val title = title.value.trim()
        return save(LinkEntry(url.value.trim(), title.ifEmpty { null }, isPublic.value))
    }

    suspend fun remove(): Boolean = save(null)

    private suspend fun save(link: LinkEntry?): Boolean = store.runSave({ failure.value = it }) {
        failure.value = null
        update { ProfileEditing.settingLink(link, savedUrl.takeIf { editing }, it) }
    }

    private fun derive(
        url: String,
        title: String,
        isPublic: Boolean,
        failure: ProfileSaveFailure?,
    ): ProfileLinkUiState {
        val trimmedUrl = url.trim()
        val hasChanges =
            trimmedUrl != savedUrl || title.trim() != savedTitle || isPublic != savedPublic
        return ProfileLinkUiState(
            editing = editing,
            hasChanges = hasChanges,
            canSave = trimmedUrl.isNotEmpty() && (hasChanges || !editing),
            failure = failure,
        )
    }
}
