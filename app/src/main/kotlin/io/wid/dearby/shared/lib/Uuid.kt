package io.wid.dearby.shared.lib

private val UuidShape = Regex("""[0-9a-fA-F]{8}-([0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}""")

/** UUID 모양인가. 서버 id를 경로나 쿼리에 넣기 전에 본다(조각에 `/` 등이 들어가지 않게) */
fun isUuid(text: String): Boolean = UuidShape.matches(text)
