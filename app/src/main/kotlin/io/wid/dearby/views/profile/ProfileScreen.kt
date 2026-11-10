package io.wid.dearby.views.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.entities.profile.ui.ProfileSummary
import io.wid.dearby.entities.project.MyProjectsState
import io.wid.dearby.entities.project.ui.ProjectRow
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import kotlinx.coroutines.launch

/**
 * 내 프로필 탭(시안 ㉗-a): 제목 아래 프로필 머리, 그 아래 프로젝트 목록. 활동 · 팔로우 전환은 서버에 아직 없어 프로젝트만 제목을 달아 둔다.
 * 로그아웃 상태면 로그인(쓸 수 있는 제공자가 있을 때), 프로필이 없으면 프로필 만들기, 불러오지 못했으면 다시 시도를 보인다.
 * 로그아웃 버튼은 설정 화면이 생기기 전까지 로그인한 모든 상태의 맨 아래에 둔다
 */
@Composable
fun ProfileScreen(
    signedIn: Boolean,
    canSignIn: Boolean,
    profile: MyProfileState,
    projects: MyProjectsState,
    onSignIn: () -> Unit,
    onCreateProfile: () -> Unit,
    onRetry: () -> Unit,
    onRetryProjects: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }
    Box(modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            // 아래 막대가 숨은 만큼은 안전 영역을 직접 챙긴다(막대가 있으면 바깥이 이미 비워 두어 0이다)
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 24.dp,
                end = 16.dp,
                bottom =
                24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
        ) {
            item {
                Text(
                    stringResource(R.string.tab_profile),
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.padding(bottom = 16.dp).semantics { heading() },
                )
            }
            if (!signedIn) {
                // 쓸 수 있는 제공자가 없으면(설정 값 없음 · 서버가 모두 꺼 둠) 버튼만 빈 시트를 열지 않게 숨긴다
                if (canSignIn) item { PrimaryButton(stringResource(R.string.sign_in), onSignIn) }
            } else {
                when (profile) {
                    MyProfileState.Loading -> item { Loading() }

                    is MyProfileState.Loaded -> {
                        item {
                            ProfileSummary(
                                profile.profile,
                                showMessage = showMessage,
                                joinedAt = profile.profile.joinedAt,
                            )
                        }
                        projectsSection(projects, onRetryProjects)
                    }

                    MyProfileState.Missing -> item {
                        Message(
                            stringResource(R.string.profile_none),
                            stringResource(R.string.create_profile),
                            onCreateProfile,
                        )
                    }

                    MyProfileState.Failed -> item {
                        Message(
                            stringResource(R.string.profile_load_failed),
                            stringResource(R.string.retry),
                            onRetry,
                        )
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.padding(top = 32.dp).fillMaxWidth().height(48.dp),
                    ) {
                        Text(
                            stringResource(R.string.sign_out),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

// 프로젝트 목록(만든 순서). 프로필 머리가 먼저 보이고 목록은 따로 불러오기 · 비어 있음 · 실패를 보인다
private fun LazyListScope.projectsSection(projects: MyProjectsState, onRetry: () -> Unit) {
    item {
        Text(
            stringResource(R.string.projects_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 32.dp, bottom = 8.dp).semantics { heading() },
        )
    }
    when (projects) {
        MyProjectsState.Loading -> item { Loading() }

        is MyProjectsState.Loaded ->
            if (projects.projects.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.projects_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            } else {
                itemsIndexed(projects.projects, key = { _, project ->
                    project.id
                }) { index, project ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    ProjectRow(project)
                }
            }

        MyProjectsState.Failed -> item {
            Message(
                stringResource(R.string.projects_load_failed),
                stringResource(R.string.retry),
                onRetry,
            )
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

// 말 한 줄과 그 다음 행동 하나(프로필 만들기 · 다시 시도)
@Composable
private fun Message(text: String, action: String, onAction: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        PrimaryButton(action, onAction)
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
