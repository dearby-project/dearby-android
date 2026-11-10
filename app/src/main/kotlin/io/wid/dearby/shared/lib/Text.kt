package io.wid.dearby.shared.lib

/** 앞에서 [max]개의 유니코드 문자(code point)까지. 서버는 글자 수를 이렇게 센다(profile.md "항목", inquiry.md) */
fun String.takeCodePoints(max: Int): String =
    if (codePointCount(0, length) <= max) this else substring(0, offsetByCodePoints(0, max))
