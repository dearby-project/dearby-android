package io.wid.dearby.features.editproject

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.entities.project.PreviewFailure
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.entities.project.ProjectLimits
import io.wid.dearby.entities.project.RelatedAppPreview
import io.wid.dearby.entities.project.toPreviewFailure
import io.wid.dearby.shared.lib.singleLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val LINK = "link"
private const val NAME = "name"
private const val PREVIEW_DELAY_MILLIS = 400L

sealed interface AppPreview {
    data object Idle : AppPreview

    data object Loading : AppPreview

    /** [link]는 이 미리 보기를 받은 입력이다(입력이 바뀌었는데 낡은 미리 보기로 추가하지 않게) */
    data class Loaded(val link: String, val app: RelatedAppPreview) : AppPreview

    data class Failed(val failure: PreviewFailure) : AppPreview
}

/**
 * 관련 앱 링크 추가 시트의 입력과 미리 보기. 링크를 넣고 0.4초 멈추면 서버에 미리 보기를 묻고, 입력이 바뀌면 앞의 요청은 취소한다.
 * 입력은 [SavedStateHandle]에 두어 프로세스가 다시 만들어져도 남긴다. 시트가 프로젝트 시트 안에서 조건부로 그려져 이 모델이 시트보다
 * 오래 사므로, 시트가 닫힐 때 [reset]이 입력과 미리 보기를 비운다
 */
class AppAddViewModel(private val saved: SavedStateHandle, private val api: ProjectApi) :
    ViewModel() {
    private val _preview = MutableStateFlow<AppPreview>(AppPreview.Idle)
    private var job: Job? = null
    private var last: String? = null

    // 입력 칸 값은 연산자를 거치지 않고 StateFlow 그대로 내보낸다
    val link: StateFlow<String> = saved.getStateFlow(LINK, "")
    val name: StateFlow<String> = saved.getStateFlow(NAME, "")
    val preview: StateFlow<AppPreview> = _preview.asStateFlow()

    init {
        // 프로세스가 다시 만들어져 링크가 남아 있으면 한 번 묻는다
        if (link.value.isNotBlank()) startPreview(link.value.trim(), force = false)
    }

    fun onLinkChange(text: String) {
        val next = text.singleLine(ProjectLimits.APP_URL)
        saved[LINK] = next
        startPreview(next.trim(), force = false)
    }

    fun onNameChange(text: String) {
        saved[NAME] = text.singleLine(ProjectLimits.APP_NAME)
    }

    /** 다시 시도: 같은 링크로 새로 묻는다 */
    fun retry() = startPreview(link.value.trim(), force = true)

    fun reset() {
        job?.cancel()
        last = null
        saved[LINK] = ""
        saved[NAME] = ""
        _preview.value = AppPreview.Idle
    }

    // 링크(앞뒤 공백을 뺀 값)가 바뀔 때마다 앞의 요청을 취소하고 새로 건다
    private fun startPreview(trimmed: String, force: Boolean) {
        if (!force && trimmed == last) return
        last = trimmed
        job?.cancel()
        job = viewModelScope.launch {
            if (trimmed.isEmpty()) {
                _preview.value = AppPreview.Idle
                return@launch
            }
            _preview.value = AppPreview.Loading
            delay(PREVIEW_DELAY_MILLIS)
            _preview.value = try {
                AppPreview.Loaded(trimmed, api.preview(trimmed))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppPreview.Failed(e.toPreviewFailure())
            }
        }
    }
}
