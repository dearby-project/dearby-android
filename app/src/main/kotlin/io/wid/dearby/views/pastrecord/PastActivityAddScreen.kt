package io.wid.dearby.views.pastrecord

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityApi
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.myactivity.PersonalRecord
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.pastrecord.PastRecordApi
import io.wid.dearby.entities.pastrecord.PastRecordLabels
import io.wid.dearby.entities.pastrecord.PastRequest
import io.wid.dearby.features.pastrecord.PastRecordSheet
import io.wid.dearby.shared.ui.DearbyAddRow
import io.wid.dearby.shared.ui.DearbyChoice
import io.wid.dearby.shared.ui.DearbyChoiceSheet
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySoftButton
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.widgets.activitylist.ActivityRow
import io.wid.dearby.widgets.activitylist.ActivityRowPlaceholder
import io.wid.dearby.widgets.activitylist.ActivityRowStyle
import io.wid.dearby.widgets.loadstate.LoadFailureRow

// 결과 줄의 "참여했어요" 자리는 글 열에 맞춘다: 왼쪽 열(썸네일 64) + 간격 12
private val ActionStart = DearbySpacing.gutter + 76.dp

// 시트: 새로 적기(검색어를 이름으로 미리 채운다) 또는 내가 적은 요청 고치기
private sealed interface Sheet {
    data class Create(val name: String) : Sheet

    data class Edit(val record: PersonalRecord) : Sheet
}

