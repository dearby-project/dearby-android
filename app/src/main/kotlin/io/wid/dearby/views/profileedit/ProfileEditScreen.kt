package io.wid.dearby.views.profileedit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.profile.ProfileInput
import io.wid.dearby.entities.profile.ProfileLimits
import io.wid.dearby.entities.profile.ProfilePatch
import io.wid.dearby.entities.profile.ui.Avatar
import io.wid.dearby.entities.project.MyProjectsState
import io.wid.dearby.entities.project.MyProjectsStore
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.features.editprofile.rememberSaveFailureText
import io.wid.dearby.features.editprofile.runSave
import io.wid.dearby.features.editproject.GitHubController
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.dearbyTextFieldColors
import kotlinx.coroutines.launch

// 이름 · 직업 · 소개와 공개 둘의 초안. 완료가 한 번에 저장한다(서버 PATCH가 이 다섯 칸을 바꾼다)
private data class Draft(
    val name: String,
    val job: String,
    val jobPublic: Boolean,
    val bio: String,
    val bioPublic: Boolean,
) {
    /** 앞뒤 공백을 지우고 값이 없는 직업 · 소개의 공개는 끈다(서버 규칙과 같다). 바뀐 것을 가를 때와 보낼 때 쓴다 */
    fun normalized(): Draft {
        val trimmedJob = job.trim()
        val trimmedBio = bio.trim()
        return Draft(
            name = name.trim(),
            job = trimmedJob,
            jobPublic = jobPublic && trimmedJob.isNotEmpty(),
            bio = trimmedBio,
            bioPublic = bioPublic && trimmedBio.isNotEmpty(),
        )
    }

    companion object {
        fun of(profile: MyProfile) = Draft(
            name = profile.name,
            job = profile.job.orEmpty(),
            jobPublic = profile.jobPublic,
            bio = profile.bio.orEmpty(),
            bioPublic = profile.bioPublic,
        ).normalized()

        val Saver = listSaver<Draft, Any>(
            save = { listOf(it.name, it.job, it.jobPublic, it.bio, it.bioPublic) },
            restore = {
                Draft(
                    it[0] as String,
                    it[1] as String,
                    it[2] as Boolean,
                    it[3] as String,
                    it[4] as Boolean,
                )
            },
        )
    }
}

/**
 * 프로필 수정(시안 ㉗-b, 설정 맨 위 카드와 내 프로필의 수정 액션으로 연다): 첫 글자 원 → 핸들 → 기본(이름 · 직업 · 소개와
 * 직업 · 소개 공개) → 연락처 → SNS → 링크. 사진 바꾸기는 업로드가 붙은 뒤에 더한다(지금 원은 누를 수 없다).
 * 이름 · 직업 · 소개와 공개 스위치 둘은 이 화면의 초안이고 `완료`가 바뀐 칸만 한 번에 저장한다.
 * 연락처 · SNS · 링크 항목은 줄을 누르면 열리는 시트에서 바로 저장한다(완료와 따로). 편집 화면이라 뒤로 가기 대신 닫기(X)를 두고,
 * 초안이 바뀌었으면 닫기 · 시스템 뒤로가 한 번 묻는다. 프로필이 사라지면(Missing) 닫는다
 */
@Composable
fun ProfileEditScreen(
    profile: MyProfileState,
    store: MyProfileStore,
    profiles: ProfileApi,
    projects: MyProjectsState,
    projectsStore: MyProjectsStore,
    projectApi: ProjectApi,
    github: GitHubController,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 화면이 다시 만들어져 프로필이 아직 비어 있으면(진입은 Loaded일 때만 열린다) 한 번 묻는다
    LaunchedEffect(Unit) {
        if (profile is MyProfileState.Loading) store.load()
    }
    LaunchedEffect(profile) {
        if (profile == MyProfileState.Missing) onBack()
    }
    // 설정에서 곧바로 열려 프로젝트 목록을 아직 묻지 않았으면 한 번 묻는다
    LaunchedEffect(Unit) {
        if (projects is MyProjectsState.Loading) projectsStore.load()
    }
    when (profile) {
        is MyProfileState.Loaded ->
            ProfileEditForm(
                profile.profile,
                store,
                profiles,
                projects,
                projectsStore,
                projectApi,
                github,
                onBack,
                modifier,
            )

        else -> EditFrame(onClose = onBack, modifier = modifier) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (profile == MyProfileState.Failed) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Text(
                            stringResource(R.string.profile_load_failed),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TealFill,
                                contentColor = OnTealFill,
                            ),
                        ) { Text(stringResource(R.string.retry)) }
                    }
                } else if (profile == MyProfileState.Loading) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

