package io.wid.dearby.views.profileedit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.EntryKind
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.ProfileEditing
import io.wid.dearby.entities.project.MyProjectsState
import io.wid.dearby.entities.project.MyProjectsStore
import io.wid.dearby.entities.project.Project
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.entities.project.ProjectLimits
import io.wid.dearby.entities.project.ui.ProjectRow
import io.wid.dearby.features.editproject.GitHubController
import io.wid.dearby.features.editproject.ProjectSheet
import io.wid.dearby.shared.ui.DearbyAddRow
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader

private const val SHEET_PROJECT = "project:"
internal const val SHEET_NEW_PROJECT = "project-new"

internal fun isProjectSheet(id: String) = id == SHEET_NEW_PROJECT || id.startsWith(SHEET_PROJECT)

/**
 * 프로젝트 묶음(시안 ㉙-u): 넣은 프로젝트 줄(내 프로필 탭과 같은 줄)과 맨 아래 `프로젝트 추가`(20개에서 숨김).
 * 줄을 누르면 고치기 시트다([onOpen]에 열 시트의 이름을 넘긴다). 목록을 아직 못 받았으면 진행 표시, 못 받았으면 다시 불러오기를 보인다.
 * [enabled]가 false면(다른 저장이 가는 중) 줄을 누를 수 없다
 */
@Composable
internal fun ProjectEditGroup(
    state: MyProjectsState,
    enabled: Boolean,
    onOpen: (String) -> Unit,
    onReload: () -> Unit,
) {
    DearbyGroupHeader(stringResource(R.string.projects_title))
    DearbyGroup {
        when (state) {
            is MyProjectsState.Loaded -> {
                state.projects.forEachIndexed { index, project ->
                    if (index > 0) DearbyGroupDivider()
                    ProjectRow(
                        project,
                        enabled = enabled,
                        clickLabel = stringResource(R.string.project_edit_open_row),
                        onClick = { onOpen(SHEET_PROJECT + project.id) },
                    )
                }
                if (state.projects.size < ProjectLimits.PROJECTS) {
                    if (state.projects.isNotEmpty()) DearbyGroupDivider()
                    DearbyAddRow(
                        stringResource(R.string.project_add),
                        enabled = enabled,
                        onClick = { onOpen(SHEET_NEW_PROJECT) },
                    )
                }
            }

            MyProjectsState.Failed -> ListItem(
                headlineContent = {
                    Text(
                        stringResource(R.string.project_edit_reload),
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                modifier = Modifier.clickable(role = Role.Button, onClick = onReload),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )

            MyProjectsState.Loading -> {
                val label = stringResource(R.string.project_loading)
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(Modifier.semantics { contentDescription = label })
                }
            }
        }
    }
}

/**
 * 열린 프로젝트 시트 하나([id]는 `sheet` 문자열). 고치기는 연 때의 프로젝트를 한 번만 목록에서 찾아 쥐고(저장으로 목록이 바뀌어도
 * 내려가는 동안 내용이 바뀌지 않는다) 목록을 아직 받지 못했으면 받을 때까지 기다린다. 받은 목록에 없으면(다른 곳에서 지움) 바로 닫는다
 */
@Composable
internal fun ProjectSheetHost(
    id: String,
    profile: MyProfile,
    state: MyProjectsState,
    projects: MyProjectsStore,
    api: ProjectApi,
    github: GitHubController,
    onDismiss: () -> Unit,
) {
    val connected = ProfileEditing.item(EntryKind.Github, profile) != null
    if (id == SHEET_NEW_PROJECT) {
        ProjectSheet(null, projects, api, github, connected, onDismiss)
        return
    }
    val projectId = id.removePrefix(SHEET_PROJECT)
    var original by remember(id) { mutableStateOf<Project?>(null) }
    val found = (state as? MyProjectsState.Loaded)?.projects?.firstOrNull { it.id == projectId }
    if (original == null && found != null) original = found
    val opened = original
    when {
        opened != null -> ProjectSheet(opened, projects, api, github, connected, onDismiss)
        state is MyProjectsState.Loaded -> LaunchedEffect(Unit) { onDismiss() }
    }
}
