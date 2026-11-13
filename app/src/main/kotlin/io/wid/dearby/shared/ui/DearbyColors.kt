package io.wid.dearby.shared.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// 색 역할은 시안 "다크 모드" 노트의 표(역할 · 라이트 · 다크 · Android 역할)를 그대로 옮긴 것이다.
// 표에 없는 Material 3 칸은 가장 가까운 역할의 값으로 채워 기본 보라색이 새어 나오지 않게 한다

/** 청록 채움 면(CTA · D-day 배지 · 선택 칩). 두 모드 모두 #007F80 위에 흰 글자라 colorScheme 칸이 아니라 상수다 */
val TealFill = Color(0xFF007F80)
val OnTealFill = Color.White

// 시안에 값이 없어 정한 것: 호박 바탕(.pill.sel이 쓰지만 :root에 정의가 없다). 청록 바탕과 같은 방식으로 맞췄다
private val AmberSoftLight = Color(0xFFFBEFD9)
private val AmberSoftDark = Color(0x29F0B44C)

/** 라이트: 바탕 #FFFFFF, 면 #F1F1F4, 카드 #FFFFFF + 그림자(DearbyCard), 청록 #007F80 */
internal val DearbyLightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF007F80),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE2F1F0),
        onPrimaryContainer = Color(0xFF007F80),
        inversePrimary = Color(0xFF2FB3B4),
        secondary = Color(0xFF007F80),
        onSecondary = Color.White,
        // NavigationBar의 선택 알약이 이 칸을 쓴다: 민트 바탕 + 청록 아이콘
        secondaryContainer = Color(0xFFE2F1F0),
        onSecondaryContainer = Color(0xFF007F80),
        tertiary = Color(0xFF9A5B00),
        onTertiary = Color.White,
        tertiaryContainer = AmberSoftLight,
        onTertiaryContainer = Color(0xFF9A5B00),
        background = Color.White,
        onBackground = Color(0xFF111113),
        surface = Color.White,
        onSurface = Color(0xFF111113),
        surfaceVariant = Color(0xFFF1F1F4),
        // 보조 글자: 직업 시안이 #6E6E73으로 정했다(#86868B는 흰 바탕 대비가 모자란다). 아이콘 색 outline은 그대로다
        onSurfaceVariant = Color(0xFF6E6E73),
        surfaceTint = Color(0xFF007F80),
        inverseSurface = Color(0xFF202427),
        inverseOnSurface = Color(0xFFF2F4F5),
        error = Color(0xFFD93025),
        onError = Color.White,
        errorContainer = Color(0xFFFCE8E6),
        onErrorContainer = Color(0xFFD93025),
        outline = Color(0xFF86868B),
        outlineVariant = Color(0xFFD8D8DC),
        scrim = Color.Black,
        surfaceBright = Color.White,
        surfaceDim = Color(0xFFF1F1F4),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainer = Color(0xFFF1F1F4),
        surfaceContainerHigh = Color.White,
        surfaceContainerHighest = Color.White,
    )

/** 다크: 바탕 #0F1112, 면 #1A1D1F, 카드 #202427 + 0.5dp 테두리(DearbyCard), 청록 글자 #2FB3B4 */
internal val DearbyDarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFF2FB3B4),
        // 밝은 청록 위 글자는 바탕색으로 두면 대비가 약 7.4:1이다(흰 글자는 모자라 채움 면은 TealFill을 쓴다)
        onPrimary = Color(0xFF0F1112),
        primaryContainer = Color(0x292FB3B4),
        onPrimaryContainer = Color(0xFF2FB3B4),
        inversePrimary = Color(0xFF007F80),
        secondary = Color(0xFF2FB3B4),
        onSecondary = Color(0xFF0F1112),
        secondaryContainer = Color(0x292FB3B4),
        onSecondaryContainer = Color(0xFF2FB3B4),
        tertiary = Color(0xFFF0B44C),
        onTertiary = Color(0xFF0F1112),
        tertiaryContainer = AmberSoftDark,
        onTertiaryContainer = Color(0xFFF0B44C),
        background = Color(0xFF0F1112),
        onBackground = Color(0xFFF2F4F5),
        surface = Color(0xFF0F1112),
        onSurface = Color(0xFFF2F4F5),
        surfaceVariant = Color(0xFF1A1D1F),
        onSurfaceVariant = Color(0xFF9AA3A8),
        surfaceTint = Color(0xFF2FB3B4),
        inverseSurface = Color(0xFFF2F4F5),
        inverseOnSurface = Color(0xFF111113),
        error = Color(0xFFFF6B5F),
        onError = Color(0xFF0F1112),
        errorContainer = Color(0x29FF6B5F),
        onErrorContainer = Color(0xFFFF6B5F),
        outline = Color(0xFF9AA3A8),
        outlineVariant = Color(0x14FFFFFF),
        scrim = Color.Black,
        surfaceBright = Color(0xFF202427),
        surfaceDim = Color(0xFF0F1112),
        surfaceContainerLowest = Color(0xFF0F1112),
        surfaceContainerLow = Color(0xFF0F1112),
        surfaceContainer = Color(0xFF1A1D1F),
        surfaceContainerHigh = Color(0xFF202427),
        surfaceContainerHighest = Color(0xFF2A2E31),
    )
