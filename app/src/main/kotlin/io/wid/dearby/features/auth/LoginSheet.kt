package io.wid.dearby.features.auth

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.wid.dearby.R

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

    ModalBottomSheet(onDismissRequest = controller::dismissed, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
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
            if (state.providers.isEmpty()) {
                Text(
                    stringResource(R.string.sign_in_unavailable),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.error?.let { error ->
                Text(
                    error.message(),
                    style = MaterialTheme.typography.bodyMedium,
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
    val dark = isSystemInDarkTheme()
    val look = when (provider) {
        // Google 지침: 라이트 #FFFFFF 바탕 · #747775 테두리 · #1F1F1F 글자, 다크 #131314 · #8E918F · #E3E3E3.
        // 공식 G 그림(drawable(-night)-nodpi/google_g.png)의 모서리에 이 바탕색이 들어 있어 바탕을 바꾸지 않는다
        SignInProvider.Google ->
            if (dark) {
                ButtonLook(Color(0xFF131314), Color(0xFFE3E3E3), Color(0xFF8E918F))
            } else {
                ButtonLook(Color.White, Color(0xFF1F1F1F), Color(0xFF747775))
            }

        // Apple: 라이트는 검정, 다크는 흰 버튼. Apple 로고 자산이 저장소에 없어 글자만 쓴다
        SignInProvider.Apple ->
            if (dark) ButtonLook(Color.White, Color.Black) else ButtonLook(Color.Black, Color.White)

        // 디스코드 로그인 버튼: 블러플 바탕에 흰 공식 심볼
        SignInProvider.Discord -> ButtonLook(Color(0xFF5865F2), Color.White)
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = look.container,
            contentColor = look.content,
            disabledContainerColor = look.container.copy(alpha = 0.6f),
            disabledContentColor = look.content.copy(alpha = 0.6f),
        ),
        border = look.border?.let { BorderStroke(1.dp, it) },
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = look.content,
                strokeWidth = 2.dp,
            )
            return@Button
        }
        when (provider) {
            SignInProvider.Google -> Image(
                painterResource(R.drawable.google_g),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )

            SignInProvider.Discord -> Image(
                painterResource(R.drawable.discord_symbol),
                contentDescription = null,
            )

            SignInProvider.Apple -> Unit
        }
        if (provider != SignInProvider.Apple) Spacer(Modifier.width(10.dp))
        Text(stringResource(provider.label), style = MaterialTheme.typography.titleMedium)
    }
}

private class ButtonLook(val container: Color, val content: Color, val border: Color? = null)

private val SignInProvider.label: Int
    get() = when (this) {
        SignInProvider.Google -> R.string.sign_in_google
        SignInProvider.Apple -> R.string.sign_in_apple
        SignInProvider.Discord -> R.string.sign_in_discord
    }
