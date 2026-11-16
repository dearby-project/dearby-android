package io.wid.dearby.features.auth

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.dearbySheetOutline
import io.wid.dearby.shared.ui.isDearbyDark

/**
 * 로그인 바텀 시트(Material 3 ModalBottomSheet): 제목과 제공자 버튼만 둔다(CTA가 있는 시트지만 시안에 설명 글이 없다).
 * 열고 닫는 것은 [SignInController.state]의 open이 정하고, 로그인하면 시트를 내린 뒤 [SignInController.dismissed]를 부른다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginSheet(controller: SignInController) {
    val state by controller.state.collectAsState()
    if (!state.open) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activity = LocalActivity.current

    LaunchedEffect(state.signedIn) {
        if (state.signedIn) {
            sheetState.hide()
            controller.dismissed()
        }
    }

    ModalBottomSheet(
        onDismissRequest = controller::dismissed,
        sheetState = sheetState,
        modifier = dearbySheetOutline(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(
                start = DearbySpacing.gutter,
                end = DearbySpacing.gutter,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.sign_in),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            state.providers.forEach { provider ->
                ProviderButton(
                    provider = provider,
                    busy = state.busy == provider,
                    enabled = state.busy == null,
                    onClick = { activity?.let { controller.signIn(provider, it) } },
                )
            }
            state.error?.let { error ->
                Text(
                    error.message(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SignInError.message(): String = when (this) {
    is SignInError.Server -> detail
    SignInError.Generic -> stringResource(R.string.sign_in_failed)
    SignInError.NoBrowser -> stringResource(R.string.sign_in_no_browser)
}

// 제공자 버튼: 같은 폭 · 높이의 캡슐. 바탕과 로고는 각 회사 지침을 따른다(README "로그인")
@Composable
private fun ProviderButton(
    provider: SignInProvider,
    busy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val dark = isDearbyDark()
    val look = when (provider) {
        // Google 지침 Neutral: #F2F2F2 바탕 · #1F1F1F 글자 · 테두리 없음(라이트와 다크가 같다).
        // 공식 G 그림(drawable-nodpi/google_g_neutral.png, 묶음의 Neutral · 글자 없음 · 필 · Android+Web 4x)은 같은 #F2F2F2 원 안에 G가 들어 있어 바탕을 바꾸지 않는다
        SignInProvider.Google -> ButtonLook(Color(0xFFF2F2F2), Color(0xFF1F1F1F))

        // Apple: 라이트는 검정, 다크는 흰 버튼. Apple 로고 자산이 저장소에 없어 글자만 쓴다
        SignInProvider.Apple ->
            if (dark) ButtonLook(Color.White, Color.Black) else ButtonLook(Color.Black, Color.White)

        // 디스코드 로그인 버튼: 블러플 바탕에 흰 공식 심볼
        SignInProvider.Discord -> ButtonLook(Color(0xFF5865F2), Color.White)
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        // 로고 그림은 불투명이라 바탕만 흐리면 어긋난다. 비활성은 버튼 전체를 흐리게 한다
        modifier = Modifier.fillMaxWidth().height(BUTTON_HEIGHT).alpha(if (enabled) 1f else 0.6f),
        colors = ButtonDefaults.buttonColors(
            containerColor = look.container,
            contentColor = look.content,
            disabledContainerColor = look.container,
            disabledContentColor = look.content,
        ),
        // Google은 로고 그림이 버튼 높이만큼 차지하고 좌우 여백이 그림 안에 있다
        contentPadding = if (provider == SignInProvider.Google) {
            PaddingValues(0.dp)
        } else {
            ButtonDefaults.ContentPadding
        },
    ) {
        if (busy) {
            val label = stringResource(provider.label)
            CircularProgressIndicator(
                // 진행 중에도 버튼 이름을 읽어 준다
                modifier = Modifier.size(20.dp).semantics { contentDescription = label },
                color = look.content,
                strokeWidth = 2.dp,
            )
            return@Button
        }
        when (provider) {
            // 공식 규격(높이 40 기준 G 20, 앞 12 · 뒤 10, 글자 뒤 12)을 56dp로 키운 비율: 그림은 높이만큼, 글자 뒤 17dp
            SignInProvider.Google -> Image(
                painterResource(R.drawable.google_g_neutral),
                contentDescription = null,
                modifier = Modifier.size(BUTTON_HEIGHT),
            )

            SignInProvider.Discord -> Image(
                painterResource(R.drawable.discord_symbol),
                contentDescription = null,
            )

            SignInProvider.Apple -> Unit
        }
        if (provider == SignInProvider.Discord) Spacer(Modifier.width(10.dp))
        Text(stringResource(provider.label), style = MaterialTheme.typography.titleMedium)
        if (provider == SignInProvider.Google) Spacer(Modifier.width(17.dp))
    }
}

private val BUTTON_HEIGHT = 56.dp

private class ButtonLook(val container: Color, val content: Color)

private val SignInProvider.label: Int
    get() = when (this) {
        SignInProvider.Google -> R.string.sign_in_google
        SignInProvider.Apple -> R.string.sign_in_apple
        SignInProvider.Discord -> R.string.sign_in_discord
    }
