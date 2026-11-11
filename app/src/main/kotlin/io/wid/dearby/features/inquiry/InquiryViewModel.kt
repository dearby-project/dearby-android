package io.wid.dearby.features.inquiry

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.takeCodePoints
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val EMAIL_MAX_LENGTH = 254
private const val CONTENT_MAX_LENGTH = 2000
private const val TYPED_EMAIL = "typedEmail"
private const val CONTENT = "content"

// 서버는 모양만 본다: 공백과 @가 없는 앞부분, @, 점이 든 도메인(inquiry.md). 나머지 검사는 서버의 400과 detail에 맡긴다
private val EmailShape = Regex("""[^\s@]+@[^\s@]+\.[^\s@]+""")

sealed interface InquiryProblem {
    data object EmailShape : InquiryProblem

    data object RateLimited : InquiryProblem

    data object Failed : InquiryProblem

    /** 서버가 준 사용자에게 보여도 되는 문장(400) */
    data class Server(val detail: String) : InquiryProblem
}

data class InquiryUiState(
    val sending: Boolean = false,
    val problem: InquiryProblem? = null,
    /** 보냈다는 신호. 시트를 내린 뒤 [InquiryViewModel.reset]이 비운다 */
    val sent: Boolean = false,
)

/**
 * 지원팀 문의 시트의 입력과 보내기. 입력은 [SavedStateHandle]에 두어 프로세스가 다시 만들어져도 남긴다.
 * 시트는 설정 화면 안에서 조건부로 그려져 이 모델이 시트보다 오래 살므로, 시트가 닫힐 때 [reset]으로 입력과 상태를 비운다
 */
class InquiryViewModel(private val saved: SavedStateHandle, private val inquiries: InquiryApi) :
    ViewModel() {
    private val rest = MutableStateFlow(InquiryUiState())
    private var work: Job? = null

    // 입력 칸 값은 map · combine 같은 연산자를 거치지 않고 StateFlow 그대로 내보낸다(한글 조합 중 지연을 더하지 않는다).
    // typedEmail이 null이면 이메일 칸을 아직 건드리지 않아 미리 채운 값을 보인다
    val typedEmail: StateFlow<String?> = saved.getStateFlow<String?>(TYPED_EMAIL, null)
    val content: StateFlow<String> = saved.getStateFlow(CONTENT, "")
    val uiState: StateFlow<InquiryUiState> = rest.asStateFlow()

    fun onEmailChange(email: String) {
        saved[TYPED_EMAIL] = email.take(EMAIL_MAX_LENGTH)
        rest.update { it.copy(problem = null) }
    }

    fun onContentChange(content: String) {
        saved[CONTENT] = content.takeCodePoints(CONTENT_MAX_LENGTH)
        rest.update { it.copy(problem = null) }
    }

    fun send(prefillEmail: String) {
        val email = (saved.get<String>(TYPED_EMAIL) ?: prefillEmail).trim()
        if (!EmailShape.matches(email)) {
            rest.update { it.copy(problem = InquiryProblem.EmailShape) }
            return
        }
        rest.update { it.copy(sending = true, problem = null) }
        work = viewModelScope.launch {
            try {
                inquiries.send(email, saved.get<String>(CONTENT).orEmpty().trim())
                rest.update { it.copy(sent = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                val problem = when {
                    e.status == 429 -> InquiryProblem.RateLimited
                    e.status == 400 && e.detail != null -> InquiryProblem.Server(e.detail)
                    else -> InquiryProblem.Failed
                }
                rest.update { it.copy(problem = problem) }
            } catch (_: Exception) {
                rest.update { it.copy(problem = InquiryProblem.Failed) }
            } finally {
                rest.update { it.copy(sending = false) }
            }
        }
    }

    fun reset() {
        work?.cancel()
        saved[TYPED_EMAIL] = null
        saved[CONTENT] = ""
        rest.value = InquiryUiState()
    }
}
