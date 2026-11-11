package io.wid.dearby.views.userprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.profile.PublicProfile
import io.wid.dearby.entities.profile.ui.ProfileSummary
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private sealed interface Loaded {
    data object Loading : Loaded

    data class Found(val profile: PublicProfile) : Loaded

    data object NotFound : Loaded

    data object Failed : Loaded
}

/**
 * 다른 사람 프로필(시안 ㉗-i 교환 전, 웹 /users/{핸들}): 주인이 공개로 켠 항목만 보인다. 로그인 없이도 열 수 있는 경로라
 * Bearer를 붙이지 않는다. 교환 요청은 명함 교환이 생긴 뒤 붙이므로 아직 행동 버튼이 없다.
 * 이 화면으로 들어오는 곳(명함 교환 링크 등)은 뒤 이슈가 만든다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
    handle: String,
    profiles: ProfileApi,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var attempt by remember { mutableIntStateOf(0) }
    val loaded by produceState<Loaded>(Loaded.Loading, handle, attempt) {
        value = Loaded.Loading
        value = try {
            profiles.publicProfile(handle)?.let(Loaded::Found) ?: Loaded.NotFound
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Loaded.Failed
        }
    }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.profile_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when (val state = loaded) {
            Loaded.Loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }

            is Loaded.Found -> Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 24.dp),
            ) {
                ProfileSummary(
                    state.profile,
                    showMessage = { message ->
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            snackbar.showSnackbar(message)
                        }
                    },
                )
            }

            Loaded.NotFound -> Message(
                stringResource(R.string.profile_not_found),
                action = null,
                onAction = {},
                Modifier.padding(padding),
            )

            Loaded.Failed -> Message(
                stringResource(R.string.profile_load_failed),
                stringResource(R.string.retry),
                onAction = { attempt++ },
                Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun Message(
    text: String,
    action: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        if (action != null) {
            Button(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TealFill,
                    contentColor = OnTealFill,
                ),
            ) {
                Text(action, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
