package io.wid.dearby.views.myactivity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ui.message
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityApi
import io.wid.dearby.entities.myactivity.MyActivityDay
import io.wid.dearby.entities.myactivity.MyActivityLabels
import io.wid.dearby.entities.myactivity.PersonalActivity
import io.wid.dearby.entities.myactivity.PersonalRecord
import io.wid.dearby.entities.myactivity.StageQuestion
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.pastrecord.PastRecordApi
import io.wid.dearby.features.pastrecord.PastRecordSheet
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.OnTealFill
import io.wid.dearby.shared.ui.TealFill
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.ActivityDayHeader
import io.wid.dearby.widgets.activitylist.MyActivityRow
import io.wid.dearby.widgets.activitylist.PersonalActivityRow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * 내 활동: 참여 이력(시안 ⑧-0, 홈의 `내 활동 ›`). 담은 활동 전부를 날짜별로 스크롤하는 목록이다: 과거가 위, 오늘 근처가
 * 처음 보이는 위치, 미래가 아래. 맨 위 고정 헤더는 보이는 맨 위 날짜이고 스크롤에 따라 바뀌며, 누르면 날짜 고르기(⑧-0b)가
 * 열려 고른 날짜(없으면 그다음 활동)로 스크롤한다. 지도 버튼은 지도 SDK 키가 생기면, 캘린더 연동 버튼과 `내 활동 | 팔로우`
 * 전환은 서버가 생기면 더한다. 불러오기는 [MyActivityHistoryViewModel]이 맡고 이 진입 Composable만 닿는다
 */
