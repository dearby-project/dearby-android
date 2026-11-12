package io.wid.dearby.features.editprofile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.category.CategoryApi
import io.wid.dearby.entities.category.CategoryNode
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.organization.subtitle
import io.wid.dearby.entities.organization.ui.OrganizationThumbnail
import io.wid.dearby.entities.profile.CurrentJob
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.shared.ui.EntrySheetFrame
import io.wid.dearby.shared.ui.dearbyTextFieldColors

/**
 * 현직업 한 건을 더하거나 고치는 시트(세 플랫폼 구성안 v2): 폼(조직 필수 · 직무 선택) → 고르기 → 폼을 한 시트 안에서 본문만 갈아끼운다.
 * [existing]이 null이면 추가다(연 때의 줄이고 이후의 프로필 변화는 따르지 않는다). 저장은 현직업 배열만 바로 보내고
 * (화면의 완료와 따로) 성공하면 닫는다. 같은 조직 · 직무를 두 번 넣는 것은 서버가 400으로 거절하고 그 문장을 보인다.
 * 입력과 저장은 [CurrentJobViewModel]이 맡고 이 진입 Composable만 닿는다
 */
@Composable
fun CurrentJobSheet(
    existing: CurrentJob?,
    store: MyProfileStore,
    organizations: OrganizationApi,
    categories: CategoryApi,
    onDismiss: () -> Unit,
) {
    val model = viewModel {
        CurrentJobViewModel(createSavedStateHandle(), store, organizations, categories)
    }
    // 시트를 열 때 연 때의 줄로 채운다(회전 · 프로세스 재생성에서는 그대로 둔다)
    remember(model) { model.open(existing) }
    val page by model.page.collectAsState()
    val form by model.form.collectAsState()
    val state by model.uiState.collectAsState()
    val updating by store.updating.collectAsState()
    val describe = rememberSaveFailureText()
    val editing = state.editing

    EntrySheetFrame(
        title = when (page) {
            JobPage.Form -> stringResource(
                if (editing) R.string.job_sheet_edit_title else R.string.job_sheet_add_title,
            )

            JobPage.Organization -> stringResource(R.string.job_organization_pick)

            JobPage.Job -> stringResource(R.string.job_job_pick)

            JobPage.Rank -> stringResource(R.string.job_rank_pick)
        },
        saveLabel = stringResource(
            if (editing) R.string.entry_sheet_save else R.string.entry_sheet_add,
        ),
        hasChanges = state.hasChanges,
        canSave = state.canSave,
        busy = updating,
        errorMessage = state.failure?.let(describe),
        onSave = model::submit,
        onDismiss = {
            model.reset()
            onDismiss()
        },
        deleteLabel = if (editing) stringResource(R.string.job_delete) else null,
        actions = page == JobPage.Form,
        onDelete = model::remove,
    ) {
        // 고르기에서 뒤로 가면 시트가 닫히지 않고 폼으로 돌아간다. 시트는 별도 창이라 이 안에서 받아야 시트의 뒤로가 먼저 오지 않는다
        BackHandler(enabled = page != JobPage.Form) { model.backToForm() }
        when (page) {
            JobPage.Form -> JobFormPage(
                form = form,
                onPickOrganization = model::showOrganizations,
                onPickJob = model::showJobs,
                onClearJob = model::clearJob,
                onPickRank = model::showRanks,
                onClearRank = model::clearRank,
            )

            JobPage.Organization -> OrganizationPicker(model)

            JobPage.Job -> JobPicker(model)

            JobPage.Rank -> RankPicker(model)
        }
    }
}

