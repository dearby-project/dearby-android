package io.wid.dearby.shared.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 버튼 크기. 시안의 버튼은 캡슐이다(`.cta a` 높이 52 · 17/600, `.btn-s`). 기본 높이는 Android 누르는 영역 하한인 48이다
 */
enum class DearbyButtonSize(internal val height: Dp, internal val shape: Shape) {
    Default(48.dp, CircleShape),
    Large(52.dp, CircleShape),
}

/**
 * 청록 채움 버튼: 두 모드 모두 #007F80 위에 흰 글자, 라이트에서만 청록빛 그림자(시안 `0 8px 22px rgba(0,127,128,.3)`).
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
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = size.height)
            .then(
                if (enabled) Modifier.dearbyShadow(size.shape, DearbyElevation.Teal) else Modifier,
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
 * 바탕색 버튼: 조작 면에 그림자(라이트) · 밝은 면과 0.5dp 선(다크)이고 글자는 본문색이다.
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
    // 조작 면: 라이트는 바탕색, 다크는 두 단계 밝은 면(#1F2325)이라 카드 위에서도 윤곽이 보인다
    val fill = controlFill()
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = size.height).dearbyShadow(size.shape),
        enabled = enabled,
        shape = size.shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = fill,
            contentColor = colors.onSurface,
            disabledContainerColor = fill,
            disabledContentColor = colors.onSurface.copy(alpha = 0.38f),
        ),
        contentPadding = contentPadding,
    ) {
        ProvideTextStyle(size.textStyle()) { content() }
    }
}

/**
 * 민트 면 버튼(시안 `.cta .soft`): 민트 면에 민트 위 청록 글자의 캡슐. 채움 버튼 옆의 덜 강조하는 동작(더 받기)에 쓴다. 크기는 [DearbyButton]과 같다
 */
@Composable
fun DearbySoftButton(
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
        modifier = modifier.heightIn(min = size.height).dearbyShadow(size.shape),
        enabled = enabled,
        shape = size.shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = mintFill(),
            contentColor = colors.onPrimaryContainer,
            disabledContainerColor = mintFill(),
            disabledContentColor = colors.onPrimaryContainer.copy(alpha = 0.38f),
        ),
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

/**
 * 민트 작은 버튼(웹 Button `mint` · `sm`): 민트 면에 민트 위 청록 글자(13/600)의 캡슐, 테두리 없이 그림자(다크는 0.5dp 선).
 * 홈의 빠른 단추, 내 QR의 건넬 명함처럼 가볍게 고르거나 들어가는 동작에 쓴다. [mint]가 false면 같은 모양의 바탕색 면(웹 Button
 * `outline` · `sm`)이라 켜고 끄는 작은 단추의 꺼진 쪽으로 쓴다("열리면 알림"). 보이는 면은 36dp이고 누르는 영역은 48dp다
 */
@Composable
fun DearbyMintButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp),
    mint: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val fill = if (mint) mintFill() else controlFill()
    val contentColor = if (mint) colors.onPrimaryContainer else colors.onSurface
    // 보이는 면은 36dp이고 누르는 영역만 48dp로 넓힌다(그림자가 넓힌 영역이 아니라 면에 맞게 면 쪽에 건다)
    Box(modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .heightIn(min = 36.dp)
                .dearbyShadow(CircleShape)
                .clip(CircleShape)
                .background(fill)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides
                    if (enabled) contentColor else contentColor.copy(alpha = 0.38f),
            ) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
            }
        }
    }
}
