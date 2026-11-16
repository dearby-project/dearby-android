package io.wid.dearby.features.editprofile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.category.CategoryApi
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.organization.subtitle
import io.wid.dearby.entities.organization.ui.OrganizationThumbnail
import io.wid.dearby.entities.profile.CurrentJob
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyValueRow
import io.wid.dearby.shared.ui.EntrySheetFrame
import io.wid.dearby.shared.ui.isDearbyDark

/**
 * 현직업 한 건을 더하거나 고치는 시트(직업 시안 "현직업 시트"): 폼(조직 · 직무 줄) → 고르기 → 폼을 한 시트 안에서 본문만
 * 갈아끼운다. 고르기 쪽은 라디오로 고른 뒤 아래 `고르기` 단추로 폼에 반영한다. [existing]이 null이면 추가다(연 때의 줄이고
 * 이후의 프로필 변화는 따르지 않는다). 저장은 현직업 배열만 바로 보내고(화면의 완료와 따로) 성공하면 닫는다. 같은 조직 · 직무를
 * 두 번 넣는 것은 서버가 400으로 거절하고 그 문장을 보인다. 입력과 저장은 [CurrentJobViewModel]이 맡고 이 진입 Composable만 닿는다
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
    val canApply by model.canApply.collectAsState()
    val updating by store.updating.collectAsState()
    val describe = rememberSaveFailureText()
    val editing = state.editing
    val onForm = page == JobPage.Form

    EntrySheetFrame(
        title = if (onForm) {
            stringResource(
                if (editing) R.string.job_sheet_edit_title else R.string.job_sheet_add_title,
            )
        } else {
            null
        },
        saveLabel = stringResource(
            when {
                !onForm -> R.string.job_pick_confirm
                editing -> R.string.entry_sheet_save
                else -> R.string.entry_sheet_add
            },
        ),
        hasChanges = state.hasChanges,
        canSave = if (onForm) state.canSave else canApply,
        busy = updating,
        errorMessage = state.failure?.let(describe),
        // 고르기 쪽의 `고르기`는 폼에 반영만 하고 시트를 닫지 않는다(false)
        onSave = if (onForm) {
            model::submit
        } else {
            {
                model.applyPick()
                false
            }
        },
        onDismiss = {
            model.reset()
            onDismiss()
        },
        deleteLabel = if (editing && onForm) stringResource(R.string.job_delete) else null,
        cancel = false,
        onDelete = model::remove,
    ) {
        // 고르기에서 뒤로 가면 시트가 닫히지 않고 폼으로 돌아간다. 시트는 별도 창이라 이 안에서 받아야 시트의 뒤로가 먼저 오지 않는다
        BackHandler(enabled = !onForm) { model.backToForm() }
        when (page) {
            JobPage.Form -> JobFormCard(
                form,
                model::showOrganizations,
                model::showJobs,
                model::showRanks,
                model::clearJob,
                model::clearRank,
            )

            JobPage.Organization -> OrganizationPickPage(model)

            JobPage.Job -> JobPickPage(model)

            JobPage.Rank -> RankPickPage(model)
        }
    }
}

// 폼: 조직 · 직무 줄 한 카드. 줄은 이름표(왼쪽)와 고른 값(오른쪽, 보조 글자) + 화살표이고 누르면 고르기 쪽으로 간다
@Composable
private fun JobFormCard(
    form: JobForm,
    onPickOrganization: () -> Unit,
    onPickJob: () -> Unit,
    onPickRank: () -> Unit,
    onClearJob: () -> Unit,
    onClearRank: () -> Unit,
) {
    DearbyGroup {
        DearbyValueRow(
            stringResource(R.string.job_organization),
            form.organizationName,
            onPickOrganization,
        )
        DearbyGroupDivider()
        DearbyValueRow(
            label = stringResource(R.string.job_job),
            value = form.jobName.orEmpty(),
            onClick = onPickJob,
            onClear = onClearJob,
            clearLabel = stringResource(R.string.job_job_clear),
        )
        DearbyGroupDivider()
        DearbyValueRow(
            label = stringResource(R.string.job_rank),
            value = form.rankName.orEmpty(),
            onClick = onPickRank,
            onClear = onClearRank,
            clearLabel = stringResource(R.string.job_rank_clear),
        )
    }
}

@Composable
private fun OrganizationPickPage(model: CurrentJobViewModel) {
    val query by model.orgQuery.collectAsState()
    val search by model.organizationSearch.collectAsState()
    val pending by model.pending.collectAsState()
    Column(Modifier.fillMaxWidth().heightIn(max = pickerBodyHeight())) {
        PickerTitleRow(stringResource(R.string.job_organization), model::backToForm)
        PickerSearchField(
            query,
            stringResource(R.string.job_organization_search),
            model::onOrgQueryChange,
        )
        Column(
            Modifier.weight(1f).selectableGroup().verticalScroll(rememberScrollState())
                .padding(top = 16.dp),
        ) {
            when (val state = search) {
                OrganizationSearch.Idle -> Unit

                OrganizationSearch.Loading -> PickerLoading()

                OrganizationSearch.Failed -> PickerLoadFailed(model::retryOrganizations)

                is OrganizationSearch.Loaded -> {
                    if (state.items.isNotEmpty()) {
                        DearbyGroup {
                            state.items.forEachIndexed { index, organization ->
                                if (index > 0) DearbyGroupDivider()
                                OrganizationRadioRow(organization, pending == organization.id) {
                                    model.select(organization.id)
                                }
                            }
                        }
                    }
                    // 같은 이름의 조직이 없을 때만: 목록에 없는 조직을 이름으로 넣는다
                    if (state.canAdd) {
                        Spacer(Modifier.height(12.dp))
                        DearbyGroup {
                            NewOrganizationRow(state.query, pending == NEW_ORGANIZATION) {
                                model.select(NEW_ORGANIZATION)
                            }
                        }
                    }
                }
            }
        }
    }
}

// 결과 줄: 로고 · 이름(기업집단이면 "그룹" 배지) · 부제(상위 조직 사슬과 지역). 같은 이름의 학과 · 기관을 가른다
@Composable
private fun OrganizationRadioRow(
    organization: Organization,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val note = organization.subtitle()
    RadioRow(
        selected = selected,
        onSelect = onSelect,
        leading = { OrganizationThumbnail(organization, 34.dp) },
        supporting = note?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                organization.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (organization.isBusinessGroup) GroupBadge()
        }
    }
}

// 회색 채움 없이 선만 두른 알약 배지
@Composable
private fun GroupBadge() {
    Surface(
        shape = CircleShape,
        // 테두리 배지는 면을 올리지 않는다: 다크에서는 놓인 면이 비치게 투명
        color = if (isDearbyDark()) Color.Transparent else MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            stringResource(R.string.job_organization_group),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun NewOrganizationRow(query: String, selected: Boolean, onSelect: () -> Unit) {
    RadioRow(
        selected = selected,
        onSelect = onSelect,
        leading = {
            Icon(
                Icons.Outlined.AddCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
    ) {
        Text(
            stringResource(R.string.job_organization_new, query),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun JobPickPage(model: CurrentJobViewModel) {
    val query by model.categoryQuery.collectAsState()
    val picker by model.jobPicker.collectAsState()
    val pending by model.pending.collectAsState()
    Column(Modifier.fillMaxWidth().heightIn(max = pickerBodyHeight())) {
        PickerTitleRow(stringResource(R.string.job_job), model::backToForm)
        PickerSearchField(
            query,
            stringResource(R.string.job_job_search),
            model::onCategoryQueryChange,
        )
        Column(
            Modifier.weight(1f).selectableGroup().verticalScroll(rememberScrollState())
                .padding(top = 16.dp),
        ) {
            when (val state = picker) {
                JobPicker.Loading -> PickerLoading()

                JobPicker.Failed -> PickerLoadFailed(model::retryJobs)

                is JobPicker.Rows -> {
                    if (state.rows.isEmpty()) {
                        Text(
                            stringResource(R.string.job_job_none),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    } else {
                        DearbyGroup {
                            state.rows.forEachIndexed { index, row ->
                                if (index > 0) DearbyGroupDivider()
                                RadioRow(
                                    selected = pending == row.node.id,
                                    onSelect = { model.select(row.node.id) },
                                    modifier = Modifier.padding(start = (row.depth * 16).dp),
                                    supporting = row.path.takeIf { it.isNotEmpty() }?.let { path ->
                                        { Text(path.joinToString(" › ")) }
                                    },
                                ) {
                                    // 맨 위 단계(직군)는 굵게
                                    val top = row.depth == 0 && row.path.isEmpty()
                                    Text(
                                        row.node.name,
                                        fontWeight = if (top) FontWeight.SemiBold else null,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RankPickPage(model: CurrentJobViewModel) {
    val query by model.categoryQuery.collectAsState()
    val picker by model.rankPicker.collectAsState()
    val pending by model.pending.collectAsState()
    Column(Modifier.fillMaxWidth().height(pickerBodyHeight())) {
        PickerTitleRow(stringResource(R.string.job_rank), model::backToForm)
        PickerSearchField(
            query,
            stringResource(R.string.job_rank_search),
            model::onCategoryQueryChange,
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp),
        ) {
            when (val state = picker) {
                RankPicker.Loading -> PickerLoading()

                RankPicker.Failed -> PickerLoadFailed(model::retryRanks)

                is RankPicker.Sections -> {
                    if (state.sections.isEmpty()) {
                        Text(
                            stringResource(R.string.job_rank_none),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    // 고른 조직에서 쓰는 직급이 있으면 그 구역이 맨 위고, 나머지 구역들 앞에 `다른 직급` 소제목을 한 번 둔다
                    val hasOwn = state.sections.firstOrNull()?.title is RankTitle.Own
                    var othersShown = false
                    state.sections.forEach { section ->
                        if (hasOwn && section.title !is RankTitle.Own && !othersShown) {
                            othersShown = true
                            SectionTitle(
                                stringResource(R.string.job_rank_others),
                                strong = true,
                                top = 32,
                            )
                        }
                        when (val title = section.title) {
                            is RankTitle.Own -> SectionTitle(
                                stringResource(
                                    if (title.ofOrganization) {
                                        R.string.job_rank_source_organization
                                    } else {
                                        R.string.job_rank_source_default
                                    },
                                    title.name,
                                ),
                                strong = true,
                                top = 8,
                            )

                            is RankTitle.Group -> SectionTitle(title.name)

                            null -> Spacer(Modifier.height(12.dp))
                        }
                        DearbyGroup {
                            section.rows.forEachIndexed { index, row ->
                                if (index > 0) DearbyGroupDivider()
                                RadioRow(
                                    selected = pending == row.node.id,
                                    onSelect = { model.select(row.node.id) },
                                    modifier = Modifier.padding(start = (row.depth * 16).dp),
                                    supporting = row.path.takeIf { it.isNotEmpty() }?.let { path ->
                                        { Text(path.joinToString(" › ")) }
                                    },
                                ) { Text(row.node.name) }
                            }
                        }
                    }
                }
            }
        }
    }
}

// 구역 소제목: `○○에서 쓰는 직급` · `다른 직급`([strong])은 15sp 굵게 본문색, 갈래 이름은 13sp 굵게 보조색. 화면 읽기는 제목으로 읽는다
@Composable
private fun SectionTitle(text: String, strong: Boolean = false, top: Int = 16) {
    val typography = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Text(
        text,
        style = if (strong) typography.titleMedium else typography.titleSmall,
        color = if (strong) colors.onSurface else colors.onSurfaceVariant,
        modifier = Modifier
            .padding(start = 16.dp, top = top.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}
