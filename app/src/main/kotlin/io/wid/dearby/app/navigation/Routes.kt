package io.wid.dearby.app.navigation

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import io.wid.dearby.widgets.tabbar.DearbyTab
import kotlinx.serialization.Serializable

// 탭 루트 목적지(타입 안전 라우트). 탭 안쪽 화면은 화면을 만드는 이슈가 이 옆에 더한다
@Serializable
data object HomeRoute

@Serializable
data object DiscoverRoute

/** QR 탭: 내 QR | 찍기, 오른쪽 위 내 명함 */
@Serializable
data object QrRoute

/** 연락처 탭: 받은 명함 목록(받은 명함 상세는 이 탭 위에 열린다) */
@Serializable
data object ContactsRoute

@Serializable
data object ProfileRoute

/** 다른 사람 프로필(교환 전). 탭 루트가 아니라 탭 막대가 숨는다. [handle]은 믿을 수 없는 입력이라 요청 전에 형식을 확인한다 */
@Serializable
data class UserProfileRoute(val handle: String)

/** 설정(내 프로필 탭 우상단 톱니)과 그 안쪽 화면. 탭 루트가 아니라 탭 막대가 숨는다 */
@Serializable
data object SettingsRoute

@Serializable
data object AccountSettingsRoute

@Serializable
data object PermissionsRoute

@Serializable
data object ThemeModeRoute

/** 프로필 수정(내 프로필 탭 우상단 연필 · 설정 맨 위 카드). 탭 루트가 아니라 탭 막대가 숨는다 */
@Serializable
data object ProfileEditRoute

/** 직업(프로필 수정의 `직업` 줄): 지금 상태 · 현직업 · 희망 직무 · 공개. 탭 막대가 숨고 세션이 끝나면 닫힌다 */
@Serializable
data object JobRoute

/** 프로젝트 상세(내 프로필 탭의 프로젝트 줄). 탭 막대가 숨고 세션이 끝나면 닫힌다. [projectId]는 내 프로젝트 목록에서 찾는다 */
@Serializable
data class ProjectDetailRoute(val projectId: String)

/** 맞춤 대기열(홈 맨 위 카드). 전체 화면이라 탭 막대가 숨는다 */
@Serializable
data object MatchQueueRoute

/** 활동 상세(홈 목록의 행). 탭 막대가 숨는다. [activityId]는 믿을 수 없는 입력이라 UUID 모양이 아니면 요청 없이 "찾을 수 없는 활동"이다 */
@Serializable
data class ActivityDetailRoute(val activityId: String, val assignmentId: String? = null)

/**
 * 프로그램 화면(활동 상세의 주최 줄 · 조직 화면의 프로그램 행). 탭 막대가 숨는다.
 * [programId]는 믿을 수 없는 입력이라 UUID 모양이 아니면 요청 없이 "찾을 수 없는 프로그램"이다
 */
@Serializable
data class ProgramRoute(val programId: String)

/**
 * 조직 화면(프로그램 화면의 조직 줄 · 조직 화면의 경로 줄과 하위 조직 행). 탭 막대가 숨는다.
 * [organizationId]는 믿을 수 없는 입력이라 UUID 모양이 아니면 요청 없이 "찾을 수 없는 조직"이다
 */
@Serializable
data class OrganizationRoute(val organizationId: String)

/** 지원할 수 있는 활동의 전체 목록(홈의 `모두 보기`). 탭 막대가 숨는다 */
@Serializable
data object OpenActivitiesRoute

/**
 * "지역으로 찾기"의 활동 목록(발견의 지역 칩 · 조직 화면의 주변 활동 "모두 보기"). 탭 막대가 숨는다.
 * [kind]는 처음 고르는 조건: `nearby`(내 주변) · `online` · `region`([region]에 시 · 도) · `organization`([organizationId]의 주변)
 */
@Serializable
data class RegionActivitiesRoute(
    val kind: String,
    val region: String? = null,
    val organizationId: String? = null,
)

/** 찜한 활동(내 프로필). 탭 막대가 숨고 세션이 끝나면 닫힌다 */
@Serializable
data object BookmarkedActivitiesRoute

/** 내 활동 참여 이력(홈의 `내 활동 ›`). 탭 막대가 숨고 세션이 끝나면 닫힌다 */
@Serializable
data object MyActivityHistoryRoute

/** 지난 활동 추가(참여 이력 · 내 프로필 활동 기록, 반려 알림). 탭 막대가 숨고 세션이 끝나면 닫힌다 */
@Serializable
data object PastActivityAddRoute

