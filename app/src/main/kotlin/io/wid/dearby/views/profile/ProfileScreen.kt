package io.wid.dearby.views.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityFeedState
import io.wid.dearby.entities.activity.ui.message
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.myactivity.MyActivityItem
import io.wid.dearby.entities.myactivity.PersonalActivity
import io.wid.dearby.entities.myactivity.PersonalRecord
import io.wid.dearby.entities.myactivity.ProfileActivitiesState
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.pastrecord.PastRecordApi
import io.wid.dearby.entities.profile.MyProfileState
import io.wid.dearby.entities.profile.ui.ProfileSummary
import io.wid.dearby.entities.project.MyProjectsState
import io.wid.dearby.entities.project.ui.ProjectRow
import io.wid.dearby.features.pastrecord.PastRecordSheet
import io.wid.dearby.shared.ui.DearbyAddRow
import io.wid.dearby.shared.ui.DearbyButton
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySegmented
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTabRootScaffold
import io.wid.dearby.shared.ui.LocalTabBarInset
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.MyActivityRow
import io.wid.dearby.widgets.activitylist.PersonalActivityRow
import io.wid.dearby.widgets.notificationbell.NotificationBell
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * 내 프로필 탭(시안 ㉗-a): 앱 막대 아래 프로필 머리, 그 아래 분할 전환(활동 | 프로젝트). 활동은 참여 중 → 지난 활동 두 섹션이고
 * 행은 홈의 내 활동 행을 쓴다. 팔로우 전환은 서버(fixabley/dearby-server#107)가 없어 두지 않는다.
 * 로그아웃 상태면 로그인(쓸 수 있는 제공자가 있을 때), 프로필이 없으면 프로필 만들기, 불러오지 못했으면 다시 시도를 보인다.
 * 로그인했으면 앱 막대 오른쪽 톱니로 설정을 연다(프로필이 없어도 열린다). 프로필이 있으면 그 왼쪽 연필이 프로필 수정을 연다.
 * 로그아웃은 설정 안에 있다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    signedIn: Boolean,
    canSignIn: Boolean,
    profile: MyProfileState,
    projects: MyProjectsState,
    activities: ProfileActivitiesState,
    pastRecords: PastRecordApi,
    organizations: OrganizationApi,
    onAddPast: () -> Unit,
    onSignIn: () -> Unit,
    onCreateProfile: () -> Unit,
    onRetry: () -> Unit,
    onRetryProjects: () -> Unit,
    onRetryActivities: () -> Unit,
    onOpenActivity: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenMyCards: () -> Unit,
    onOpenBookmarked: () -> Unit,
    modifier: Modifier = Modifier,
    unreadCount: Int = 0,
    onOpenNotifications: (() -> Unit)? = null,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val now = rememberNow()
    var tab by rememberSaveable { mutableStateOf(ProfileTab.Activities) }
    var editingPast by remember { mutableStateOf<PersonalRecord?>(null) }
    val showMessage: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }
    DearbyTabRootScaffold(
        title = stringResource(R.string.tab_profile),
        modifier = modifier,
        // 떠 있는 유리 알약(시안 ㉗-a): 프로필이 있을 때만 수정, 설정, 알림. 설정은 늘 같은 자리다
        actions = if (signedIn) {
            {
                if (profile is MyProfileState.Loaded) {
                    IconButton(onClick = onEditProfile) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.profile_edit_open),
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.settings_open),
                    )
                }
                if (onOpenNotifications != null) {
                    NotificationBell(unreadCount, onOpenNotifications)
                }
            }
        } else {
            null
        },
        snackbarHost = { DearbySnackbarHost(snackbar) },
    ) { padding ->
        // 개인 기록(목록에 없는 지난 활동)을 누르면 고치기 시트. 끝나면 활동 섹션을 다시 받는다
        editingPast?.let { record ->
            PastRecordSheet(
                original = record,
                api = pastRecords,
                organizations = organizations,
                onChanged = onRetryActivities,
                onDismiss = { editingPast = null },
            )
        }
        if (signedIn && profile == MyProfileState.Missing) {
            DearbyEmptyState(
                icon = Icons.Outlined.AccountCircle,
                title = stringResource(R.string.profile_none),
                modifier = Modifier.fillMaxSize().padding(padding),
                actionLabel = stringResource(R.string.create_profile),
                onAction = onCreateProfile,
            )
            return@DearbyTabRootScaffold
        }
        if (signedIn && profile == MyProfileState.Failed) {
            DearbyEmptyState(
                icon = Icons.Outlined.AccountCircle,
                title = stringResource(R.string.profile_load_failed),
                modifier = Modifier.fillMaxSize().padding(padding),
                actionLabel = stringResource(R.string.retry),
                onAction = onRetry,
            )
            return@DearbyTabRootScaffold
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = DearbySpacing.gutter,
                top = padding.calculateTopPadding() + 8.dp,
                end = DearbySpacing.gutter,
                bottom = 24.dp + LocalTabBarInset.current,
            ),
        ) {
            if (!signedIn) {
                // 쓸 수 있는 제공자가 없으면(설정 값 없음 · 서버가 모두 꺼 둠) 버튼만 빈 시트를 열지 않게 숨긴다
                if (canSignIn) item { PrimaryButton(stringResource(R.string.sign_in), onSignIn) }
            } else {
                when (profile) {
                    MyProfileState.Loading -> item { Loading() }

                    is MyProfileState.Loaded -> {
                        item {
                            ProfileSummary(
                                profile.profile,
                                showMessage = showMessage,
                                joinedAt = profile.profile.joinedAt,
                            )
                        }
                        item(key = "my-cards") { MyCardsRow(onOpenMyCards, onOpenBookmarked) }
                        item(key = "tabs") { ProfileTabs(tab, onSelect = { tab = it }) }
                        when (tab) {
                            ProfileTab.Activities ->
                                activitiesSection(
                                    activities,
                                    now,
                                    onRetryActivities,
                                    onOpenActivity,
                                    onAddPast,
                                    onEditPast = { editingPast = it },
                                )

                            ProfileTab.Projects ->
                                projectsSection(projects, onRetryProjects, onOpenProject)
                        }
                    }

                    // 전체 화면 상태는 목록 밖에서 그린다(목록 여백에 밀려 스크롤되지 않게)
                    MyProfileState.Missing, MyProfileState.Failed -> Unit
                }
            }
            // 아래 막대가 숨은 만큼은 안전 영역을 챙긴다. 바깥 NavHost가 소비한 만큼은 빠져(막대가 보이면 0,
            // 완전히 숨으면 내비게이션 막대 높이 전체) 두 번 더해지지 않는다(홈과 같다)
            item(key = "bottom-inset") {
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
}

private enum class ProfileTab(val label: Int) {
    Activities(R.string.profile_tab_activities),
    Projects(R.string.projects_title),
}

// "내 명함" 줄(계약 "내 명함은 QR 탭 오른쪽 위와 내 프로필에서 들어갑니다"): 내 명함 관리를 연다
@Composable
private fun MyCardsRow(onClick: () -> Unit, onOpenBookmarked: () -> Unit) {
    DearbyGroup(Modifier.padding(top = 20.dp)) {
        // 찜한 활동(계약 "팔로우"): 대기열 · 활동 상세에서 북마크로 찜한 활동을 다시 보는 곳
        ListItem(
            headlineContent = { Text(stringResource(R.string.bookmarked_title)) },
            modifier = Modifier.clickable(role = Role.Button, onClick = onOpenBookmarked),
            leadingContent = {
                Icon(
                    Icons.Outlined.BookmarkBorder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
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
        DearbyGroupDivider()
        ListItem(
            headlineContent = { Text(stringResource(R.string.cards_manage)) },
            modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
            leadingContent = {
                Icon(
                    Icons.Outlined.Style,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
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
}

// 분할 전환(시안 ㉗-a, 웹 ToggleGroup 모양). 선택은 화면을 떠났다 와도 남는다
@Composable
private fun ProfileTabs(selected: ProfileTab, onSelect: (ProfileTab) -> Unit) {
    DearbySegmented(
        options = ProfileTab.entries,
        selected = selected,
        onSelect = onSelect,
        label = { stringResource(it.label) },
        modifier = Modifier.padding(top = 24.dp),
    )
}

// 활동 탭: 참여 중(다음 일정이 가까운 순) → 지난 활동(끝난 날이 최근인 순), 서버 순서 그대로. 비어 있는 섹션은 제목도 숨기고
// 둘 다 비면 한 줄만 둔다. 행은 홈의 내 활동 행이고 이 목록이 이미 좌우 여백을 가지므로 행의 여백은 0이다
private fun LazyListScope.activitiesSection(
    state: ProfileActivitiesState,
    now: State<Instant>,
    onRetry: () -> Unit,
    onOpenActivity: (String) -> Unit,
    onAddPast: () -> Unit,
    onEditPast: (PersonalRecord) -> Unit,
) {
    when (state.phase) {
        ActivityFeedState.Phase.Loaded -> {
            val (participating, past) = state.activities
            if (participating.isEmpty() && past.isEmpty()) {
                item(key = "activities-empty") {
                    Text(
                        stringResource(R.string.profile_activities_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
            sectionRows(
                "p",
                R.string.profile_section_participating,
                participating,
                now,
                onOpenActivity,
                onEditPast,
            )
            sectionRows("x", R.string.profile_section_past, past, now, onOpenActivity, onEditPast)
            // 지난 활동 추가: 이 앱을 쓰기 전에 참여한 활동도 기록에 넣는다
            item(key = "past-add") {
                DearbyGroup(Modifier.padding(top = 24.dp)) {
                    DearbyAddRow(
                        title = stringResource(R.string.past_add_open),
                        enabled = true,
                        onClick = onAddPast,
                    )
                }
            }
        }

        ActivityFeedState.Phase.Failed -> item(key = "activities-failed") {
            Message(state.failure?.message().orEmpty(), stringResource(R.string.retry), onRetry)
        }

        ActivityFeedState.Phase.Idle, ActivityFeedState.Phase.Loading ->
            item(key = "activities-loading") { Loading() }
    }
}

private fun LazyListScope.sectionRows(
    keyPrefix: String,
    title: Int,
    items: List<MyActivityItem>,
    now: State<Instant>,
    onOpenActivity: (String) -> Unit,
    onEditPast: (PersonalRecord) -> Unit,
) {
    if (items.isEmpty()) return
    item(key = "$keyPrefix-title") {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 24.dp, bottom = 2.dp).semantics { heading() },
        )
    }
    itemsIndexed(items, key = { _, item -> "$keyPrefix:${item.rowKey}" }) { index, item ->
        if (index > 0) {
            HorizontalDivider(
                Modifier.padding(start = 76.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
        when (item) {
            is MyActivity -> MyActivityRow(
                item,
                now,
                onClick = { onOpenActivity(item.activityId) },
                horizontalPadding = 0.dp,
            )

            is PersonalActivity -> PersonalActivityRow(
                item,
                onClick = { onEditPast(item.personal) },
                horizontalPadding = 0.dp,
            )
        }
    }
}

// 프로젝트 탭: 목록(만든 순서, 줄을 누르면 상세). 프로필 머리가 먼저 보이고 목록은 따로 불러오기 · 비어 있음 · 실패를 보인다
private fun LazyListScope.projectsSection(
    projects: MyProjectsState,
    onRetry: () -> Unit,
    onOpenProject: (String) -> Unit,
) {
    when (projects) {
        MyProjectsState.Loading -> item { Loading() }

        is MyProjectsState.Loaded ->
            if (projects.projects.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.projects_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            } else {
                itemsIndexed(projects.projects, key = { _, project ->
                    project.id
                }) { index, project ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    ProjectRow(
                        project,
                        clickLabel = stringResource(R.string.project_open_detail),
                        onClick = { onOpenProject(project.id) },
                    )
                }
            }

        MyProjectsState.Failed -> item {
            Message(
                stringResource(R.string.projects_load_failed),
                stringResource(R.string.retry),
                onRetry,
            )
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

// 말 한 줄과 그 다음 행동 하나(프로젝트 목록 실패 줄)
@Composable
private fun Message(text: String, action: String, onAction: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
        PrimaryButton(action, onAction)
    }
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit) {
    DearbyButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(label)
    }
}
