package io.wid.dearby.shared.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import io.wid.dearby.R

// Pretendard 가변 글꼴 한 파일에서 쓰는 굵기를 뽑는다(minSdk 26이 가변 글꼴 지원 하한이다)
private fun pretendard(weight: FontWeight) = Font(
    R.font.pretendard_variable,
    weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Pretendard =
    FontFamily(
        pretendard(FontWeight.Normal),
        pretendard(FontWeight.Medium),
        pretendard(FontWeight.SemiBold),
        pretendard(FontWeight.Bold),
    )

// 한국어는 단어 중간에서 줄을 바꾸지 않는다(시안 설명 글: Android lineBreakWordStyle=phrase)
private val KoreanLineBreak =
    LineBreak(
        strategy = LineBreak.Strategy.HighQuality,
        strictness = LineBreak.Strictness.Normal,
        wordBreak = LineBreak.WordBreak.Phrase,
    )

private fun style(size: Int, weight: FontWeight, lineHeight: Int) = TextStyle(
    fontFamily = Pretendard,
    fontSize = size.sp,
    fontWeight = weight,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp,
    lineBreak = KoreanLineBreak,
)

// 시안의 글자 계층 열 가지(크기/굵기)를 Material 3의 열다섯 칸에 겹쳐 놓는다. 새 크기를 만들지 않는다.
// 같은 계층이 한 칸 이상을 차지하는 것은 안 쓰는 칸이 기본 크기(57sp 등)로 새지 않게 채운 것이다.
// 줄 높이는 시안의 배율(제목 1.2~1.25, 행 제목 1.28, 보조 1.4)을 sp 정수로 맞췄고, 15sp 본문 · 행 안 제목만 읽기 좋게 22(1.47)로 잡았다
private val ScreenTitle = style(26, FontWeight.Bold, 32) // 화면 제목 26/700
private val SectionTitle = style(22, FontWeight.Bold, 26) // 섹션 제목 22/700
private val RowTitle = style(17, FontWeight.SemiBold, 22) // 소제목 · 행 제목 17/600(고정 CTA도 같다)
private val CardTitle = style(15, FontWeight.SemiBold, 22) // 행 안 제목 15/600
private val Body = style(15, FontWeight.Normal, 22) // 본문 15/400
private val Caption = style(13, FontWeight.Normal, 18) // 보조 13/400
private val Control = style(13, FontWeight.SemiBold, 18) // 컨트롤 라벨 13/600
private val Badge = style(12, FontWeight.Bold, 16) // 배지 12/700
private val Micro = style(11, FontWeight.Bold, 14) // 마이크로 11/700(400은 fontWeight만 바꾼다)

/**
 * | 시안 계층 | Material 3 칸 |
 * | --- | --- |
 * | 화면 제목 26/700 | headlineLarge (display 세 칸도 같은 값) |
 * | 섹션 제목 22/700 | headlineMedium · headlineSmall |
 * | 소제목 · 행 제목 · 고정 CTA 17/600 | titleLarge |
 * | 행 안 제목 15/600 | titleMedium |
 * | 본문 15/400 | bodyLarge |
 * | 보조 13/400 | bodyMedium · bodySmall |
 * | 컨트롤 라벨 13/600 (버튼 · 칩 · 탭 · 링크) | labelLarge · titleSmall (탭 막대 라벨은 NavigationBar 기본 칸 labelMedium에 Medium 굵기 12/500, 시안 "시스템 기본") |
 * | 배지 12/700 | labelMedium |
 * | 마이크로 11/700 (트랙 이름 400은 fontWeight만 바꾼다) | labelSmall |
 */
internal val DearbyTypography =
    Typography(
        displayLarge = ScreenTitle,
        displayMedium = ScreenTitle,
        displaySmall = ScreenTitle,
        headlineLarge = ScreenTitle,
        headlineMedium = SectionTitle,
        headlineSmall = SectionTitle,
        titleLarge = RowTitle,
        titleMedium = CardTitle,
        titleSmall = Control,
        bodyLarge = Body,
        bodyMedium = Caption,
        bodySmall = Caption,
        labelLarge = Control,
        labelMedium = Badge,
        labelSmall = Micro,
    )
