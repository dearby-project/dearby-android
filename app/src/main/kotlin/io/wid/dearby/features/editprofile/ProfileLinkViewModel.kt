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

private const val OPENED = "opened"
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

/** 연 때의 링크 값(주소가 비었으면 추가) */
private data class Opened(val url: String, val title: String, val isPublic: Boolean)

/**
 * 링크 한 개를 더하거나 고치는 시트의 입력과 저장. 시트는 프로필 수정 화면 안에서 조건부로 그려져 이 모델이 시트보다 오래 사므로,
 * 시트를 열 때 [open]이 연 때의 링크로 채우고(이미 열려 있으면 그대로) 닫힐 때 [reset]이 비운다. 연 때의 링크와 입력은
 * [SavedStateHandle]에 두어 회전 · 프로세스 재생성에도 남긴다. 고치기 · 지우기는 보내는 순간 연 때의 주소로 링크를 다시 찾는다
 */
class ProfileLinkViewModel(
    private val saved: SavedStateHandle,
    private val store: MyProfileStore,
) : ViewModel() {
    private val opened = MutableStateFlow(
        Opened(
            saved.get<String>(SAVED_URL).orEmpty(),
            saved.get<String>(SAVED_TITLE).orEmpty(),
            saved.get<Boolean>(SAVED_PUBLIC) ?: false,
        ),
    )
    private val failure = MutableStateFlow<ProfileSaveFailure?>(null)

    // 입력 칸 값은 연산자를 거치지 않고 StateFlow 그대로 내보낸다
    val url: StateFlow<String> = saved.getStateFlow(URL, "")
    val title: StateFlow<String> = saved.getStateFlow(TITLE, "")
    val isPublic: StateFlow<Boolean> = saved.getStateFlow(PUBLIC, false)
    val uiState: StateFlow<ProfileLinkUiState> =
        combine(url, title, isPublic, failure, opened, ::derive).stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            derive(url.value, title.value, isPublic.value, failure.value, opened.value),
        )

    /** 시트를 열 때 연 때의 링크(null이면 추가)로 채운다. 이미 열려 있으면(회전 · 프로세스 재생성) 그대로 둔다 */
    fun open(original: ProfileLink?) {
        // 시트가 닫기를 거치지 않고 빠졌으면 OPENED가 남는다: 다른 링크를 열 때는 새로 채운다
        if (saved.get<Boolean>(OPENED) == true &&
            saved.get<String>(SAVED_URL) == original?.url.orEmpty()
        ) {
            return
        }
        val next = Opened(
            original?.url.orEmpty(),
            original?.title.orEmpty(),
            original?.isPublic ?: false,
        )
        saved[OPENED] = true
        saved[SAVED_URL] = next.url
        saved[SAVED_TITLE] = next.title
        saved[SAVED_PUBLIC] = next.isPublic
        saved[URL] = next.url
        saved[TITLE] = next.title
        saved[PUBLIC] = next.isPublic
        opened.value = next
        failure.value = null
    }

    /** 시트가 닫힌다: 입력과 연 때의 값을 비운다 */
    fun reset() {
        saved[OPENED] = false
        saved[URL] = ""
        saved[TITLE] = ""
        saved[PUBLIC] = false
        failure.value = null
    }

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
        update { ProfileEditing.settingLink(link, opened.value.url.takeIf(String::isNotEmpty), it) }
    }

    private fun derive(
        url: String,
        title: String,
        isPublic: Boolean,
        failure: ProfileSaveFailure?,
        opened: Opened,
    ): ProfileLinkUiState {
        val editing = opened.url.isNotEmpty()
        val trimmedUrl = url.trim()
        val hasChanges = trimmedUrl != opened.url || title.trim() != opened.title ||
            isPublic != opened.isPublic
        return ProfileLinkUiState(
            editing = editing,
            hasChanges = hasChanges,
            canSave = trimmedUrl.isNotEmpty() && (hasChanges || !editing),
            failure = failure,
        )
    }
}
