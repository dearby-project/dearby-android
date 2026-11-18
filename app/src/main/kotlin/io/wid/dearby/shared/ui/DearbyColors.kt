package io.wid.dearby.shared.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 색 값의 원천은 웹 디자인 시스템(dearby-design-system `src/styles.css`의 토큰)이다. 토큰 → Material 3 칸 대응은 README "테마"의 표에 있다.
// 모양은 NT7 시안 그대로다(2026-11-17 결정): 라이트는 흰 바탕에 부드러운 그림자(`dearbyShadow`), 다크는 밝기와 0.5dp 선.
// 면 칸(surfaceVariant · surfaceContainer*)은 모두 바탕색이다. 토큰에 없는 Material 3 칸은 가장 가까운 토큰 값으로 채워 기본 보라색이 새지 않게 한다

/** 청록 채움 면(웹 `primary`: CTA · D-day 배지 · 켜진 스위치 · 체크). 두 모드 모두 #007F80 위에 흰 글자라 colorScheme 칸이 아니라 상수다 */
val TealFill = Color(0xFF007F80)
val OnTealFill = Color.White

// 다크는 그림자가 보이지 않아 밝기로 높이를 나타낸다(시안 `.dk`): 바탕 #0F1112 → 카드 · 조작 면 · 떠 있는 면 #202427.
// 라이트는 셋 다 흰색이고 그림자로 띄운다
private val CardFillDark = Color(0xFF202427)
private val ControlFillDark = Color(0xFF202427)

/** 시안의 `--fill`: 진행 막대의 빈 칸 · 분할 전환의 트랙 · 검색 칸. 라이트 #F1F1F4, 다크 #1A1D1F */
@Composable
fun trackFill(): Color = if (isDearbyDark()) Color(0xFF1A1D1F) else Color(0xFFF1F1F4)

/**
 * 입력 칸 · 고른 분할 칸처럼 채움 색만으로는 면이 안 갈리는 곳의 경계선(비텍스트 대비 3:1 이상).
 * 라이트 #86868B는 흰 면 3.62:1 · 트랙 3.21:1, 다크 #6F777C는 바탕 4.15:1 · 트랙 3.72:1 · 카드 3.43:1
 */
@Composable
fun fieldBorder(): Color = if (isDearbyDark()) Color(0xFF6F777C) else Color(0xFF86868B)

/** 라이트 화면 바탕: 흰색 */
private val LightPage = Color.White

/** 카드 면(시안 `card`): 섹션 카드 · 줄 묶음처럼 누르지 않는 면. 라이트는 흰색(그림자로 띄움), 다크는 #202427 */
@Composable
fun cardFill(): Color = if (isDearbyDark()) CardFillDark else Color.White

/**
 * 조작 면(시안 `control`): 바탕색 버튼 · 타일처럼 누를 수 있는 중립 면과, 메뉴 · 스낵바처럼 떠 있는 면.
 * 라이트는 흰색, 다크는 #202427
 */
@Composable
fun controlFill(): Color = if (isDearbyDark()) ControlFillDark else Color.White

// 웹 `mint`의 다크 값: accent 16%를 바탕 위에 합친 불투명 색. 떠 있는 채움 컨트롤 뒤가 비치지 않는다
private val MintFillDark = Color(0xFF142B2C)

/** 민트 채움 컨트롤의 면(웹 `mint`): 라이트 #E2F1F0, 다크는 불투명 #142B2C. 글자는 onPrimaryContainer(웹 `mint-foreground`) */
@Composable
fun mintFill(): Color =
    if (isDearbyDark()) MintFillDark else MaterialTheme.colorScheme.primaryContainer

/** 라이트: 바탕 · 카드 #FFFFFF(구분은 그림자), 청록 글자 #007172, 민트 위 청록 글자 #007172 */
internal val DearbyLightColors: ColorScheme =
    lightColorScheme(
        // primary는 청록 "글자" 칸(웹 accent-foreground)이다. 채움 면은 TealFill을 쓴다(라이트는 값이 같다)
        // 청록 글자: 흰 면 5.83:1 · 회색 묶음 면(#F1F1F4) 5.17:1 · 민트 면 5.01:1로 4.5:1 이상(채움 #007F80은 회색 면 위 4.40:1이라 글자로 쓰지 않는다)
        primary = Color(0xFF007172),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE2F1F0),
        // 민트 면 위 청록 글자(웹 mint-foreground): #007F80은 민트 위 대비가 4.16:1이라 조금 진한 값을 쓴다
        onPrimaryContainer = Color(0xFF007172),
        inversePrimary = Color(0xFF2FB3B4),
        secondary = Color(0xFF007172),
        onSecondary = Color.White,
        // NavigationBar의 선택 알약 · 진행 막대의 트랙이 이 칸을 쓴다: 민트 바탕 + 민트 위 청록
        secondaryContainer = Color(0xFFE2F1F0),
        onSecondaryContainer = Color(0xFF007172),
        // 호박은 상태 캡션 글자만(웹 amber). 호박 채움 면은 없어 container는 바탕색이다
        tertiary = Color(0xFF9A5B00),
        onTertiary = Color.White,
        // 흰 면(카드 · 조작 면) 위 글자색: Surface가 흰색의 글자색을 이 칸에서 찾으므로 본문색을 둔다(호박 글자는 tertiary)
        tertiaryContainer = Color.White,
        onTertiaryContainer = Color(0xFF111113),
        background = LightPage,
        onBackground = Color(0xFF111113),
        surface = LightPage,
        onSurface = Color(0xFF111113),
        surfaceVariant = Color.White,
        // 보조 글자: 페이지 바탕(#F5F5F7) 위에서도 대비 4.5:1 이상(전에는 #6E6E73)
        onSurfaceVariant = Color(0xFF636366),
        // 높이에 따른 청록 덧칠(tonal elevation)을 끈다: 면과 같은 색을 덧칠하면 흰색 그대로다
        surfaceTint = LightPage,
        inverseSurface = Color(0xFF111113),
        inverseOnSurface = Color.White,
        // 빨강 글자: 흰 면 5.80:1 · 회색 묶음 면 5.14:1 · 민트 면 4.99:1(웹 #D93025는 회색 면 위 4.23:1)
        error = Color(0xFFC5221F),
        onError = Color.White,
        // 웹 Badge destructive의 면: 빨강 10%(그 위 글자 4.90:1)
        errorContainer = Color(0x1AC5221F),
        onErrorContainer = Color(0xFFC5221F),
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

/** 다크: 바탕 #0F1112, 카드 #202427(구분은 0.5dp 선), 청록 글자 #2FB3B4, 청록 채움 면은 라이트와 같은 #007F80(TealFill) */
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
