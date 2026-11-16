package io.wid.dearby.shared.ui

import android.os.Build
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 버튼 크기(웹 Button `size`). 웹 버튼은 캡슐이 아니다: 기본은 모서리 12, 고정 CTA(큰 것)는 높이 52 · 모서리 14.
 * 기본 높이는 웹(44)이 아니라 Android 누르는 영역 하한인 48이다
 */
enum class DearbyButtonSize(internal val height: Dp, internal val shape: Shape) {
    Default(48.dp, RoundedCornerShape(12.dp)),
    Large(52.dp, RoundedCornerShape(14.dp)),
}

// 웹 `shadow-primary`(0 4px 16px rgba(0,127,128,.25))에 가깝게 맞춘 값. 그림자색이 먹지 않는 Android 9 미만은 높이를 낮춘다
private val PrimaryElevation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) 8.dp else 3.dp

/**
 * 청록 채움 버튼(웹 Button `default`): 두 모드 모두 #007F80 위에 흰 글자, 라이트에서만 청록빛 그림자.
 * 글자는 기본 15/600, 큰 것 17/600이 저절로 먹는다. Material 3 Button 그대로라 누름은 기본 리플이다.
 * 색 · 모서리가 화면마다 달라지지 않게 채움 버튼은 모두 이것을 쓴다(로그인 제공자 버튼만 캡슐로 따로 그린다)
 */
@Composable
fun DearbyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: DearbyButtonSize = DearbyButtonSize.Default,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val glow = enabled && !isDearbyDark()
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = size.height).then(
            if (glow) {
                Modifier.shadow(
                    PrimaryElevation,
                    size.shape,
                    clip = false,
                    ambientColor = TealFill,
                    spotColor = TealFill,
                )
            } else {
                Modifier
            },
        ),
        enabled = enabled,
        shape = size.shape,
        // 꺼진 상태는 웹처럼 흐리게만 한다(Material 3 기본의 회색 채움을 쓰지 않는다)
        colors = ButtonDefaults.buttonColors(
            containerColor = TealFill,
            contentColor = OnTealFill,
            disabledContainerColor = TealFill.copy(alpha = 0.5f),
            disabledContentColor = OnTealFill.copy(alpha = 0.7f),
        ),
        contentPadding = contentPadding,
    ) {
        ProvideTextStyle(size.textStyle()) { content() }
    }
}

/**
 * 바탕색 버튼(웹 Button `outline`): 테두리 색 선이 아니라 바탕색 면에 그림자(라이트) · 0.5dp 선(다크)이고 글자는 본문색이다.
 * 다시 시도처럼 덜 강조하는 동작에 쓴다
 */
@Composable
fun DearbyOutlineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: DearbyButtonSize = DearbyButtonSize.Default,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = size.height)
            .dearbyControlShadow(isDearbyDark(), size.shape),
        enabled = enabled,
        shape = size.shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.background,
            contentColor = colors.onSurface,
            disabledContainerColor = colors.background,
            disabledContentColor = colors.onSurface.copy(alpha = 0.38f),
        ),
        border = dearbyHairline(),
        contentPadding = contentPadding,
    ) {
        ProvideTextStyle(size.textStyle()) { content() }
    }
}

@Composable
private fun DearbyButtonSize.textStyle() = when (this) {
    DearbyButtonSize.Default -> MaterialTheme.typography.titleMedium
    DearbyButtonSize.Large -> MaterialTheme.typography.titleLarge
}

/** 체크 칸 색: 켜면 두 모드 모두 청록 채움(#007F80)에 흰 체크(웹 Checkbox) */
@Composable
fun dearbyCheckboxColors(): CheckboxColors = CheckboxDefaults.colors(
    checkedColor = TealFill,
    checkmarkColor = OnTealFill,
)

/** 분할 전환 색(웹 ToggleGroup): 테두리는 테두리색, 고른 칸은 민트 면에 본문색 글자, 안 고른 칸은 바탕색에 보조색 글자 */
@Composable
fun dearbySegmentedButtonColors(): SegmentedButtonColors {
    val colors = MaterialTheme.colorScheme
    return SegmentedButtonDefaults.colors(
        activeContainerColor = colors.primaryContainer,
        activeContentColor = colors.onSurface,
        activeBorderColor = colors.outlineVariant,
        inactiveContainerColor = colors.background,
        inactiveContentColor = colors.onSurfaceVariant,
        inactiveBorderColor = colors.outlineVariant,
    )
}
