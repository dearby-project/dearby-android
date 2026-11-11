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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import kotlinx.coroutines.launch

/**
 * 내 프로필 탭(시안 ㉗-a): 앱 막대 아래 프로필 머리, 그 아래 프로젝트 목록. 활동 · 팔로우 전환은 서버에 아직 없어 프로젝트만 제목을 달아 둔다.
 * 로그아웃 상태면 로그인(쓸 수 있는 제공자가 있을 때), 프로필이 없으면 프로필 만들기, 불러오지 못했으면 다시 시도를 보인다.
 * 로그인했으면 앱 막대 오른쪽 톱니로 설정을 연다(프로필이 없어도 열린다). 프로필이 있으면 그 왼쪽 연필이 프로필 수정을 연다.
 * 로그아웃은 설정 안에 있다
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    onOpenSettings: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenProject: (String) -> Unit,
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
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.tab_profile),
                        modifier = Modifier.semantics { heading() },
                    )
                },
                actions = {
                    // 프로필이 있을 때만 수정할 수 있다. 설정은 늘 맨 오른쪽 같은 자리다
                    if (signedIn && profile is MyProfileState.Loaded) {
                        IconButton(onClick = onEditProfile) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = stringResource(R.string.profile_edit_open),
                            )
                        }
                    }
                    if (signedIn) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.settings_open),
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        // 안전 영역은 바깥 DearbyApp이 비웠다(안쪽 Scaffold가 다시 더하지 않게)
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        if (signedIn && profile == MyProfileState.Missing) {
            DearbyEmptyState(
                icon = Icons.Outlined.AccountCircle,
                title = stringResource(R.string.profile_none),
                modifier = Modifier.fillMaxSize().padding(padding),
                actionLabel = stringResource(R.string.create_profile),
                onAction = onCreateProfile,
            )
            return@Scaffold
        }
        if (signedIn && profile == MyProfileState.Failed) {
            DearbyEmptyState(
                icon = Icons.Outlined.AccountCircle,
                title = stringResource(R.string.profile_load_failed),
                modifier = Modifier.fillMaxSize().padding(padding),
                actionLabel = stringResource(R.string.retry),
                onAction = onRetry,
            )
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            // 아래 막대가 숨은 만큼은 안전 영역을 직접 챙긴다(막대가 있으면 바깥이 이미 비워 두어 0이다)
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 8.dp,
                end = 16.dp,
                bottom =
                24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
        ) {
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
                        projectsSection(projects, onRetryProjects, onOpenProject)
                    }

                    // 전체 화면 상태는 목록 밖에서 그린다(목록 여백에 밀려 스크롤되지 않게)
                    MyProfileState.Missing, MyProfileState.Failed -> Unit
                }
            }
        }
    }
}

// 프로젝트 목록(만든 순서, 줄을 누르면 상세). 프로필 머리가 먼저 보이고 목록은 따로 불러오기 · 비어 있음 · 실패를 보인다
private fun LazyListScope.projectsSection(
    projects: MyProjectsState,
    onRetry: () -> Unit,
    onOpenProject: (String) -> Unit,
) {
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
                    ProjectRow(
                        project,
                        clickLabel = stringResource(R.string.project_open_detail),
                        onClick = { onOpenProject(project.id) },
                    )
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

// 말 한 줄과 그 다음 행동 하나(프로젝트 목록 실패 줄)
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
