package io.wid.dearby.views.profileedit

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Person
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.entities.profile.PhotoFailure
import io.wid.dearby.entities.profile.ProfileApi
import io.wid.dearby.entities.profile.ProfileLimits
import io.wid.dearby.entities.profile.canRetry
import io.wid.dearby.entities.profile.jobHeadline
import io.wid.dearby.entities.profile.ui.Avatar
import io.wid.dearby.entities.project.MyProjectsState
import io.wid.dearby.entities.project.MyProjectsStore
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.features.editprofile.rememberSaveFailureText
import io.wid.dearby.features.editproject.GitHubController
import io.wid.dearby.shared.api.UploadApi
import io.wid.dearby.shared.lib.squareJpeg
import io.wid.dearby.shared.ui.DearbyDropdownMenu
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbyValueRow
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.dearbyInlineTextFieldColors
import io.wid.dearby.shared.ui.dearbySwitchColors

/**
 * 프로필 수정(시안 ㉗-b, 설정 맨 위 카드와 내 프로필의 수정 액션으로 연다): 첫 글자 원 → 핸들 → 기본(이름 · 소개와
 * 소개 공개) → 직업(지금 상태 · 현직업, 세 플랫폼 구성안 v2) → 연락처 → SNS → 링크. 사진은 원 아래 `사진 바꾸기`로 고르면
 * (Photo Picker) 완료와 따로 바로 올려 붙인다. 이름 · 소개와 소개 공개 스위치는 이 화면의 초안이고 `완료`가 바뀐 칸만
 * 한 번에 저장한다. 직업 · 연락처 · SNS · 링크 항목은 줄을 누르면 열리는 시트(지금 상태는 메뉴)에서 바로 저장한다(완료와 따로). 편집 화면이라 뒤로 가기 대신 닫기(X)를 두고,
 * 초안이 바뀌었으면 닫기 · 시스템 뒤로가 한 번 묻는다. 프로필이 사라지면(Missing) 닫는다
 */
