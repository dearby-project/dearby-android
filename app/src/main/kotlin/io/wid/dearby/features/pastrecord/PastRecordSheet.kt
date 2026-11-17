package io.wid.dearby.features.pastrecord

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.myactivity.PersonalOrganization
import io.wid.dearby.entities.myactivity.PersonalRecord
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.organization.subtitle
import io.wid.dearby.entities.pastrecord.PastRecordApi
import io.wid.dearby.entities.pastrecord.PastRecordDraft
import io.wid.dearby.entities.pastrecord.PastRecordKinds
import io.wid.dearby.entities.program.ProgramKind
import io.wid.dearby.entities.project.YearMonth
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.ui.DearbyChip
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.EntrySheetFrame
import io.wid.dearby.shared.ui.MonthPickerDialog
import io.wid.dearby.shared.ui.dearbySwitchColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.IOException

private const val PICKING_FROM = "from"
private const val PICKING_TO = "to"
private const val FIRST_YEAR = 2000
private const val SUGGESTIONS = 5
private const val SEARCH_DEBOUNCE_MS = 300L

/**
 * 목록에 없는 활동 추가 · 고치기 시트(계약 05 "지난 활동 추가" 2단계): 활동 이름, 조직(검색해 고르거나 직접 적기), 종류, 기간(시작 · 끝 달,
 * 끝이 없으면 아직 하는 중), 링크(선택), 수료 여부. [original]이 null이면 `POST`로 적고 있으면 `PUT`으로 고친다(휴지통 단추로 지운다).
 * 이벤트 종류(컨퍼런스 · 밋업 · 강연 · 워크숍)에는 수료를 남기지 않는다. 적자마자 내 활동 기록에 "본인이 기록함"으로 들어가고,
 * 반려된 기록은 까닭을 위에 보이고 그대로 고칠 수 있다. 저장 · 지우기가 끝나면 [onChanged]를 부른다(부른 쪽이 목록을 다시 받는다).
 * 입력이 있으면 스와이프 · 바깥 · 뒤로 가기 · 취소가 닫지 않고 한 번 묻는다(EntrySheetFrame)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PastRecordSheet(
    original: PersonalRecord?,
    api: PastRecordApi,
    organizations: OrganizationApi,
    onChanged: () -> Unit,
    onDismiss: () -> Unit,
    initialName: String = "",
) {
    val initial = remember(original, initialName) { original.toDraft(initialName) }
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var pickedId by rememberSaveable { mutableStateOf(initial.organization?.id) }
    var pickedName by rememberSaveable { mutableStateOf(initial.organization?.name) }
    var orgText by rememberSaveable { mutableStateOf(initial.organizationText) }
    var kind by rememberSaveable { mutableStateOf(initial.kind) }
    var from by rememberSaveable { mutableStateOf(initial.from.apiValue) }
    var to by rememberSaveable { mutableStateOf(initial.to?.apiValue) }
    var url by rememberSaveable { mutableStateOf(initial.url) }
    var completed by rememberSaveable { mutableStateOf(initial.completed) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }

    val draft = PastRecordDraft(
        name = name,
        organization = pickedId?.let { id -> pickedName?.let { PersonalOrganization(id, it) } },
        organizationText = orgText,
        kind = kind,
        from = YearMonth.parse(from) ?: initial.from,
        to = to?.let(YearMonth::parse),
        url = url,
        completed = completed,
    )
    val failed = stringResource(R.string.past_record_failed)
    val linked = stringResource(R.string.past_record_linked)
    val gone = stringResource(R.string.past_record_gone)
    val offline = stringResource(R.string.past_record_network)

    fun describe(error: Exception): String = when {
        error is IOException -> offline
        error is ApiException && error.code == "PAST_ACTIVITY_LINKED" -> linked
        error is ApiException && error.status == 404 -> gone
        else -> failed
    }

    EntrySheetFrame(
        title = stringResource(
            if (original ==
                null
            ) {
                R.string.past_record_add_title
            } else {
                R.string.past_record_edit_title
            },
        ),
        saveLabel = stringResource(
            if (original == null) R.string.entry_sheet_add else R.string.entry_sheet_save,
        ),
        hasChanges = draft != initial,
        canSave = draft.canSave,
        busy = false,
        errorMessage = failure,
        onSave = {
            try {
                if (original == null) api.create(draft) else api.update(original.id, draft)
                onChanged()
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = describe(e)
                false
            }
        },
        onDismiss = onDismiss,
        deleteLabel = if (original != null) stringResource(R.string.past_record_delete) else null,
        deleteMessage = stringResource(R.string.past_record_delete_message),
        scrollContent = true,
        onDelete = {
            try {
                api.delete(requireNotNull(original).id)
                onChanged()
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = describe(e)
                false
            }
        },
    ) {
        if (original?.rejected == true) {
            Text(
                original.reason?.takeIf(String::isNotBlank)?.let {
                    stringResource(R.string.past_record_rejected_note_reason, it)
                } ?: stringResource(R.string.past_record_rejected_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DearbyTextField(
            value = name,
            onValueChange = { name = it.take(PastRecordDraft.NAME_MAX) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.past_record_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        OrganizationField(
            pickedName = pickedName,
            text = orgText,
            organizations = organizations,
            onTextChange = { orgText = it.take(PastRecordDraft.NAME_MAX) },
            onPick = {
                pickedId = it.id
                pickedName = it.name
                orgText = ""
            },
            onClear = {
                pickedId = null
                pickedName = null
            },
        )
        Column {
            DearbyGroupHeader(stringResource(R.string.past_record_kind))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PastRecordKinds.all.forEach { code ->
                    DearbyChip(
                        label = ProgramKind.label(code).orEmpty(),
                        selected = kind == code,
                        onClick = {
                            kind = code
                            if (PastRecordKinds.isEvent(code)) completed = false
                        },
                    )
                }
            }
        }
        PeriodGroup(
            draft = draft,
            onPick = { picking = it },
            onOngoing = { ongoing -> to = if (ongoing) null else draft.from.apiValue },
        )
        DearbyTextField(
            value = url,
            onValueChange = { url = it.take(PastRecordDraft.URL_MAX) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.past_record_url)) },
            singleLine = true,
            isError = !draft.validUrl,
            supportingText = if (draft.validUrl) {
                null
            } else {
                { Text(stringResource(R.string.past_record_url_invalid)) }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
        )
        if (draft.completable) {
            DearbyGroup {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.past_record_completed)) },
                    modifier = Modifier.toggleable(
                        value = completed,
                        role = Role.Switch,
                        onValueChange = { completed = it },
                    ),
                    trailingContent = {
                        Switch(
                            checked = completed,
                            onCheckedChange = null,
                            colors = dearbySwitchColors(),
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }
    }

    picking?.let { which ->
        val value = if (which == PICKING_FROM) draft.from else draft.to ?: draft.from
        val years =
            listOfNotNull(draft.from.year, draft.to?.year, YearMonth.current().year, FIRST_YEAR)
        MonthPickerDialog(
            title = stringResource(
                if (which ==
                    PICKING_FROM
                ) {
                    R.string.project_period_from
                } else {
                    R.string.project_period_to
                },
            ),
            year = value.year,
            month = value.month,
            years = years.min()..years.max(),
            onPick = { year, month ->
                val picked = YearMonth(year, month)
                if (which == PICKING_FROM) {
                    // 끝이 시작보다 앞서게 되면 끝을 시작에 맞춘다
                    if (draft.to != null && draft.to < picked) to = picked.apiValue
                    from = picked.apiValue
                } else {
                    to = picked.apiValue
                }
                picking = null
            },
            onDismiss = { picking = null },
        )
    }
}

private fun PersonalRecord?.toDraft(initialName: String): PastRecordDraft {
    if (this == null) return PastRecordDraft(name = initialName)
    val start = YearMonth.parse(from) ?: YearMonth.current()
    return PastRecordDraft(
        name = name,
        organization = organization,
        organizationText = if (organization == null) organizationName.orEmpty() else "",
        kind = kind,
        from = start,
        to = YearMonth.parse(to),
        url = url.orEmpty(),
        completed = completed,
    )
}

// 조직: 고른 조직이 있으면 그 줄(바꾸기 단추), 없으면 입력 칸과 이름 검색 후보(`GET /v1/organizations?q=`). 후보를 고르지 않고 적은 글은 그대로 간다
@Composable
private fun OrganizationField(
    pickedName: String?,
    text: String,
    organizations: OrganizationApi,
    onTextChange: (String) -> Unit,
    onPick: (Organization) -> Unit,
    onClear: () -> Unit,
) {
    if (pickedName != null) {
        Column {
            DearbyGroupHeader(stringResource(R.string.past_record_organization))
            DearbyGroup {
                ListItem(
                    headlineContent = { Text(pickedName) },
                    trailingContent = {
                        IconButton(onClick = onClear) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(
                                    R.string.past_record_organization_clear,
                                ),
                            )
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }
        return
    }
    var suggestions by remember { mutableStateOf(emptyList<Organization>()) }
    // 고치기를 열 때 이미 적혀 있던 글로는 찾지 않는다(고르라고 권하지 않는다). 입력을 시작하면 찾는다
    var typed by remember { mutableStateOf(false) }
    val query = if (typed) text.trim() else ""
    LaunchedEffect(query) {
        if (query.isEmpty()) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(SEARCH_DEBOUNCE_MS)
        // 후보는 덤이라 실패해도 조용히 둔다(적은 글로 저장할 수 있다)
        suggestions = try {
            organizations.search(query.take(PastRecordDraft.NAME_MAX)).items.take(SUGGESTIONS)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }
    DearbyTextField(
        value = text,
        onValueChange = {
            typed = true
            onTextChange(it)
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.past_record_organization)) },
        supportingText = { Text(stringResource(R.string.past_record_organization_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Next,
        ),
    )
    if (suggestions.isNotEmpty()) {
        DearbyGroup {
            suggestions.forEachIndexed { index, organization ->
                if (index > 0) DearbyGroupDivider()
                ListItem(
                    headlineContent = { Text(organization.name) },
                    modifier = Modifier.clickable(role = Role.Button) { onPick(organization) },
                    supportingContent = organization.subtitle()?.let { { Text(it) } },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }
    }
}

@Composable
private fun PeriodGroup(
    draft: PastRecordDraft,
    onPick: (String) -> Unit,
    onOngoing: (Boolean) -> Unit,
) {
    Column {
        DearbyGroupHeader(stringResource(R.string.past_record_period))
        DearbyGroup {
            PeriodRow(stringResource(R.string.project_period_from), draft.from) {
                onPick(PICKING_FROM)
            }
            DearbyGroupDivider()
            val ongoing = draft.to == null
            ListItem(
                headlineContent = { Text(stringResource(R.string.project_in_progress)) },
                modifier = Modifier.toggleable(
                    value = ongoing,
                    role = Role.Switch,
                    onValueChange = onOngoing,
                ),
                trailingContent = {
                    Switch(
                        checked = ongoing,
                        onCheckedChange = null,
                        colors = dearbySwitchColors(),
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
            draft.to?.let { end ->
                DearbyGroupDivider()
                PeriodRow(stringResource(R.string.project_period_to), end) { onPick(PICKING_TO) }
            }
        }
        val problem = when {
            draft.isFuture -> R.string.past_record_future
            draft.isBackwards -> R.string.project_period_backwards
            else -> null
        }
        if (problem != null) {
            Text(
                stringResource(problem),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

// 연 · 월 줄: 누르면 고르기 대화상자. 화면 읽기는 "시작, 2025년 3월, 버튼"으로 읽는다
@Composable
private fun PeriodRow(title: String, value: YearMonth, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        modifier = Modifier.clickable(
            onClickLabel = stringResource(R.string.project_period_pick),
            role = Role.Button,
            onClick = onClick,
        ),
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    value.label,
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
