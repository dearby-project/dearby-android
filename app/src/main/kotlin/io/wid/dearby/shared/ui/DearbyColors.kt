package io.wid.dearby.shared.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 색 값의 원천은 웹 디자인 시스템(dearby-design-system `src/styles.css`의 토큰)이다. 토큰 → Material 3 칸 대응은 README "테마"의 표에 있다.
// 웹은 회색 채움을 쓰지 않으므로(muted = background) 면 칸(surfaceVariant · surfaceContainer*)은 모두 바탕색이고,
// 구분은 그림자(라이트) · 가는 선(다크) · 여백으로 한다. 토큰에 없는 Material 3 칸은 가장 가까운 토큰 값으로 채워 기본 보라색이 새지 않게 한다

/** 청록 채움 면(웹 `primary`: CTA · D-day 배지 · 켜진 스위치 · 체크). 두 모드 모두 #007F80 위에 흰 글자라 colorScheme 칸이 아니라 상수다 */
val TealFill = Color(0xFF007F80)
val OnTealFill = Color.White

// 다크는 그림자가 보이지 않아 밝기로 높이를 나타낸다(2026-11-16 사용자 결정, 웹 styles.css `.dk`):
// 바탕 #0F1112 → 카드 #171A1B → 조작 면 · 떠 있는 면(메뉴 · 스낵바) #1F2325. 라이트는 셋 다 바탕색(흰색)이고 그림자로 띄운다
private val CardFillDark = Color(0xFF171A1B)
private val ControlFillDark = Color(0xFF1F2325)

/** 카드 면(웹 `card`): 섹션 카드 · 줄 묶음처럼 누르지 않는 면. 라이트는 바탕색, 다크는 한 단계 밝은 #171A1B */
@Composable
fun cardFill(): Color = if (isDearbyDark()) CardFillDark else MaterialTheme.colorScheme.background

/**
 * 조작 면(웹 `control`): 바탕색 버튼 · 타일처럼 누를 수 있는 중립 면과, 메뉴 · 스낵바처럼 떠 있는 면(웹 `popover` · `toast`).
 * 라이트는 바탕색, 다크는 두 단계 밝은 #1F2325
 */
@Composable
fun controlFill(): Color =
    if (isDearbyDark()) ControlFillDark else MaterialTheme.colorScheme.background

/** 다크 조작 면의 위쪽 안쪽 1dp 밝은 선(웹 다크 `shadow-control`의 `inset 0 1px 0`: 흰색 8%) */
internal val DarkTopLine = Color.White.copy(alpha = 0.08f)

/** 다크에서 그림자 대신 두르는 0.5dp 선(웹 다크 `shadow-control` · `shadow-card`: 흰색 6%) */
internal val DarkHairline = Color.White.copy(alpha = 0.06f)

/** 라이트에서 그림자와 함께 두르는 0.5dp 선(웹 `shadow-control`의 둘째 층: 검정 3%) */
internal val LightHairline = Color.Black.copy(alpha = 0.03f)

// 웹 `mint`의 다크 값: accent 16%를 바탕 위에 합친 불투명 색. 떠 있는 채움 컨트롤 뒤가 비치지 않는다
private val MintFillDark = Color(0xFF142B2C)

/** 민트 채움 컨트롤의 면(웹 `mint`): 라이트 #E2F1F0, 다크는 불투명 #142B2C. 글자는 onPrimaryContainer(웹 `mint-foreground`) */
@Composable
fun mintFill(): Color =
    if (isDearbyDark()) MintFillDark else MaterialTheme.colorScheme.primaryContainer

