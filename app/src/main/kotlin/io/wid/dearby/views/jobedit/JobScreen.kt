package io.wid.dearby.views.jobedit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.category.CategoryApi
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.profile.CurrentJob
import io.wid.dearby.entities.profile.CurrentJobKey
import io.wid.dearby.entities.profile.EmploymentStatus
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileLimits
import io.wid.dearby.entities.profile.chainPrefix
import io.wid.dearby.entities.profile.detail
import io.wid.dearby.entities.profile.key
import io.wid.dearby.features.editprofile.CurrentJobSheet
import io.wid.dearby.features.editprofile.DesiredJobsSheet
import io.wid.dearby.features.editprofile.PublicSwitchRow
import io.wid.dearby.features.editprofile.rememberSaveFailureText
import io.wid.dearby.shared.ui.DearbyAddRow
import io.wid.dearby.shared.ui.DearbyDropdownMenu
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.dearbySwitchColors

private const val SHEET_NEW_JOB = "job-new"
private const val SHEET_JOB = "job:"
private const val SHEET_DESIRED = "desired"

/**
 * 직업 화면(직업 시안 "직업"): 프로필 수정의 `직업` 줄로 들어온다. 지금 상태(메뉴) → 현직업 묶음(줄을 누르면 고치기 시트,
 * 맨 아래 `현직업 추가`) → 희망 직무 묶음(`희망 직무 추가`가 시트를 연다) → 공개 스위치. 모두 바꿀 때마다 바로 저장한다.
 * 무직이면 현직업 묶음을 숨긴다(서버: 무직이면 현직업이 없어야 한다). 프로필이 사라지면(Missing) 닫는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobScreen(
    profile: MyProfileState,
    store: MyProfileStore,
    organizations: OrganizationApi,
    categories: CategoryApi,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = viewModel { JobViewModel(store) }
    val state by model.uiState.collectAsState()
    val updating by store.updating.collectAsState()
    val describe = rememberSaveFailureText()
    // 열린 시트: "job-new" · "job:<조직 id>|<직무 id>" · "desired". 저장 가능한 문자열로 둔다
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(profile) {
        if (profile == MyProfileState.Missing) onBack()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            Column {
                TopAppBar(
                    title = { DearbyScreenTitle(stringResource(R.string.job_group)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.job_picker_back),
                            )
                        }
                    },
                )
                if (updating) {
                    val label = stringResource(R.string.profile_edit_busy)
                    LinearProgressIndicator(
                        Modifier.fillMaxWidth().semantics { contentDescription = label },
                    )
                }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (profile is MyProfileState.Loaded) {
                JobContent(
                    profile = profile.profile,
                    enabled = !updating,
                    onStatusChange = model::changeEmployment,
                    onSeekingChange = model::changeSeeking,
                    onPublicChange = model::changePublic,
                    onOpen = { sheet = it },
                )
            } else {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }

    val loaded = (profile as? MyProfileState.Loaded)?.profile
    sheet?.let { id ->
        if (loaded != null) {
            JobSheets(id, loaded, store, organizations, categories) { sheet = null }
        }
    }

    state.failure?.let { failure ->
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = model::failureShown,
            title = { Text(stringResource(R.string.profile_edit_save_failed)) },
            text = { Text(describe(failure)) },
            confirmButton = {
                TextButton(onClick = model::failureShown) { Text(stringResource(R.string.confirm)) }
            },
        )
    }
}

@Composable
private fun JobContent(
    profile: MyProfile,
    enabled: Boolean,
    onStatusChange: (EmploymentStatus?) -> Unit,
    onSeekingChange: (Boolean) -> Unit,
    onPublicChange: (Boolean) -> Unit,
    onOpen: (String) -> Unit,
) {
    val status = EmploymentStatus.of(profile.employmentStatus)
    val jobs = profile.currentJobs
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 32.dp),
    ) {
        DearbyGroup {
            StatusRow(status, jobs.size, enabled, onStatusChange)
            DearbyGroupDivider()
            SeekingRow(profile.jobSeeking, enabled, onSeekingChange)
        }
        if (status != EmploymentStatus.Unemployed) {
            DearbyGroupHeader(stringResource(R.string.job_current))
            DearbyGroup {
                jobs.forEach { job ->
                    JobRow(job, enabled) { onOpen(job.sheetId()) }
                    DearbyGroupDivider()
                }
                if (jobs.size < ProfileLimits.CURRENT_JOBS) {
                    DearbyAddRow(stringResource(R.string.job_add), enabled, {
                        onOpen(SHEET_NEW_JOB)
                    })
                }
            }
        }
        DearbyGroupHeader(stringResource(R.string.job_desired))
        DearbyGroup {
            profile.desiredJobs.forEach { job ->
                ListItem(
                    headlineContent = {
                        Text(job.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    supportingContent = job.ancestors.lastOrNull()?.let { parent ->
                        {
                            Text(
                                parent.name,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                DearbyGroupDivider()
            }
            DearbyAddRow(stringResource(R.string.job_desired_add), enabled, {
                onOpen(SHEET_DESIRED)
            })
        }
        Spacer(Modifier.height(24.dp))
        DearbyGroup {
            PublicSwitchRow(
                checked = profile.jobPublic,
                onCheckedChange = onPublicChange,
                // 지금 상태 · 현직업 · 희망 직무 · 구직 중이 모두 비면 서버가 늘 비공개로 둔다
                enabled = enabled &&
                    (
                        status != null || jobs.isNotEmpty() || profile.desiredJobs.isNotEmpty() ||
                            profile.jobSeeking
                        ),
            )
        }
    }
}

// 현직업 줄을 가리키는 시트 이름: `job:<조직 id>|<직무 id 또는 빈 글>`. 같은 조직 · 직무는 두 번 없다
private fun CurrentJob.sheetId(): String =
    SHEET_JOB + key.organizationId + "|" + key.jobId.orEmpty()

private fun currentJobKeyOf(sheetId: String): CurrentJobKey? {
    val parts = sheetId.removePrefix(SHEET_JOB).split("|", limit = 2)
    if (parts.size != 2) return null
    return CurrentJobKey(parts[0], parts[1].ifEmpty { null })
}

// 열린 시트 하나. 시트는 연 때의 줄을 쥔다: 저장으로 프로필이 바뀌어도 내려가는 동안 내용이 바뀌거나 사라지지 않게
// `remember(id)`로 처음 한 번만 프로필에서 찾는다. 줄이 이미 없으면(다른 곳에서 지워짐) 바로 닫는다
@Composable
private fun JobSheets(
    id: String,
    profile: MyProfile,
    store: MyProfileStore,
    organizations: OrganizationApi,
    categories: CategoryApi,
    onDismiss: () -> Unit,
) {
    when {
        id == SHEET_NEW_JOB -> CurrentJobSheet(null, store, organizations, categories, onDismiss)

        id == SHEET_DESIRED -> DesiredJobsSheet(profile.desiredJobs, store, categories, onDismiss)

        id.startsWith(SHEET_JOB) -> {
            val job = remember(id) {
                currentJobKeyOf(id)?.let { key ->
                    profile.currentJobs.firstOrNull { it.key == key }
                }
            }
            if (job != null) {
                CurrentJobSheet(job, store, organizations, categories, onDismiss)
            } else {
                LaunchedEffect(Unit) { onDismiss() }
            }
        }

        else -> LaunchedEffect(Unit) { onDismiss() }
    }
}

// 지금 상태 줄: 누르면 메뉴(재직 · 학생 · 프리랜서 · 무직 · 선택 안 함). 현직업이 있는데 무직을 고르면 함께 지워진다고 한 번 묻는다
@Composable
private fun StatusRow(
    status: EmploymentStatus?,
    jobCount: Int,
    enabled: Boolean,
    onChange: (EmploymentStatus?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var confirmingUnemployed by remember { mutableStateOf(false) }
    Box {
        ListItem(
            headlineContent = { Text(stringResource(R.string.job_status)) },
            modifier = Modifier.clickable(
                enabled = enabled,
                role = Role.DropdownList,
                onClick = { expanded = true },
            ),
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        status?.label ?: stringResource(R.string.job_status_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        DearbyDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            EmploymentStatus.entries.forEach { next ->
                DropdownMenuItem(
                    text = { Text(next.label) },
                    onClick = {
                        expanded = false
                        when {
                            next == status -> Unit

                            next == EmploymentStatus.Unemployed && jobCount > 0 ->
                                confirmingUnemployed = true

                            else -> onChange(next)
                        }
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.job_status_none)) },
                onClick = {
                    expanded = false
                    if (status != null) onChange(null)
                },
            )
        }
    }
    if (confirmingUnemployed) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { confirmingUnemployed = false },
            title = { Text(stringResource(R.string.job_status_unemployed_title)) },
            text = { Text(stringResource(R.string.job_status_unemployed_message, jobCount)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingUnemployed = false
                    onChange(EmploymentStatus.Unemployed)
                }) { Text(stringResource(R.string.job_status_unemployed_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingUnemployed = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

// 구직 중 줄: 지금 상태와 따로 켜는 스위치. 바꾸는 즉시 저장한다
@Composable
private fun SeekingRow(seeking: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.job_seeking)) },
        modifier = Modifier.toggleable(
            value = seeking,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onChange,
        ),
        trailingContent = {
            Switch(
                checked = seeking,
                onCheckedChange = null,
                enabled = enabled,
                colors = dearbySwitchColors(),
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

// 현직업 줄: 첫 줄에 `상위 조직 › `(보조 글자)와 조직 이름, 둘째 줄에 `직무 · 직급`, 오른쪽에 화살표. 줄 전체가 하나의 누르는 대상이다
@Composable
private fun JobRow(job: CurrentJob, enabled: Boolean, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val title: AnnotatedString = buildAnnotatedString {
        job.organization.chainPrefix().takeIf(String::isNotEmpty)?.let {
            withStyle(SpanStyle(color = muted)) { append(it) }
        }
        append(job.organization.name)
    }
    ListItem(
        headlineContent = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = Modifier.clickable(
            enabled = enabled,
            onClickLabel = stringResource(R.string.profile_edit_row_edit),
            role = Role.Button,
            onClick = onClick,
        ),
        supportingContent = job.detail()?.let {
            {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        trailingContent = {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
