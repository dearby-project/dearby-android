package io.wid.dearby.entities.profile

import io.wid.dearby.core.handleHint
import io.wid.dearby.core.isHandleFormat as coreIsHandleFormat

// 핸들 형식(서버 profile.md "핸들"): 영문 소문자 · 숫자 · 밑줄 묶음을 마침표 하나로 잇고 3~20자.
// 마침표는 처음 · 끝에 두거나 이어 쓸 수 없다. `@`는 값에 넣지 않고 화면에서만 앞에 붙인다.
// 형식 검사와 안내 글은 공용 코어가 정한다(웹 · iOS와 같은 규칙)

const val HANDLE_MAX_LENGTH = 20

fun isHandleFormat(handle: String): Boolean = coreIsHandleFormat(handle)

/** 형식 안내 한 줄: `3~20자, 영문 소문자·숫자·밑줄·마침표` */
fun handleFormatHint(): String = handleHint()

/** 핸들을 쓸 수 있는지 확인한 결과. 쓸 수 없는 까닭은 서버의 `reason` · 오류 `code`와 같은 이름이다 */
enum class HandleCheck { Empty, Checking, Available, Invalid, Reserved, Taken, Failed }

internal fun handleProblem(code: String?): HandleCheck? = when (code) {
    "HANDLE_INVALID" -> HandleCheck.Invalid
    "HANDLE_RESERVED" -> HandleCheck.Reserved
    "HANDLE_TAKEN" -> HandleCheck.Taken
    else -> null
}
