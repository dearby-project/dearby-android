package io.wid.dearby.views.projectdetail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.project.MyProjectsState
import io.wid.dearby.entities.project.Project
import io.wid.dearby.entities.project.ProjectInput
import io.wid.dearby.entities.project.period
import io.wid.dearby.entities.project.ui.RelatedAppLabel
import io.wid.dearby.entities.project.ui.RepositoryLabel
import io.wid.dearby.shared.lib.openExternal
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import kotlinx.coroutines.launch

/**
 * 프로젝트 상세(시안 ㉙-u7, 읽기 전용): 이름 · 작업 기간 → 관련 앱(플랫폼 · 링크 종류, `출시` · `직접 입력`) → GitHub 저장소
 * (내 역할과 `확인됨`, 내 커밋 · PR · 이슈 수와 센 날). 앱과 저장소 줄을 누르면 바깥 링크로 연다. 목록 응답에 이미 모두 있어 따로 부르지 않고,
 * 같은 목록을 쓰므로 프로필 수정에서 고친 내용이 바로 보인다. 고치기 · 지우기는 프로필 수정의 프로젝트 묶음에서 한다.
 * 목록을 아직 받지 못했으면([onLoad]) 받고, 받은 목록에 [projectId]가 없으면(다른 곳에서 지움) 닫는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    projectId: String,
    state: MyProjectsState,
    onLoad: suspend () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // 프로세스가 다시 만들어져 이 화면부터 열렸으면 목록이 비어 있다
    LaunchedEffect(Unit) {
        if (state is MyProjectsState.Loading) onLoad()
    }
    val project = (state as? MyProjectsState.Loaded)?.projects?.firstOrNull { it.id == projectId }
    LaunchedEffect(state, project) {
        if (state is MyProjectsState.Loaded && project == null) onBack()
    }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.project_detail_title),
                        modifier = Modifier.semantics { heading() },
                    )
                },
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
        // 안전 영역은 바깥 DearbyApp이 비웠다(안쪽 Scaffold가 다시 더하지 않게)
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                project != null -> {
                    val context = LocalContext.current
                    val openFailed = stringResource(R.string.link_open_failed)
                    Detail(project) { href ->
                        // 열 수 있는 앱이 없으면 알린다
                        if (!context.openExternal(href)) {
                            scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                snackbar.showSnackbar(openFailed)
                            }
                        }
                    }
                }

                state is MyProjectsState.Failed -> Column(
                    Modifier.align(Alignment.Center).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(R.string.projects_load_failed),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button(
                        onClick = { scope.launch { onLoad() } },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TealFill,
                            contentColor = OnTealFill,
                        ),
                    ) { Text(stringResource(R.string.retry)) }
                }

                state is MyProjectsState.Loading ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
private fun Detail(project: Project, onOpen: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                project.name,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                period(project.from, project.to),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (project.relatedApps.isNotEmpty()) {
            DearbyGroupHeader(stringResource(R.string.project_apps))
            DearbyGroup {
                project.relatedApps.forEachIndexed { index, app ->
                    if (index > 0) DearbyGroupDivider()
                    LinkRow(href = app.url, onOpen = onOpen) {
                        RelatedAppLabel(app, Modifier.weight(1f))
                    }
                }
            }
        }
        if (project.gitHubRepositories.isNotEmpty()) {
            DearbyGroupHeader(stringResource(R.string.project_repositories))
            DearbyGroup {
                project.gitHubRepositories.forEachIndexed { index, repository ->
                    if (index > 0) DearbyGroupDivider()
                    // 서버 값이지만 저장소 이름 모양이 아니면 링크로 열지 않는다
                    val href = "https://github.com/${repository.fullName}"
                        .takeIf { ProjectInput.isRepositoryName(repository.fullName) }
                    LinkRow(href = href, onOpen = onOpen) {
                        RepositoryLabel(repository, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

// 줄 전체가 바깥으로 나가는 하나의 버튼이다(오른쪽 ↗). 주소가 없으면 누를 수 없는 줄
@Composable
private fun LinkRow(
    href: String?,
    onOpen: (String) -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(
                if (href != null) {
                    Modifier.clickable(
                        onClickLabel = stringResource(R.string.project_open_link),
                        role = Role.Button,
                    ) { onOpen(href) }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
        if (href != null) {
            Icon(
                painterResource(R.drawable.ic_arrow_outward),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