@Composable
private fun JobFormPage(
    form: JobForm,
    onPickOrganization: () -> Unit,
    onPickJob: () -> Unit,
    onClearJob: () -> Unit,
    onPickRank: () -> Unit,
    onClearRank: () -> Unit,
) {
    Column {
        ListItem(
            overlineContent = { Text(stringResource(R.string.job_organization)) },
            headlineContent = {
                Text(
                    form.organizationName.ifBlank {
                        stringResource(R.string.job_organization_pick)
                    },
                    color = if (form.hasOrganization) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            supportingContent = form.organizationNote?.let {
                { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            },
            trailingContent = { Chevron() },
            modifier = Modifier.clickable(role = Role.Button, onClick = onPickOrganization),
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        OptionalPickRow(
            label = stringResource(R.string.job_job),
            value = form.jobName,
            pickLabel = stringResource(R.string.job_job_pick),
            clearLabel = stringResource(R.string.job_job_clear),
            onPick = onPickJob,
            onClear = onClearJob,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        OptionalPickRow(
            label = stringResource(R.string.job_rank),
            value = form.rankName,
            pickLabel = stringResource(R.string.job_rank_pick),
            clearLabel = stringResource(R.string.job_rank_clear),
            onPick = onPickRank,
            onClear = onClearRank,
        )
    }
}

// 선택 항목(직무 · 직급) 줄: 고르기 전에는 고르기 안내와 화살표, 고른 뒤에는 이름과 지우기(x). 줄을 누르면 고르기 쪽으로 간다
@Composable
private fun OptionalPickRow(
    label: String,
    value: String?,
    pickLabel: String,
    clearLabel: String,
    onPick: () -> Unit,
    onClear: () -> Unit,
) {
    ListItem(
        overlineContent = { Text(label) },
        headlineContent = {
            Text(
                value ?: pickLabel,
                color = if (value != null) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.primary
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            if (value != null) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Filled.Close, contentDescription = clearLabel)
                }
            } else {
                Chevron()
            }
        },
        modifier = Modifier.clickable(role = Role.Button, onClick = onPick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
private fun Chevron() {
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// 고르기 쪽의 머리: 뒤로(폼으로) + 검색 칸. 처음 열 때 바로 입력할 수 있게 초점을 준다
@Composable
private fun PickerHeader(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.job_picker_back),
            )
        }
        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).focusRequester(focus),
            placeholder = { Text(placeholder) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Search,
            ),
            colors = dearbyTextFieldColors(),
        )
    }
}

@Composable
private fun OrganizationPicker(model: CurrentJobViewModel) {
    val query by model.orgQuery.collectAsState()
    val search by model.organizationSearch.collectAsState()
    PickerHeader(
        query = query,
        placeholder = stringResource(R.string.job_organization_search),
        onQueryChange = model::onOrgQueryChange,
        onBack = model::backToForm,
    )
    LazyColumn(Modifier.heightIn(min = PickerMinHeight)) {
        when (val state = search) {
            OrganizationSearch.Idle -> Unit

            OrganizationSearch.Loading -> item { Loading() }

            OrganizationSearch.Failed -> item { LoadFailed(model::retryOrganizations) }

            is OrganizationSearch.Loaded -> {
                // 결과 맨 위의 새로 더하기 줄: 같은 이름의 결과가 없을 때만. 목록에 없는 조직을 이름으로 더한다
                if (state.canAdd) {
                    item(key = "new") {
                        NewOrganizationRow(state.query, model::addOrganizationByName)
                    }
                }
                items(state.items, key = { it.id }) { organization ->
                    OrganizationResult(organization) { model.pickOrganization(organization) }
                }
            }
        }
    }
}

@Composable
private fun NewOrganizationRow(query: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = {
            Text(
                stringResource(R.string.job_organization_new, query),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = {
            Icon(
                Icons.Outlined.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

// 결과 줄: 로고 · 이름 · 부제(상위 조직 사슬과 지역). 같은 이름의 학과 · 기관을 가른다
@Composable
private fun OrganizationResult(organization: Organization, onClick: () -> Unit) {
    val note = organization.subtitle()
    ListItem(
        headlineContent = {
            Text(organization.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = note?.let {
            { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        },
        leadingContent = { OrganizationThumbnail(organization, 40.dp) },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
private fun JobPicker(model: CurrentJobViewModel) {
    val query by model.categoryQuery.collectAsState()
    val picker by model.jobPicker.collectAsState()
    PickerHeader(
        query = query,
        placeholder = stringResource(R.string.job_job_search),
        onQueryChange = model::onCategoryQueryChange,
        onBack = model::backToForm,
    )
    TreeBody(picker, R.string.job_job_none, model::retryJobs, model::pickJob, boldTop = true)
}

@Composable
private fun RankPicker(model: CurrentJobViewModel) {
    val query by model.categoryQuery.collectAsState()
    val picker by model.rankPicker.collectAsState()
    PickerHeader(
        query = query,
        placeholder = stringResource(R.string.job_rank_search),
        onQueryChange = model::onCategoryQueryChange,
        onBack = model::backToForm,
    )
    TreeBody(
        picker,
        R.string.job_rank_none,
        model::retryRanks,
        model::pickRank,
        model::broadenRanks,
    )
}

// 나무 목록(직무 · 직급 공통): 좁힌 보기의 출처 한 줄 → 줄들 → 맨 아래 `다른 직급 찾기`. [onBroaden]은 좁힌 보기에만 쓴다
@Composable
private fun TreeBody(
    picker: TreePicker,
    noneText: Int,
    onRetry: () -> Unit,
    onPick: (CategoryNode) -> Unit,
    onBroaden: () -> Unit = {},
    boldTop: Boolean = false,
) {
    LazyColumn(Modifier.heightIn(min = PickerMinHeight)) {
        when (picker) {
            TreePicker.Loading -> item { Loading() }

            TreePicker.Failed -> item { LoadFailed(onRetry) }

            is TreePicker.Rows -> {
                picker.source?.let { source ->
                    item(key = "source") {
                        Text(
                            stringResource(
                                if (source.ofOrganization) {
                                    R.string.job_rank_source_organization
                                } else {
                                    R.string.job_rank_source_default
                                },
                                source.name,
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .semantics { heading() },
                        )
                    }
                }
                if (picker.rows.isEmpty()) {
                    item(key = "none") {
                        Text(
                            stringResource(noneText),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                items(picker.rows, key = { it.node.id }) { row ->
                    // 자식이 있는 맨 위 단계(직급 전체 나무의 갈래)는 소제목이다
                    if (picker.headers && row.path.isEmpty() && row.node.children.isNotEmpty()) {
                        TreeHeader(row.node.name)
                    } else {
                        CategoryRowItem(
                            node = row.node,
                            depth = row.depth,
                            path = row.path.joinToString(" › "),
                            bold = boldTop,
                        ) { onPick(row.node) }
                    }
                }
                if (picker.source != null) {
                    item(key = "broaden") {
                        TextButton(onClick = onBroaden, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.job_rank_broaden))
                        }
                    }
                }
            }
        }
    }
}

// 소제목 줄(직급 전체 나무의 갈래): 고르지 않고 화면 읽기가 제목으로 읽는다
@Composable
private fun TreeHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { heading() },
    )
}

// 나무 줄: 들여쓰기로 아래 단계를 보이고, 검색 결과는 평평하게 두고 부제에 조상 사슬을 보인다. [bold]이면 맨 위 단계를 굵게
// 쓴다(직무의 직군). 직급은 맨 위가 소제목이거나 좁힌 보기의 직계 자손이라 굵게 하지 않는다
@Composable
private fun CategoryRowItem(
    node: CategoryNode,
    depth: Int,
    path: String,
    bold: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = {
            Text(
                node.name,
                fontWeight = if (bold && depth == 0 &&
                    path.isEmpty()
                ) {
                    FontWeight.SemiBold
                } else {
                    null
                },
            )
        },
        supportingContent = path.takeIf(String::isNotEmpty)?.let { { Text(it) } },
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = (depth * 16).dp),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
private fun Loading() {
    val label = stringResource(R.string.job_picker_loading)
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun LoadFailed(onRetry: () -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.job_picker_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

private val PickerMinHeight = 320.dp
