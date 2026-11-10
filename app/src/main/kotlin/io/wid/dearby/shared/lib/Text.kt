package io.wid.dearby.shared.lib

/** 앞에서 [max]개의 유니코드 문자(code point)까지. 서버는 글자 수를 이렇게 센다(profile.md "항목", inquiry.md) */
fun String.takeCodePoints(max: Int): String =
    if (codePointCount(0, length) <= max) this else substring(0, offsetByCodePoints(0, max))

/** 한 줄 칸 입력: 줄바꿈은 공백으로(붙여 넣은 여러 줄이 단어를 붙이지 않게), 다른 제어 문자는 빼고 [max]자(유니코드 문자)까지 */
fun String.singleLine(max: Int): String {
    val out = StringBuilder()
    var i = 0
    while (i < length) {
        val cp = codePointAt(i)
        i += Character.charCount(cp)
        when {
            cp == '\n'.code || cp == '\r'.code -> out.append(' ')
            !Character.isISOControl(cp) -> out.appendCodePoint(cp)
        }
    }
    return out.toString().takeCodePoints(max)
}