// 앱 막대(닫기 · 제목 · 선택 액션)가 있는 편집 화면의 틀. 안전 영역은 바깥 DearbyApp이 비웠다(README "안전 영역")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditFrame(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            stringResource(R.string.profile_edit_title),
                            modifier = Modifier.semantics { heading() },
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onClose, enabled = !busy) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.profile_edit_close),
                            )
                        }
                    },
                    actions = { action?.invoke() },
                )
                if (busy) {
                    val label = stringResource(R.string.profile_edit_busy)
                    LinearProgressIndicator(
                        Modifier.fillMaxWidth().semantics { contentDescription = label },
                    )
                }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) { content() }
    }
}

@Composable
private fun ProfileEditForm(
    profile: MyProfile,
    store: MyProfileStore,
    profiles: ProfileApi,
    projects: MyProjectsState,
    projectsStore: MyProjectsStore,
    projectApi: ProjectApi,
    github: GitHubController,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val describe = rememberSaveFailureText()
    // 초안과 연 때의 기준은 회전 · 프로세스 재생성에도 남긴다(기준이 바뀌면 바뀐 칸 판정이 흔들린다)
    var draft by rememberSaveable(stateSaver = Draft.Saver) { mutableStateOf(Draft.of(profile)) }
    val baseline by rememberSaveable(stateSaver = Draft.Saver) {
        mutableStateOf(Draft.of(profile))
    }
    // 열린 시트: "handle" · "entry:<type>" · "link:<주소>" · "link-new". 저장 가능한 문자열로 둔다
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var confirmingClose by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    val updating by store.updating.collectAsState()
    val projectUpdating by projectsStore.updating.collectAsState()

    val busy = saving || updating
    val next = draft.normalized()
    val dirty = next != baseline
    val canSave = next.name.isNotEmpty() && !busy

    fun requestClose() {
        if (busy) return
        if (dirty) confirmingClose = true else onBack()
    }

    // 저장 중에는 뒤로가 무시되고, 바뀐 것이 있으면 한 번 묻는다
    BackHandler(enabled = busy || dirty) { requestClose() }

    fun save() {
        if (!dirty) return onBack()
        saving = true
        failure = null
        scope.launch {
            try {
                // 바꾼 칸만 보낸다: 건드리지 않은 칸을 다른 기기에서 바뀐 값 위에 덮어쓰지 않는다
                val patch = ProfilePatch(
                    name = next.name.takeIf { it != baseline.name },
                    job = next.job.takeIf { it != baseline.job },
                    jobPublic = next.jobPublic.takeIf { it != baseline.jobPublic },
                    bio = next.bio.takeIf { it != baseline.bio },
                    bioPublic = next.bioPublic.takeIf { it != baseline.bioPublic },
                )
                val done = store.runSave(describe, { failure = it }) { update { patch } }
                if (done) onBack()
            } finally {
                saving = false
            }
        }
    }

    EditFrame(
        onClose = ::requestClose,
        modifier = modifier,
        busy = busy,
        action = {
            TextButton(onClick = ::save, enabled = canSave) {
                Text(stringResource(R.string.profile_edit_done))
            }
        },
    ) {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Avatar(
                name = draft.name,
                size = 96.dp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 16.dp),
            )
            HandleRow(profile.handle, enabled = !busy) { sheet = SHEET_HANDLE }
            BasicSection(draft) { draft = it }
            EntryGroups(profile, enabled = !busy, onOpen = { sheet = it })
            ProjectEditGroup(
                state = projects,
                enabled = !busy && !projectUpdating,
                onOpen = { sheet = it },
                onReload = { scope.launch { projectsStore.load() } },
            )
        }
    }

    sheet?.let { id ->
        if (isProjectSheet(id)) {
            ProjectSheetHost(
                id = id,
                profile = profile,
                state = projects,
                projects = projectsStore,
                api = projectApi,
                github = github,
                onDismiss = { sheet = null },
            )
        } else {
            EditSheets(
                id = id,
                profile = profile,
                store = store,
                profiles = profiles,
                onDismiss = { sheet = null },
            )
        }
    }

    if (confirmingClose) {
        AlertDialog(
            onDismissRequest = { confirmingClose = false },
            title = { Text(stringResource(R.string.profile_edit_discard_title)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingClose = false
                    onBack()
                }) { Text(stringResource(R.string.profile_edit_discard)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClose = false }) {
                    Text(stringResource(R.string.profile_edit_keep_editing))
                }
            },
        )
    }

    failure?.let { message ->
        AlertDialog(
            onDismissRequest = { failure = null },
            title = { Text(stringResource(R.string.profile_edit_save_failed)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { failure = null }) {
                    Text(stringResource(R.string.confirm))
                }
            },
        )
    }
}