/**
 * 받은 명함 상세(명함 탭의 받은 명함 줄 · 찍어서 받은 직후). 탭 막대가 숨고 세션이 끝나면 닫힌다. [id]는 건넨 기록의 id이고
 * [justReceived]면 "○○님의 명함을 받았어요"를 한 번 알린다
 */
@Serializable
data class ReceivedCardRoute(val id: String, val justReceived: Boolean = false)

/** 내 명함 관리(QR 탭 우상단 · 내 프로필의 내 명함 줄 · 건넬 명함 고르기 시트). 탭 막대가 숨고 세션이 끝나면 닫힌다 */
@Serializable
data object MyCardsRoute

/** 명함 하나 만들기 · 고치기. [cardId]가 null이면 새 명함이다 */
@Serializable
data class CardEditRoute(val cardId: String? = null)

/** 알림 목록(홈 머리의 종). 탭 막대가 숨고 세션이 끝나면 닫힌다 */
@Serializable
data object NotificationsRoute

/** 알림 설정(설정 › 환경설정 › 알림) */
@Serializable
data object NotificationSettingsRoute

/**
 * 활동의 시간표(활동 상세의 시간표 카드 · 홈의 오늘 카드). [mode]가 `ALL`이면 "전체"로, `MINE`이면 "내 일정"으로 연다
 * (없으면 담은 항목이 있을 때 내 일정). 탭 막대가 숨는다
 */
@Serializable
data class TimetableRoute(val activityId: String, val mode: String? = null)

/** 내 시간표(이번 주, 홈의 "오늘 시간표"). 탭 막대가 숨고 세션이 끝나면 닫힌다 */
@Serializable
data object MyTimetableRoute

/** 참가자 목록(활동 상세의 `참가자` 줄). 탭 막대가 숨고 세션이 끝나면 닫힌다 */
@Serializable
data class ParticipantsRoute(val activityId: String)

/** 소속(설정 › 계정 묶음 › 소속): 인증한 소속 · 동아리 · 동아리 등록 요청 */
@Serializable
data object AffiliationsRoute

/** 캘린더 구독(설정 › 환경설정 › 캘린더 구독) */
@Serializable
data object CalendarSubscriptionRoute

/** 팀 화면(활동 상세의 `팀` 카드에서 내 팀) */
@Serializable
data class TeamRoute(val activityId: String)

/** 팀 찾기(활동 안 팀 꾸리기 기간) */
@Serializable
data class TeamFindRoute(val activityId: String)

/** 설정 › 팔로우한 곳(팔로우한 조직 · 시리즈 목록과 취소) */
@Serializable
data object FollowsRoute

/** 설정 › 차단한 사람 */
@Serializable
data object BlockedUsersRoute

/** 로그인한 사용자의 설정 계열 화면인가(프로필 수정 · 프로젝트 상세 포함). 로그아웃 · 탈퇴로 세션이 끝나면 이 화면들만 닫는다 */
fun NavDestination?.isSignedInOnly(): Boolean = this != null &&
    (
        hasRoute<SettingsRoute>() || hasRoute<AccountSettingsRoute>() ||
            hasRoute<PermissionsRoute>() || hasRoute<ThemeModeRoute>() ||
            hasRoute<ProfileEditRoute>() || hasRoute<JobRoute>() ||
            hasRoute<ProjectDetailRoute>() ||
            hasRoute<MyActivityHistoryRoute>() || hasRoute<BookmarkedActivitiesRoute>() ||
            hasRoute<ReceivedCardRoute>() || hasRoute<MyCardsRoute>() ||
            hasRoute<CardEditRoute>() ||
            hasRoute<NotificationsRoute>() || hasRoute<NotificationSettingsRoute>() ||
            hasRoute<CalendarSubscriptionRoute>() || hasRoute<MyTimetableRoute>() ||
            hasRoute<ParticipantsRoute>() || hasRoute<AffiliationsRoute>() ||
            hasRoute<BlockedUsersRoute>() || hasRoute<FollowsRoute>() || hasRoute<TeamRoute>() ||
            hasRoute<TeamFindRoute>()
        )

val DearbyTab.route: Any
    get() =
        when (this) {
            DearbyTab.Home -> HomeRoute
            DearbyTab.Discover -> DiscoverRoute
            DearbyTab.Qr -> QrRoute
            DearbyTab.Contacts -> ContactsRoute
            DearbyTab.Profile -> ProfileRoute
        }
