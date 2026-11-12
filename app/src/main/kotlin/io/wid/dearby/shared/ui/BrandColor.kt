package io.wid.dearby.entities.program.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.wid.dearby.entities.program.Program

private val HexColor = Regex("""#[0-9A-Fa-f]{6}""")

/** 서버의 `#RRGGBB`만 읽는다. 다른 모양이면 null */
internal fun parseBrandColor(text: String?): Color? =
    text?.takeIf(HexColor::matches)?.let { Color(it.substring(1).toLong(16) or 0xFF000000) }

/** 프로그램 색, 없으면 조직 색. 둘 다 없으면 null(쓰는 쪽이 청록으로 대신한다) */
internal fun Program.brandTint(): Color? =
    parseBrandColor(brandColor) ?: parseBrandColor(organization?.brandColor ?: host?.brandColor)

/** 밝은 바탕이라 어두운 글자가 더 잘 읽히는 색인가(흰 글자와 검은 글자의 대비가 같아지는 상대 휘도 0.179 기준) */
internal fun Color.prefersDarkText(): Boolean = luminance() > 0.179f

/** 바탕색 위에 올리는 글자색 */
internal fun Color.onBrandColor(): Color =
    if (prefersDarkText()) Color.Black.copy(alpha = 0.85f) else Color.White

/** https 주소만 불러온다(서버 값이라도 한 번 더 본다) */
internal fun httpsOrNull(url: String?): String? = url?.trim()?.takeIf { it.startsWith("https://") }
