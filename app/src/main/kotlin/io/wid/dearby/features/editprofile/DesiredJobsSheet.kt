package io.wid.dearby.features.editprofile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.category.CategoryApi
import io.wid.dearby.entities.category.CategoryRef
import io.wid.dearby.entities.profile.MyProfileStore
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.EntrySheetFrame

/**
 * 희망 직무 고르기 시트: 검색 칸 아래 직무 나무를 체크 줄로 보이고(최대 [DESIRED_JOBS_MAX]개, 어느 깊이든), 아래 `고르기`가
 * `desiredJobIds` 통째로 바로 저장한다. [existing]은 지금 고른 것이다(연 때의 값이고 이후의 프로필 변화는 따르지 않는다).
 * 조상과 자손을 함께 골라도 막지 않는다: 서버가 저장할 때 자손만 남기고 정리된 목록을 돌려준다
 */
@Composable
fun DesiredJobsSheet(
    existing: List<CategoryRef>,
    store: MyProfileStore,
    categories: CategoryApi,
    onDismiss: () -> Unit,
) {
    val model = viewModel { DesiredJobsViewModel(createSavedStateHandle(), store, categories) }
    remember(model) { model.open(existing) }
    val query by model.query.collectAsState()
    val selected by model.selected.collectAsState()
    val picker by model.picker.collectAsState()
    val state by model.uiState.collectAsState()
    val updating by store.updating.collectAsState()
    val describe = rememberSaveFailureText()

    EntrySheetFrame(
        title = stringResource(R.string.job_desired),
        saveLabel = stringResource(R.string.job_pick_confirm),
        hasChanges = state.hasChanges,
        canSave = state.hasChanges,
        busy = updating,
        errorMessage = state.failure?.let(describe),
        onSave = model::submit,
        onDismiss = {
            model.reset()
            onDismiss()
        },
        cancel = false,
    ) {
        Column(Modifier.fillMaxWidth().heightIn(max = pickerBodyHeight())) {
            PickerSearchField(query, stringResource(R.string.job_job_search), model::onQueryChange)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 16.dp),
            ) {
                when (val rows = picker) {
                    JobPicker.Loading -> PickerLoading()

                    JobPicker.Failed -> PickerLoadFailed(model::retry)

                    is JobPicker.Rows ->
                        if (rows.rows.isEmpty()) {
                            Text(
                                stringResource(R.string.job_job_none),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp),
                            )
                        } else {
                            DearbyGroup {
                                rows.rows.forEachIndexed { index, row ->
                                    if (index > 0) DearbyGroupDivider()
                                    val checked = row.node.id in selected
                                    CheckRow(
                                        checked = checked,
                                        onToggle = { model.toggle(row.node.id) },
                                        modifier = Modifier.padding(start = (row.depth * 16).dp),
                                        // 5개가 차면 고르지 않은 줄은 잠근다
                                        enabled = checked || selected.size < DESIRED_JOBS_MAX,
                                        supporting = row.path.takeIf {
                                            it.isNotEmpty()
                                        }?.let { path ->
                                            { Text(path.joinToString(" › ")) }
                                        },
                                    ) {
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