// 핸들 줄: 누르면 핸들 바꾸기 시트. 저장하는 동안은 누를 수 없다(핸들 시트는 저장을 한 번에 하나로 묶는 규칙 밖이라
// 같은 때에 다른 저장이 가지 않게 이 줄이 막는 것이 유일한 보장이다)
@Composable
private fun HandleRow(handle: String, enabled: Boolean, onClick: () -> Unit) {
    DearbyGroup {
        ListItem(
            headlineContent = {
                Text(
                    stringResource(R.string.account_handle),
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            modifier = Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            leadingContent = {
                Icon(
                    Icons.Outlined.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "@$handle",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@Composable
private fun BasicSection(draft: Draft, onChange: (Draft) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        DearbyGroupHeader(
            stringResource(R.string.profile_edit_basic),
            Modifier.weight(1f),
        )
        // 스위치 열 위의 라벨이다. 스위치마다 "직업 공개" 같은 이름이 있어 화면 읽기는 건너뛴다
        Text(
            stringResource(R.string.profile_edit_public),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(52.dp).padding(bottom = 8.dp).clearAndSetSemantics {},
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextField(
            value = draft.name,
            onValueChange = {
                onChange(draft.copy(name = ProfileInput.line(it, ProfileLimits.NAME)))
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.profile_edit_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
            colors = dearbyTextFieldColors(),
        )
        TextField(
            value = draft.job,
            onValueChange = {
                val job = ProfileInput.line(it, ProfileLimits.JOB)
                // 값을 비우면 공개는 꺼진다(서버 규칙). 다시 넣으면 꺼진 채 시작한다
                onChange(draft.copy(job = job, jobPublic = draft.jobPublic && job.isNotBlank()))
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.profile_edit_job)) },
            trailingIcon = {
                PublicSwitch(
                    checked = draft.jobPublic,
                    enabled = draft.job.isNotBlank(),
                    description = stringResource(R.string.profile_edit_job_public),
                ) { onChange(draft.copy(jobPublic = it)) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            colors = dearbyTextFieldColors(),
        )
        TextField(
            value = draft.bio,
            onValueChange = {
                val bio = ProfileInput.bio(it)
                onChange(draft.copy(bio = bio, bioPublic = draft.bioPublic && bio.isNotBlank()))
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.profile_edit_bio)) },
            trailingIcon = {
                PublicSwitch(
                    checked = draft.bioPublic,
                    enabled = draft.bio.isNotBlank(),
                    description = stringResource(R.string.profile_edit_bio_public),
                ) { onChange(draft.copy(bioPublic = it)) }
            },
            maxLines = ProfileLimits.BIO_LINES,
            colors = dearbyTextFieldColors(),
        )
    }
}

// 공개 스위치. 스위치는 라벨 인자가 없어 화면 읽기 이름을 직접 준다
@Composable
private fun PublicSwitch(
    checked: Boolean,
    enabled: Boolean,
    description: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = description },
    )
}
