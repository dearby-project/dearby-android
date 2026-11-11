package io.wid.dearby.shared.lib

private val WebUrlShape = Regex("""(?i)https?://[^/\s?#]+\S*""")

/**
 * 바깥으로 여는 웹 주소. http · https이고 호스트가 있을 때만 돌려준다(서버가 거른 값이어도 앱이 한 번 더 본다).
 * 앞뒤 공백은 지운다
 */
fun webUrlOrNull(text: String?): String? = text?.trim()?.takeIf(WebUrlShape::matches)

/** 링크 줄에 보이는 호스트(앞의 `www.`만 뗀다). 모양이 틀리면 null */
fun displayHost(url: String): String? {
    val host = Regex("""(?i)https?://([^/\s?#:]+)""").find(url)?.groupValues?.get(1) ?: return null
    return host.removePrefix("www.")
}
