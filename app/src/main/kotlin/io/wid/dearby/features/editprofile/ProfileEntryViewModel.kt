package io.wid.dearby.features.editprofile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.profile.EntryKind
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileEditing
import io.wid.dearby.entities.profile.ProfileEntry
import io.wid.dearby.entities.profile.ProfileEntryItem
import io.wid.dearby.entities.profile.ProfileInput
import io.wid.dearby.entities.profile.ProfileSaveFailure
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val OPENED = "opened"
private const val KIND = "kind"
private const val SAVED_VALUE = "savedValue"
private const val SAVED_PUBLIC = "savedPublic"
private const val EDITING = "editing"
private const val VALUE = "value"
private const val PUBLIC = "public"

data class ProfileEntryUiState(
    val editing: Boolean,
    val hasChanges: Boolean,
    val canSave: Boolean,
    /** 저장 · 지우기가 실패한 까닭(문장은 화면이 만든다). 폼을 고치면 지워진다 */
    val failure: ProfileSaveFailure?,
)

/** 연 때의 값(고치기이면 [editing]) */
private data class OpenedEntry(
    val kind: EntryKind?,
    val editing: Boolean,
    val value: String,
    val isPublic: Boolean,
)

/**
 * 연락처 · SNS 한 종류를 더하거나 고치는 시트의 입력과 저장. 시트는 프로필 수정 화면 안에서 조건부로 그려져 이 모델이 시트보다 오래
 * 사므로, 시트를 열 때 [open]이 연 때의 항목으로 채우고(이미 열려 있으면 그대로) 닫힐 때 [reset]이 비운다. 연 때의 값과 입력은
 * [SavedStateHandle]에 두어 회전 · 프로세스 재생성에도 남긴다
 */
class ProfileEntryViewModel(
    private val saved: SavedStateHandle,
    private val store: MyProfileStore,
) : ViewModel() {
    private val opened = MutableStateFlow(
        OpenedEntry(
            kind = saved.get<String>(KIND)?.let(EntryKind::byType),
            editing = saved.get<Boolean>(EDITING) ?: false,
            value = saved.get<String>(SAVED_VALUE).orEmpty(),
            isPublic = saved.get<Boolean>(SAVED_PUBLIC) ?: false,
        ),
    )
    private val failure = MutableStateFlow<ProfileSaveFailure?>(null)

    // 입력 칸 값은 연산자를 거치지 않고 StateFlow 그대로 내보낸다
    val value: StateFlow<String> = saved.getStateFlow(VALUE, "")
    val isPublic: StateFlow<Boolean> = saved.getStateFlow(PUBLIC, false)
    val uiState: StateFlow<ProfileEntryUiState> =
        combine(value, isPublic, failure, opened, ::derive).stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            derive(value.value, isPublic.value, failure.value, opened.value),
        )

    /** 시트를 열 때 연 때의 항목(null이면 추가)으로 채운다. 이미 열려 있으면(회전 · 프로세스 재생성) 그대로 둔다 */
    fun open(kind: EntryKind, existing: ProfileEntryItem?) {
        // 시트가 닫기를 거치지 않고 빠졌으면 OPENED가 남는다: 다른 종류를 열 때는 새로 채운다
        if (saved.get<Boolean>(OPENED) == true && saved.get<String>(KIND) == kind.type) return
        val next = OpenedEntry(
            kind,
            existing != null,
            existing?.value.orEmpty(),
            existing?.isPublic ?: false,
        )
        saved[OPENED] = true
        saved[KIND] = kind.type
        saved[EDITING] = next.editing
        saved[SAVED_VALUE] = next.value
        saved[SAVED_PUBLIC] = next.isPublic
        saved[VALUE] = next.value
        saved[PUBLIC] = next.isPublic
        opened.value = next
        failure.value = null
    }

    /** 시트가 닫힌다: 입력을 비운다 */
    fun reset() {
        saved[OPENED] = false
        saved[VALUE] = ""
        saved[PUBLIC] = false
        failure.value = null
    }

    fun onValueChange(text: String) {
        val kind = opened.value.kind ?: return
        saved[VALUE] = ProfileInput.entry(text, kind)
        failure.value = null
    }

    fun onPublicChange(isPublic: Boolean) {
        saved[PUBLIC] = isPublic
        failure.value = null
    }

    suspend fun submit(): Boolean = save(ProfileEntry(value.value.trim(), isPublic.value))

    suspend fun remove(): Boolean = save(null)

    private suspend fun save(entry: ProfileEntry?): Boolean {
        val kind = opened.value.kind ?: return false
        return store.runSave({ failure.value = it }) {
            failure.value = null
            update { ProfileEditing.setting(entry, kind, it) }
        }
    }

    private fun derive(
        value: String,
        isPublic: Boolean,
        failure: ProfileSaveFailure?,
        opened: OpenedEntry,
    ): ProfileEntryUiState {
        val trimmed = value.trim()
        val hasChanges = trimmed != opened.value || isPublic != opened.isPublic
        return ProfileEntryUiState(
            editing = opened.editing,
            hasChanges = hasChanges,
            canSave = trimmed.isNotEmpty() && (hasChanges || !opened.editing),
            failure = failure,
        )
    }
}
