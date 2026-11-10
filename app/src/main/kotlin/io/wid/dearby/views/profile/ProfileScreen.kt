package io.wid.dearby.views.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill

// 빈 자리. 내 프로필 화면을 만드는 이슈가 채운다. 지금은 로그인 상태가 보이는 최소한의 자리만 둔다:
// 로그아웃 상태면 로그인(쓸 수 있는 제공자가 있을 때), 로그인 상태면(프로필이 없으면 프로필 만들기와) 로그아웃
@Composable
fun ProfileScreen(
    signedIn: Boolean,
    canSignIn: Boolean,
    profileMissing: Boolean,
    onSignIn: () -> Unit,
    onCreateProfile: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.tab_profile),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        if (!signedIn) {
            // 쓸 수 있는 제공자가 없으면(설정 값 없음 · 서버가 모두 꺼 둠) 버튼만 빈 시트를 열지 않게 숨긴다
            if (canSignIn) PrimaryButton(stringResource(R.string.sign_in), onSignIn)
        } else {
            if (profileMissing) {
                PrimaryButton(
                    stringResource(R.string.create_profile),
                    onCreateProfile,
                )
            }
            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text(
                    stringResource(R.string.sign_out),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = TealFill, contentColor = OnTealFill),
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}