@Composable
fun MyActivityHistoryScreen(
    api: MyActivityApi,
    pastRecords: PastRecordApi,
    organizations: OrganizationApi,
    onAddPast: () -> Unit,
    onOpenActivity: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = viewModel { MyActivityHistoryViewModel(api) }
    val state by model.uiState.collectAsState()
    var editing by remember { mutableStateOf<PersonalRecord?>(null) }
    // 화면이 다시 보일 때마다(상세에서 돌아올 때 포함) 다시 받는다
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) model.refresh()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    MyActivityHistoryContent(
        state = state,
        now = rememberNow(),
        onRetry = model::refresh,
        onOpenActivity = onOpenActivity,
        onOpenCalendar = onOpenCalendar,
        onAnswer = model::answer,
        onAddPast = onAddPast,
        onEditPast = { editing = it },
        onBack = onBack,
        modifier = modifier,
    )
    // 개인 기록(목록에 없는 지난 활동)을 누르면 고치기 시트. 저장 · 지우기가 끝나면 이력을 다시 받는다
    editing?.let { record ->
        PastRecordSheet(
            original = record,
            api = pastRecords,
            organizations = organizations,
            onChanged = model::refresh,
            onDismiss = { editing = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MyActivityHistoryContent(
    state: MyActivityHistoryUiState,
    now: State<Instant>,
    onRetry: () -> Unit,
    onOpenActivity: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onAnswer: (StageQuestion, Boolean) -> Unit,
    onAddPast: () -> Unit,
    onEditPast: (PersonalRecord) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { DearbyScreenTitle(stringResource(R.string.my_activity_history_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    // 지난 활동 추가(계약 05): 이 앱을 쓰기 전에 참여한 활동을 기록에 넣는 곳
                    TextButton(onClick = onAddPast) {
                        Text(stringResource(R.string.past_add_open))
                    }
                },
            )
        },
    ) { padding ->
        val content = Modifier.fillMaxSize().padding(padding)
        // 떠 있는 "캘린더 구독" 알약의 높이(글자를 키우면 커진다): 목록 끝에 이만큼 비워 마지막 행이 가려지지 않게 한다
        val density = LocalDensity.current
        var pillHeight by remember { mutableStateOf(0.dp) }
        Box(Modifier.fillMaxSize()) {
            when (state) {
                MyActivityHistoryUiState.Loading ->
                    Box(content, Alignment.Center) { CircularProgressIndicator() }

                is MyActivityHistoryUiState.Failed -> DearbyEmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = state.failure.message(),
                    modifier = content,
                    actionLabel = stringResource(R.string.retry),
                    onAction = onRetry,
                )

                is MyActivityHistoryUiState.Loaded ->
                    if (state.days.isEmpty()) {
                        DearbyEmptyState(
                            icon = Icons.AutoMirrored.Outlined.EventNote,
                            title = stringResource(R.string.my_activity_history_empty),
                            modifier = content,
                            actionLabel = stringResource(R.string.past_add_open),
                            onAction = onAddPast,
                        )
                    } else {
                        val today by remember { derivedStateOf { seoulToday(now.value) } }
                        HistoryList(
                            state.days,
                            today,
                            now,
                            onOpenActivity,
                            onAnswer,
                            onEditPast,
                            content,
                            endSpace = pillHeight + PillMargin * 2,
                        )
                    }
            }
            // 캘린더 구독(이미 있는 화면으로 가는 단추, 시안 ⑧-0의 `캘린더 연동` 알약): 목록 위 오른쪽 아래에 뜬다
            CalendarPill(
                onOpenCalendar,
                Modifier.align(Alignment.BottomEnd).padding(
                    end = DearbySpacing.gutter,
                    bottom =
                    PillMargin + WindowInsets.navigationBars.asPaddingValues()
                        .calculateBottomPadding(),
                ).onSizeChanged { pillHeight = with(density) { it.height.toDp() } },
            )
        }
    }
}

// 알약과 화면 아래 · 목록 사이의 간격
private val PillMargin = 16.dp

@Composable
private fun CalendarPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    DearbyButton(onClick = onClick, modifier = modifier) {
        Icon(
            Icons.Outlined.CalendarMonth,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.activity_calendar_subscribe))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryList(
    days: List<MyActivityDay>,
    today: LocalDate,
    now: State<Instant>,
    onOpenActivity: (String) -> Unit,
    onAnswer: (StageQuestion, Boolean) -> Unit,
    onEditPast: (PersonalRecord) -> Unit,
    modifier: Modifier = Modifier,
    endSpace: Dp = 0.dp,
) {
    val positions = remember(days) { HistoryPositions(days) }
    // 처음에는 오늘(없으면 그다음 활동) 근처가 맨 위에 온다
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = remember { positions.indexFor(today) },
    )
    val topDate by remember(positions) {
        derivedStateOf { positions.dateAt(listState.firstVisibleItemIndex) }
    }
    var picking by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(modifier) {
        DateHeader(topDate, onClick = { picking = true })
        LazyColumn(Modifier.fillMaxSize(), state = listState) {
            days.forEach { day ->
                item(key = "d:${day.date}") {
                    val countdown = MyActivityLabels.dayCountdown(day.date, today)
                    ActivityDayHeader(
                        day.date,
                        today,
                        trailing = countdown?.first,
                        trailingSpoken = countdown?.second,
                    )
                }
                day.items.forEachIndexed { index, item ->
                    item(key = "a:${item.rowKey}") {
                        if (index > 0) {
                            HorizontalDivider(
                                Modifier.padding(start = DearbySpacing.gutter + 76.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                        when (item) {
                            is MyActivity -> MyActivityRow(
                                item,
                                now,
                                onClick = { onOpenActivity(item.activityId) },
                                onAnswer = onAnswer,
                            )

                            is PersonalActivity ->
                                PersonalActivityRow(item, onClick = { onEditPast(item.personal) })
                        }
                    }
                }
            }
            item(key = "bottom-inset") {
                // 떠 있는 알약이 마지막 행을 가리지 않게 알약 높이만큼 더 비운다
                Spacer(Modifier.height(endSpace))
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }

    if (picking) {
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = topDate.atStartOfDay(
                ZoneOffset.UTC,
            ).toInstant().toEpochMilli(),
        )
        // 고른 날은 두 모드 모두 청록 채움에 흰 글자(Material 3 기본은 다크에서 밝은 청록 면이다)
        val pickerColors = DatePickerDefaults.colors(
            selectedDayContainerColor = TealFill,
            selectedDayContentColor = OnTealFill,
            selectedYearContainerColor = TealFill,
            selectedYearContentColor = OnTealFill,
            // 오늘 날짜는 두 모드 모두 대비 4.5:1 이상인 청록 글자와 테두리
            todayContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            todayDateBorderColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            modifier = dearbyDialogOutline(),
            confirmButton = {
                TextButton(
                    onClick = {
                        picking = false
                        picker.selectedDateMillis?.let { millis ->
                            // 피커는 고른 날짜의 UTC 자정을 준다
                            val picked = Instant.ofEpochMilli(
                                millis,
                            ).atZone(ZoneOffset.UTC).toLocalDate()
                            scope.launch {
                                listState.animateScrollToItem(positions.indexFor(picked))
                            }
                        }
                    },
                ) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) }
            },
            colors = pickerColors,
        ) { DatePicker(state = picker, colors = pickerColors) }
    }
}

// 고정 헤더(시안 ⑧-0): 보이는 맨 위 날짜 22/700 + 작은 아래 꺾쇠. 줄 전체가 날짜 고르기 버튼이다
@Composable
private fun DateHeader(date: LocalDate, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.my_activity_pick_date),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = DearbySpacing.gutter, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            MyActivityLabels.historyDate(date),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 날짜 머리글과 행을 한 줄로 편 목록의 위치표: 위치마다 날짜([dateAt]), 날짜로 위치 찾기([indexFor]).
 * 날짜를 고르면 그 날짜의 머리글로, 그 날짜에 활동이 없으면 그다음 날짜(마지막 날짜보다 뒤면 마지막)로 간다
 */
private class HistoryPositions(private val days: List<MyActivityDay>) {
    private val dates = days.flatMap { day -> List(1 + day.items.size) { day.date } }
    private val headerAt = days.runningFold(0) { at, day -> at + 1 + day.items.size }

    fun dateAt(index: Int): LocalDate = dates[index.coerceIn(dates.indices)]

    fun indexFor(date: LocalDate): Int {
        val day = days.indexOfFirst { it.date >= date }
        return headerAt[if (day >= 0) day else days.lastIndex]
    }
}