/** 라이트: 바탕 · 카드 #FFFFFF(구분은 그림자), 청록 글자 #007F80, 민트 위 청록 글자 #007172 */
internal val DearbyLightColors: ColorScheme =
    lightColorScheme(
        // primary는 청록 "글자" 칸(웹 accent-foreground)이다. 채움 면은 TealFill을 쓴다(라이트는 값이 같다)
        primary = Color(0xFF007F80),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE2F1F0),
        // 민트 면 위 청록 글자(웹 mint-foreground): #007F80은 민트 위 대비가 4.16:1이라 조금 진한 값을 쓴다
        onPrimaryContainer = Color(0xFF007172),
        inversePrimary = Color(0xFF2FB3B4),
        secondary = Color(0xFF007F80),
        onSecondary = Color.White,
        // NavigationBar의 선택 알약 · 진행 막대의 트랙이 이 칸을 쓴다: 민트 바탕 + 민트 위 청록
        secondaryContainer = Color(0xFFE2F1F0),
        onSecondaryContainer = Color(0xFF007172),
        // 호박은 상태 캡션 글자만(웹 amber). 호박 채움 면은 없어 container는 바탕색이다
        tertiary = Color(0xFF9A5B00),
        onTertiary = Color.White,
        tertiaryContainer = Color.White,
        onTertiaryContainer = Color(0xFF9A5B00),
        background = Color.White,
        onBackground = Color(0xFF111113),
        surface = Color.White,
        onSurface = Color(0xFF111113),
        surfaceVariant = Color.White,
        onSurfaceVariant = Color(0xFF6E6E73),
        // 높이에 따른 청록 덧칠(tonal elevation)을 끈다: 면과 같은 색을 덧칠하면 흰색 그대로다
        surfaceTint = Color.White,
        inverseSurface = Color(0xFF111113),
        inverseOnSurface = Color.White,
        error = Color(0xFFD93025),
        onError = Color.White,
        // 웹 Badge destructive의 면: 빨강 10%
        errorContainer = Color(0x1AD93025),
        onErrorContainer = Color(0xFFD93025),
        // 테두리 · 구분선은 한 값(웹 border)
        outline = Color(0xFFD8D8DC),
        outlineVariant = Color(0xFFD8D8DC),
        scrim = Color.Black,
        surfaceBright = Color.White,
        surfaceDim = Color.White,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White,
        surfaceContainerHighest = Color.White,
    )

/** 다크: 바탕 · 카드 #0F1112(구분은 0.5dp 선), 청록 글자 #2FB3B4, 청록 채움 면은 라이트와 같은 #007F80(TealFill) */
internal val DearbyDarkColors: ColorScheme =
    darkColorScheme(
        // 청록 "글자" 칸(웹 accent-foreground). #007F80은 다크 바탕 위 대비가 3.92:1이라 글자로 쓰지 않는다
        primary = Color(0xFF2FB3B4),
        // Material 3 기본 채움(primary 면)이 남아 있어도 읽히도록 바탕색 글자를 둔다(대비 약 7.4:1). 앱의 채움 면은 TealFill + 흰 글자다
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
        tertiaryContainer = Color(0xFF0F1112),
        onTertiaryContainer = Color(0xFFF0B44C),
        background = Color(0xFF0F1112),
        onBackground = Color(0xFFF2F4F5),
        surface = Color(0xFF0F1112),
        onSurface = Color(0xFFF2F4F5),
        surfaceVariant = Color(0xFF0F1112),
        onSurfaceVariant = Color(0xFF9AA3A8),
        surfaceTint = Color(0xFF0F1112),
        inverseSurface = Color(0xFFF2F4F5),
        inverseOnSurface = Color(0xFF0F1112),
        error = Color(0xFFFF6B5F),
        onError = Color(0xFF0F1112),
        errorContainer = Color(0x1AFF6B5F),
        onErrorContainer = Color(0xFFFF6B5F),
        outline = Color(0x14FFFFFF),
        outlineVariant = Color(0x14FFFFFF),
        scrim = Color.Black,
        surfaceBright = Color(0xFF0F1112),
        surfaceDim = Color(0xFF0F1112),
        surfaceContainerLowest = Color(0xFF0F1112),
        surfaceContainerLow = Color(0xFF0F1112),
        surfaceContainer = Color(0xFF0F1112),
        surfaceContainerHigh = Color(0xFF0F1112),
        surfaceContainerHighest = Color(0xFF0F1112),
    )