@Composable
fun ProfileEditScreen(
    profile: MyProfileState,
    store: MyProfileStore,
    profiles: ProfileApi,
    uploads: UploadApi,
    projects: MyProjectsState,
    projectsStore: MyProjectsStore,
    projectApi: ProjectApi,
    github: GitHubController,
    onBack: () -> Unit,
    onOpenJob: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resolver = LocalContext.current.applicationContext.contentResolver
    val model = viewModel {
        ProfileEditViewModel(createSavedStateHandle(), store, projectsStore, uploads) {
            resolver.squareJpeg(it, PHOTO_SIDE)
        }
    }
    val draft by model.draft.collectAsState()
    val state by model.uiState.collectAsState()
    LaunchedEffect(profile) {
        if (profile == MyProfileState.Missing) onBack()
    }
    val current = draft
    if (profile is MyProfileState.Loaded && current != null) {
        ProfileEditForm(
            profile = profile.profile,
            draft = current,
            state = state,
            store = store,
            profiles = profiles,
            projects = projects,
            projectsStore = projectsStore,
            projectApi = projectApi,
            github = github,
            onNameChange = model::onNameChange,
            onRealNameChange = model::onRealNameChange,
            onBioChange = model::onBioChange,
            onBioPublicChange = model::onBioPublicChange,
            onPhotoPicked = model::changePhoto,
            onPhotoRemove = model::removePhoto,
            onPhotoRetry = model::retryPhoto,
            onPhotoFailureShown = model::photoFailureShown,
            onPhotoNoticeShown = model::photoNoticeShown,
            onReloadProjects = model::reloadProjects,
            onSave = model::save,
            onFailureShown = model::failureShown,
            onClosed = {
                model.closedHandled()
                onBack()
            },
            onBack = onBack,
            onOpenJob = onOpenJob,
            modifier = modifier,
        )
    } else {
        EditFrame(onClose = onBack, modifier = modifier) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (profile == MyProfileState.Failed) {
                    DearbyEmptyState(
                        icon = Icons.Outlined.AccountCircle,
                        title = stringResource(R.string.profile_load_failed),
                        actionLabel = stringResource(R.string.retry),
                        onAction = onRetry,
                    )
                } else if (profile == MyProfileState.Loading || profile is MyProfileState.Loaded) {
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
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Scaffold(
        modifier = modifier,
        snackbarHost = snackbarHost,
        topBar = {
            Column {
                TopAppBar(
                    title = { DearbyScreenTitle(stringResource(R.string.profile_edit_title)) },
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
    draft: Draft,
    state: ProfileEditUiState,
    store: MyProfileStore,
    profiles: ProfileApi,
    projects: MyProjectsState,
    projectsStore: MyProjectsStore,
    projectApi: ProjectApi,
    github: GitHubController,
    onNameChange: (String) -> Unit,
    onRealNameChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onBioPublicChange: (Boolean) -> Unit,
    onPhotoPicked: (Uri) -> Unit,
    onPhotoRemove: () -> Unit,
    onPhotoRetry: () -> Unit,
    onPhotoFailureShown: () -> Unit,
    onPhotoNoticeShown: () -> Unit,
    onReloadProjects: () -> Unit,
    onSave: () -> Unit,
    onFailureShown: () -> Unit,
    onClosed: () -> Unit,
    onBack: () -> Unit,
    onOpenJob: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val describe = rememberSaveFailureText()
    // 열린 시트: "handle" · "entry:<type>" · "link:<주소>" · "link-new". 저장 가능한 문자열로 둔다
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmingClose by remember { mutableStateOf(false) }
    val busy = state.busy

    fun requestClose() {
        if (busy) return
        if (state.dirty) confirmingClose = true else onBack()
    }

    // 저장 중에는 뒤로가 무시되고, 바뀐 것이 있으면 한 번 묻는다
    BackHandler(enabled = busy || state.dirty) { requestClose() }

    // 저장이 끝났거나 저장할 것이 없으면 닫는다
    LaunchedEffect(state.closed) {
        if (state.closed) onClosed()
    }

    // 사진을 바꿨다 · 지웠다는 알림(웹의 토스트)
    val snackbar = remember { SnackbarHostState() }
    val photoChanged = stringResource(R.string.profile_edit_photo_changed)
    val photoRemoved = stringResource(R.string.profile_edit_photo_removed)
    LaunchedEffect(state.photoNotice) {
        val notice = state.photoNotice ?: return@LaunchedEffect
        onPhotoNoticeShown()
        snackbar.showSnackbar(if (notice == PhotoNotice.Changed) photoChanged else photoRemoved)
    }

    EditFrame(
        onClose = ::requestClose,
        modifier = modifier,
        busy = busy,
        snackbarHost = { DearbySnackbarHost(snackbar) },
        action = {
            TextButton(onClick = onSave, enabled = state.canSave) {
                Text(stringResource(R.string.profile_edit_done))
            }
        },
    ) {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            PhotoHeader(
                name = draft.name,
                imageUrl = profile.imageUrl,
                changeVisible = state.photoAvailable,
                changeEnabled = !busy,
                onPicked = onPhotoPicked,
                onRemove = onPhotoRemove,
            )
            HandleRow(profile.handle, enabled = !busy) { sheet = SHEET_HANDLE }
            BasicSection(
                draft = draft,
                jobSummary = profile.jobHeadline().orEmpty(),
                enabled = !busy,
                onNameChange = onNameChange,
                onRealNameChange = onRealNameChange,
                onBioChange = onBioChange,
                onBioPublicChange = onBioPublicChange,
                onOpenJob = onOpenJob,
            )
            EntryGroups(profile, enabled = !busy, onOpen = { sheet = it })
            ProjectEditGroup(
                state = projects,
                enabled = !busy && !state.projectUpdating,
                onOpen = { sheet = it },
                onReload = onReloadProjects,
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
            modifier = dearbyDialogOutline(),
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

    state.photoFailure?.let { failure ->
        val retry = failure.canRetry
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = onPhotoFailureShown,
            title = { Text(stringResource(R.string.profile_edit_photo_change)) },
            text = { Text(photoFailureText(failure)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onPhotoFailureShown()
                        if (retry) onPhotoRetry()
                    },
                ) { Text(stringResource(if (retry) R.string.retry else R.string.confirm)) }
            },
            dismissButton = if (retry) {
                {
                    TextButton(onClick = onPhotoFailureShown) {
                        Text(stringResource(R.string.profile_edit_close))
                    }
                }
            } else {
                null
            },
        )
    }

    state.failure?.let { failure ->
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = onFailureShown,
            title = { Text(stringResource(R.string.profile_edit_save_failed)) },
            text = { Text(describe(failure)) },
            confirmButton = {
                TextButton(onClick = onFailureShown) {
                    Text(stringResource(R.string.confirm))
                }
            },
        )
    }
}

// 사진 바꾸기 실패 안내(웹 photo.ts의 문장). 서버 문장(detail)이 있는 갈래는 그것을 먼저 보인다
@Composable
private fun photoFailureText(failure: PhotoFailure): String = when (failure) {
    PhotoFailure.Unusable -> stringResource(R.string.photo_failed_unusable)

    PhotoFailure.UploadRejected -> stringResource(R.string.photo_failed_upload)

    PhotoFailure.Missing -> stringResource(R.string.photo_failed_missing)

    PhotoFailure.StorageDisabled -> stringResource(R.string.photo_failed_storage_disabled)

    is PhotoFailure.RemoveFailed ->
        failure.detail?.takeIf(String::isNotBlank) ?: stringResource(R.string.photo_failed_remove)

    is PhotoFailure.RateLimited ->
        failure.detail?.takeIf(String::isNotBlank)
            ?: stringResource(R.string.photo_failed_rate_limited)

    is PhotoFailure.Other ->
        failure.detail?.takeIf(String::isNotBlank) ?: stringResource(R.string.photo_failed_generic)
}

// 올려 줄이는 사진의 한 변(px). 서버는 이미지를 줄이지 않고 화면은 원 96dp까지 그려 512로 충분하다
private const val PHOTO_SIDE = 512

// 사진 원과 그 아래 `사진 바꾸기`. 사진이 있으면 글자가 작은 메뉴(사진 고르기 · 사진 지우기)를 열고 없으면 바로 고른다.
// 올리는 동안은 화면 위 busy 막대가 알리고 글자는 누를 수 없다. 저장소가 꺼져 있으면(changeVisible false) 글자를 숨긴다.
// 고르기는 시스템 Photo Picker(권한이 필요 없다)다
@Composable
private fun PhotoHeader(
    name: String,
    imageUrl: String?,
    changeVisible: Boolean,
    changeEnabled: Boolean,
    onPicked: (Uri) -> Unit,
    onRemove: () -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) onPicked(it)
    }
    val pick = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    var menuOpen by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = if (changeVisible) 0.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Avatar(name = name, size = 96.dp, imageUrl = imageUrl)
        if (changeVisible) {
            Box {
                TextButton(
                    onClick = { if (imageUrl != null) menuOpen = true else pick() },
                    enabled = changeEnabled,
                ) { Text(stringResource(R.string.profile_edit_photo_change)) }
                DearbyDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.profile_edit_photo_pick)) },
                        onClick = {
                            menuOpen = false
                            pick()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(R.string.profile_edit_photo_remove),
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onRemove()
                        },
                    )
                }
            }
        }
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
                        style = MaterialTheme.typography.bodySmall,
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
private fun BasicSection(
    draft: Draft,
    jobSummary: String,
    enabled: Boolean,
    onNameChange: (String) -> Unit,
    onRealNameChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onBioPublicChange: (Boolean) -> Unit,
    onOpenJob: () -> Unit,
) {
    DearbyGroupHeader(stringResource(R.string.profile_edit_basic))
    DearbyGroup {
        TextField(
            value = draft.name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.profile_edit_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
            colors = dearbyInlineTextFieldColors(),
        )
        DearbyGroupDivider()
        // 실명은 본인만 본다. 명함에 담아 건넸을 때만 그 명함을 받은 사람에게 보인다(공개 스위치가 없다)
        TextField(
            value = draft.realName,
            onValueChange = onRealNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.profile_edit_real_name)) },
            supportingText = {
                Text(
                    stringResource(R.string.profile_edit_real_name_hint),
                    Modifier.padding(bottom = 8.dp),
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
            colors = dearbyInlineTextFieldColors(),
        )
        DearbyGroupDivider()
        // 직업은 이 화면에서 고치지 않고 직업 화면으로 들어간다. 첫 현직업 한 줄이 값으로 보인다
        DearbyValueRow(
            label = stringResource(R.string.job_group),
            value = jobSummary,
            onClick = onOpenJob,
            enabled = enabled,
        )
        DearbyGroupDivider()
        TextField(
            value = draft.bio,
            onValueChange = onBioChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.profile_edit_bio)) },
            trailingIcon = {
                PublicSwitch(
                    checked = draft.bioPublic,
                    enabled = draft.bio.isNotBlank(),
                    description = stringResource(R.string.profile_edit_bio_public),
                ) { onBioPublicChange(it) }
            },
            maxLines = ProfileLimits.BIO_LINES,
            colors = dearbyInlineTextFieldColors(),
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
        colors = dearbySwitchColors(),
        modifier = Modifier.semantics { contentDescription = description },
    )
}
