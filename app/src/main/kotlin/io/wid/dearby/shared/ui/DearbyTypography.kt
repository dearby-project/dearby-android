package io.wid.dearby.shared.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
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

private val KoreanLocale = LocaleList("ko-KR")

private fun style(size: Int, weight: FontWeight, lineHeight: Float) = TextStyle(
    fontFamily = Pretendard,
    fontSize = size.sp,
    fontWeight = weight,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp,
    lineBreak = KoreanLineBreak,
    // 기기 언어가 한국어가 아니어도 한국어 줄바꿈 규칙(phrase)을 쓴다
    localeList = KoreanLocale,
)

// 웹 디자인 시스템의 글자 계층 아홉 가지(styles.css `--text-*`: 크기 · 줄 높이 배율 · 기본 굵기)를 Material 3의 열다섯 칸에 겹쳐 놓는다.
// 새 크기를 만들지 않는다. 같은 계층이 한 칸 이상을 차지하는 것은 안 쓰는 칸이 기본 크기(57sp 등)로 새지 않게 채운 것이다.
// 줄 높이는 웹 배율 그대로다(화면 제목 26 × 1.22, 섹션 22 × 1.25, 소제목 17 × 1.28, 입력 · 목록 행 17 × 1.4, 본문 15 × 1.6, 보조 13 × 1.4,
// 배지 12 × 1, 마이크로 11 × 1.2). 배너 큰 이름 34/800은 쓰는 화면이 없어 두지 않았다
private val ScreenTitle = style(26, FontWeight.Bold, 31.72f) // 화면 제목 26/700
private val SectionTitle = style(22, FontWeight.Bold, 27.5f) // 섹션 제목 22/700
private val Headline = style(17, FontWeight.SemiBold, 21.76f) // 소제목 · 행 제목 · 고정 CTA 17/600
private val RowTitle = style(15, FontWeight.SemiBold, 24f) // 행 안 제목 15/600(본문의 굵은 것)
private val BodyLarge = style(17, FontWeight.Normal, 23.8f) // 입력 · 목록 행 17/400
private val Body = style(15, FontWeight.Normal, 24f) // 본문 15/400
private val Caption = style(13, FontWeight.Normal, 18.2f) // 보조 13/400
private val Control = style(13, FontWeight.SemiBold, 18.2f) // 컨트롤 라벨 13/600
private val Badge = style(12, FontWeight.Bold, 12f) // 배지 12/700

// 마이크로 12/400: 판단에 쓰는 라벨은 12sp 이상(2026-11-17 결정). 굵게 쓸 곳은 fontWeight만 바꾼다
private val Micro = style(12, FontWeight.Normal, 14.4f)

/**
 * | 웹 계층 | Material 3 칸 |
 * | --- | --- |
 * | title 화면 제목 26/700 | headlineLarge (display 세 칸도 같은 값) |
 * | section 섹션 제목 22/700 | headlineMedium · headlineSmall |
 * | headline 소제목 · 행 제목 · 고정 CTA 17/600 | titleLarge |
 * | body 600 행 안 제목 · 기본 버튼 15/600 | titleMedium |
 * | body-lg 입력 · 목록 행 17/400 | bodyLarge (TextField 입력 글자 · ListItem 제목의 Material 3 기본 칸) |
 * | body 본문 15/400 | bodyMedium |
 * | caption 보조 13/400 | bodySmall |
 * | caption 600 컨트롤 라벨 13/600 (작은 버튼 · 칩 · 탭 · 링크) | labelLarge · titleSmall |
 * | badge 배지 12/700 | labelMedium (탭 막대 라벨은 NavigationBar 기본 칸이 이것이라 Medium 굵기로 바꿔 12/500) |
 * | micro 마이크로 12/400 | labelSmall |
 */
internal val DearbyTypography =
    Typography(
        displayLarge = ScreenTitle,
        displayMedium = ScreenTitle,
        displaySmall = ScreenTitle,
        headlineLarge = ScreenTitle,
        headlineMedium = SectionTitle,
        headlineSmall = SectionTitle,
        titleLarge = Headline,
        titleMedium = RowTitle,
        titleSmall = Control,
        bodyLarge = BodyLarge,
        bodyMedium = Body,
        bodySmall = Caption,
        labelLarge = Control,
        labelMedium = Badge,
        labelSmall = Micro,
    )
