package io.wid.dearby.entities.profile

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// 입력이 이만큼 멈추면 핸들을 쓸 수 있는지 묻는다
private const val HANDLE_CHECK_DELAY_MILLIS = 300L

/**
 * 핸들 입력을 따라가며 쓸 수 있는지 서버에 묻는 모델(프로필 만들기 · 핸들 바꾸기가 함께 쓴다). 형식이 맞을 때만 묻고,
 * 입력이 멈춘 뒤 한 번 묻는다. `current`는 이미 내 핸들인 값이라 묻지 않고 비운다(서버는 내 핸들에 사용 가능이라 답한다).
 * 저장 때 서버가 거절한 까닭은 [report]로 같은 자리에 올린다. 한 스레드(메인)에서만 부른다
 */
class HandleChecker(private val scope: CoroutineScope, private val profiles: ProfileApi) {
    private val _check = MutableStateFlow(HandleCheck.Empty)
    val check: StateFlow<HandleCheck> = _check.asStateFlow()
    private var job: Job? = null
    private var last: String? = null

    /** 입력이 바뀌었다(처음 값도 한 번 알린다). 같은 값이 다시 오면 다시 묻지 않는다 */
    fun onHandleChange(handle: String, current: String? = null) {
        if (handle == last) return
        last = handle
        job?.cancel()
        job = scope.launch {
            _check.value = when {
                handle.isEmpty() || handle == current -> HandleCheck.Empty

                !isHandleFormat(handle) -> HandleCheck.Invalid

                else -> {
                    _check.value = HandleCheck.Checking
                    delay(HANDLE_CHECK_DELAY_MILLIS)
                    try {
                        profiles.checkHandle(handle)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        HandleCheck.Failed
                    }
                }
            }
        }
    }

    /** 저장 때 서버가 거절한 까닭을 칸 아래에 보인다 */
    fun report(check: HandleCheck) {
        _check.value = check
    }

    /** 묻던 요청을 멈추고 비운다 */
    fun reset() {
        last = null
        job?.cancel()
        _check.value = HandleCheck.Empty
    }
}
