package io.wid.dearby.entities.program.ui

import androidx.compose.ui.graphics.Color
import io.wid.dearby.entities.program.Program
import io.wid.dearby.shared.ui.parseBrandColor

/** 프로그램 색, 없으면 조직 색. 둘 다 없으면 null(쓰는 쪽이 청록으로 대신한다) */
internal fun Program.brandTint(): Color? =
    parseBrandColor(brandColor) ?: parseBrandColor(organization?.brandColor ?: host?.brandColor)
