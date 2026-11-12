package io.wid.dearby.features.editprofile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.profile.EntryKind
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileEntryItem
import io.wid.dearby.entities.profile.ProfileSaveFailure
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val OPENED = "opened"
private const val KIND = "kind"
private const val SAVED_PUBLIC = "savedPublic"
private const val PUBLIC = "public"

data class ConnectedEntryUiState(
    val changed: Boolean = false,
    /** 저장이 실패한 까닭(문장은 화면이 만든다). 고치면 지워진다 */
    val failure: ProfileSaveFailure? = null,
)

/**
 * 연결해서 들어온 항목(GitHub · 디스코드)의 공개 여부만 바꾸는 시트의 입력과 저장. 시트를 열 때 [open]이 연 때의 항목으로 채우고
 * (이미 열려 있으면 그대로) 닫힐 때 [reset]이 비운다(이 모델이 시트보다 오래 산다). 값은 [SavedStateHandle]에 남긴다
 */
class ConnectedEntryViewModel(
    private val saved: SavedStateHandle,
    private val store: MyProfileStore,
) : ViewModel() {
    private val savedPublic = MutableStateFlow(saved.get<Boolean>(SAVED_PUBLIC) ?: false)
    private val failure = MutableStateFlow<ProfileSaveFailure?>(null)

    val isPublic: StateFlow<Boolean> = saved.getStateFlow(PUBLIC, false)
    val uiState: StateFlow<ConnectedEntryUiState> =
        combine(isPublic, savedPublic, failure) { isPublic, savedPublic, failure ->
            ConnectedEntryUiState(isPublic != savedPublic, failure)
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            ConnectedEntryUiState(isPublic.value != savedPublic.value),
        )

    /** 시트를 열 때 연 때의 항목으로 채운다. 이미 열려 있으면(회전 · 프로세스 재생성) 그대로 둔다 */
    fun open(item: ProfileEntryItem) {
        // 시트가 닫기를 거치지 않고 빠졌으면 OPENED가 남는다: 다른 항목을 열 때는 새로 채운다
        if (saved.get<Boolean>(OPENED) == true && saved.get<String>(KIND) == item.kind.type) return
        saved[OPENED] = true
        saved[KIND] = item.kind.type
        saved[SAVED_PUBLIC] = item.isPublic
        saved[PUBLIC] = item.isPublic
        savedPublic.value = item.isPublic
        failure.value = null
    }

    fun reset() {
        saved[OPENED] = false
        saved[PUBLIC] = false
        failure.value = null
    }

    fun onPublicChange(isPublic: Boolean) {
        saved[PUBLIC] = isPublic
        failure.value = null
    }

    suspend fun submit(): Boolean {
        val kind = saved.get<String>(KIND)?.let(EntryKind::byType) ?: return false
        val isPublic = isPublic.value
        return store.runSave({ failure.value = it }) {
            failure.value = null
            setPublic(kind, isPublic)
        }
    }
}