/**
 * 지난 활동 추가(계약 05 "지난 활동 추가", 내 활동 · 내 프로필 활동 기록에서 들어온다): ① 활동 · 기수 이름으로 찾기(끝난 활동 · 지난 기수 포함)
 * → 줄마다 `참여했어요`(수료 여부를 묻고 본인 기록으로 담는다, 호스트가 연 활동이면 `확인 기다리는 중`) ② 없으면 `목록에 없는 활동 추가`(폼 시트,
 * 적자마자 내 활동 기록에 본인이 기록함으로 들어간다) ③ 내가 적은 요청의 상태(운영자 확인 기다리는 중 · 활동에 이어짐 · 반려와 까닭).
 * 줄은 활동 목록의 지난 활동 행이고 누르면 활동 상세로 간다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PastActivityAddScreen(
    activities: ActivityApi,
    myActivities: MyActivityApi,
    past: PastRecordApi,
    organizations: OrganizationApi,
    onOpenActivity: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = viewModel { PastActivityAddViewModel(activities, myActivities, past) }
    val state by model.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val focus = LocalFocusManager.current
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<PersonalRecord?>(null) }
    var choosing by remember { mutableStateOf<ActivitySummary?>(null) }

    val messages = PastNotice.entries.associateWith { noticeRes(it) }.mapValues {
        stringResource(it.value)
    }
    LaunchedEffect(state.notice) {
        val notice = state.notice ?: return@LaunchedEffect
        snackbar.currentSnackbarData?.dismiss()
        snackbar.showSnackbar(messages.getValue(notice))
        model.noticeShown()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.past_add_title)) },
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
        snackbarHost = { DearbySnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item(key = "search") {
                SearchField(
                    query = state.query,
                    onQueryChange = model::onQueryChange,
                    onDone = { focus.clearFocus() },
                    modifier = Modifier.padding(
                        horizontal = DearbySpacing.gutter,
                        vertical = 8.dp,
                    ),
                )
            }
            searchItems(
                state = state,
                onOpenActivity = onOpenActivity,
                onAttend = { activity ->
                    // 행사(이벤트)에는 수료를 남기지 않으므로 묻지 않고 바로 담는다
                    if (activity.program.mode == "EVENT") {
                        model.attend(activity.id, completed = false)
                    } else {
                        choosing = activity
                    }
                },
                onWithdraw = model::withdraw,
                onRetry = model::retrySearch,
            )
            item(key = "missing") {
                MissingGroup(onAdd = {
                    focus.clearFocus()
                    sheet = state.query.trim()
                })
            }
            requestsItems(
                phase = state.requests,
                onOpenActivity = onOpenActivity,
                onEdit = { editing = it.toRecord() },
                onRetry = model::refreshRequests,
            )
        }
    }

    choosing?.let { activity ->
        DearbyChoiceSheet(
            title = stringResource(R.string.past_completion_title),
            description = activity.name,
            choices = listOf(
                DearbyChoice(true, stringResource(R.string.past_completed)),
                DearbyChoice(false, stringResource(R.string.past_not_completed)),
            ),
            selected = null,
            onSelect = { completed ->
                choosing = null
                model.attend(activity.id, completed)
            },
            onDismiss = { choosing = null },
        )
    }
    sheet?.let { name ->
        PastRecordSheet(
            original = null,
            api = past,
            organizations = organizations,
            onChanged = model::refreshRequests,
            onDismiss = { sheet = null },
            initialName = name,
        )
    }
    editing?.let { record ->
        PastRecordSheet(
            original = record,
            api = past,
            organizations = organizations,
            onChanged = model::refreshRequests,
            onDismiss = { editing = null },
        )
    }
}

private fun noticeRes(notice: PastNotice): Int = when (notice) {
    PastNotice.UseApplication -> R.string.past_attend_use_application
    PastNotice.Exists -> R.string.past_attend_exists
    PastNotice.Rejected -> R.string.past_attend_rejected
    PastNotice.NotProgram -> R.string.past_attend_not_program
    PastNotice.Network -> R.string.past_attend_network
    PastNotice.Failed -> R.string.past_attend_failed
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DearbyTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.past_search_hint)) },
        leadingIcon = {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.discover_search_clear),
                    )
                }
            }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onDone() }),
    )
}

private fun androidx.compose.foundation.lazy.LazyListScope.searchItems(
    state: PastActivityAddState,
    onOpenActivity: (String) -> Unit,
    onAttend: (ActivitySummary) -> Unit,
    onWithdraw: (String) -> Unit,
    onRetry: () -> Unit,
) {
    when (val search = state.search) {
        SearchPhase.Idle -> item(key = "intro") {
            Text(
                stringResource(R.string.past_add_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = DearbySpacing.gutter, vertical = 8.dp),
            )
        }

        SearchPhase.Loading -> items(PLACEHOLDERS, key = { "loading:$it" }) {
            ActivityRowPlaceholder(announcesLoading = it == 0)
        }

        is SearchPhase.Failed -> item(key = "failed") {
            LoadFailureRow(search.error, R.string.past_search_failed, onRetry)
        }

        is SearchPhase.Loaded ->
            if (search.items.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.past_search_empty, state.query.trim()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            horizontal = DearbySpacing.gutter,
                            vertical = 8.dp,
                        ),
                    )
                }
            } else {
                items(search.items, key = { "r:${it.id}" }) { activity ->
                    Column {
                        ActivityRow(
                            activity,
                            onClick = { onOpenActivity(activity.id) },
                            style = ActivityRowStyle.Past,
                        )
                        AttendanceAction(
                            attendance = state.attendance[activity.id],
                            onAttend = { onAttend(activity) },
                            onWithdraw = { onWithdraw(activity.id) },
                            modifier = Modifier.padding(
                                start = ActionStart,
                                end = DearbySpacing.gutter,
                                bottom = 8.dp,
                            ),
                        )
                    }
                }
            }
    }
}

private val PLACEHOLDERS = listOf(0, 1, 2)

// 줄 아래의 "참여했어요" 자리: 아직이면 민트 단추, 보내는 중이면 진행, 남긴 뒤에는 결과와 거두기
@Composable
private fun AttendanceAction(
    attendance: Attendance?,
    onAttend: () -> Unit,
    onWithdraw: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (attendance) {
        null -> DearbySoftButton(onClick = onAttend, modifier = modifier) {
            Text(stringResource(R.string.past_attended))
        }

        Attendance.Busy -> Row(
            modifier.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        }

        is Attendance.Recorded -> ResultLine(
            text = stringResource(
                if (attendance.completed) {
                    R.string.past_recorded_completed
                } else {
                    R.string.past_recorded
                },
            ),
            note = null,
            action = if (attendance.collected) stringResource(R.string.past_withdraw) else null,
            onAction = onWithdraw,
            modifier = modifier,
        )

        is Attendance.Confirming -> ResultLine(
            text = stringResource(
                if (attendance.rejected) {
                    R.string.past_confirm_rejected
                } else {
                    R.string.past_confirming
                },
            ),
            note = if (attendance.rejected) null else stringResource(R.string.past_confirming_note),
            action = stringResource(R.string.past_cancel_request),
            onAction = onWithdraw,
            modifier = modifier,
        )
    }
}

@Composable
private fun ResultLine(
    text: String,
    note: String?,
    action: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Filled.Check,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            if (note != null) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (action != null) {
            TextButton(onClick = onAction) {
                Text(action, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// 아래 "목록에 없는 활동 추가": 찾는 활동이 없을 때 쓰는 줄. 누르면 폼 시트(검색어가 이름으로 들어간다)
@Composable
private fun MissingGroup(onAdd: () -> Unit) {
    Column(
        Modifier.padding(horizontal = DearbySpacing.gutter).padding(top = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            stringResource(R.string.past_missing_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.past_missing_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DearbyGroup(Modifier.padding(top = 6.dp)) {
            DearbyAddRow(
                title = stringResource(R.string.past_missing_title),
                enabled = true,
                onClick = onAdd,
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.requestsItems(
    phase: RequestsPhase,
    onOpenActivity: (String) -> Unit,
    onEdit: (PastRequest) -> Unit,
    onRetry: () -> Unit,
) {
    when (phase) {
        RequestsPhase.Loading -> Unit

        is RequestsPhase.Failed -> item(key = "requests-failed") {
            LoadFailureRow(phase.error, R.string.past_requests_failed, onRetry)
        }

        is RequestsPhase.Loaded -> if (phase.items.isNotEmpty()) {
            item(key = "requests-title") {
                Text(
                    stringResource(R.string.past_requests_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(
                        start = DearbySpacing.gutter,
                        end = DearbySpacing.gutter,
                        top = 28.dp,
                        bottom = 8.dp,
                    ).semantics { heading() },
                )
            }
            item(key = "requests") {
                DearbyGroup(Modifier.padding(horizontal = DearbySpacing.gutter)) {
                    phase.items.forEachIndexed { index, request ->
                        if (index > 0) DearbyGroupDivider()
                        RequestRow(
                            request,
                            onClick = {
                                if (request.editable) {
                                    onEdit(request)
                                } else {
                                    request.activityId?.let(onOpenActivity)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

// 요청 한 줄: 이름, 조직 · 종류 · 기간, 상태(운영자 확인 기다리는 중 · 활동에 이어졌어요 · 반려됐어요 + 까닭). 이어진 요청은 그 활동으로, 아니면 고치기 시트
@Composable
private fun RequestRow(request: PastRequest, onClick: () -> Unit) {
    val status = when (request.status) {
        PastRequest.LINKED -> request.activity?.let {
            stringResource(R.string.past_request_linked_to, it.name)
        } ?: stringResource(R.string.past_request_linked)

        PastRequest.REJECTED -> request.reason?.takeIf(String::isNotBlank)?.let {
            stringResource(R.string.past_request_rejected_reason, it)
        } ?: stringResource(R.string.past_request_rejected)

        else -> stringResource(R.string.past_request_pending)
    }
    val clickable = request.editable || request.activityId != null
    ListItem(
        headlineContent = { Text(request.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        modifier = if (clickable) {
            Modifier.clickable(role = Role.Button, onClick = onClick)
        } else {
            Modifier
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    PastRecordLabels.summary(
                        request.organizationLabel,
                        request.kind,
                        request.from,
                        request.to,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    status,
                    color = if (request.status == PastRequest.REJECTED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

private fun PastRequest.toRecord() = PersonalRecord(
    id = id,
    name = name,
    organization = organization,
    organizationName = organizationName,
    kind = kind,
    from = from,
    to = to,
    url = url,
    completed = completed,
    requestStatus = status,
    reason = reason,
)
