package io.wid.dearby.entities.notification

import io.wid.dearby.entities.profile.isHandleFormat
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.OffsetDateTime

/**
 * 알림 기록 하나(서버 notification.md "알림 기록"): 보낸 때의 글이다. [message]는 늘 [subject]로 시작하고 화면은 그 길이만큼을 굵게
 * 그린다. [readAt]이 null이면 안 읽음이다. [data]는 종류마다의 문자열 키 · 값(푸시 data에도 같은 키로 온다)
 */
@Serializable
data class AppNotification(
    val id: String,
    val type: String,
    val subject: String = "",
    val message: String = "",
    val iconUrl: String? = null,
    val thumbnailUrl: String? = null,
    val activityId: String? = null,
    val data: Map<String, String> = emptyMap(),
    val createdAt: String,
    val readAt: String? = null,
) {
    val unread: Boolean get() = readAt == null

    /** 보낸 시각. 모양이 틀리면 null(날짜 소제목 · 시각을 그리지 않는다) */
    val sentAt: Instant? get() = runCatching {
        OffsetDateTime.parse(createdAt).toInstant()
    }.getOrNull()

    /** 굵게 그릴 앞부분의 길이. [message]가 [subject]로 시작하지 않으면 0(굵은 부분 없이 그린다) */
    val subjectLength: Int
        get() = if (subject.isNotEmpty() && message.startsWith(subject)) subject.length else 0

    val target: NotificationTarget get() = notificationTarget(type, activityId, data)
}

@Serializable
internal data class NotificationPage(val items: List<AppNotification>, val totalCount: Int = 0)

@Serializable
internal data class UnreadCount(val unreadCount: Int = 0)

/**
 * 알림 설정(서버 notification.md "알림 설정(사용자)"). 바꾼 적이 없으면 모두 켜짐이다. 설정은 푸시만 켜고 끈다(꺼도 목록에는 남는다).
 * [eventInProgress]는 행사 진행 중 표시를 기기마다 같게 두려고 서버가 저장만 하는 칸이다
 */
@Serializable
data class NotificationSettings(
    val newRecruitment: Boolean = true,
    val stageQuestion: Boolean = true,
    val eventInProgress: Boolean = true,
)

/** 알림을 누르면 열 곳. 목록 줄과 시스템 알림이 같은 규칙을 쓴다 */
sealed interface NotificationTarget {
    /** 활동 상세. [assignmentId]가 있으면 그 과제 시트를 띄운다(`ASSIGNMENT_POSTED` · `ASSIGNMENT_DUE`) */
    data class Activity(val id: String, val assignmentId: String? = null) : NotificationTarget

    /** 받은 명함 상세(연락처 탭 위) */
    data class ReceivedCard(val id: String) : NotificationTarget

    /** 상대의 프로필: 내 QR을 찍은 사람이 아직 명함을 주지 않았다(iOS와 같다) */
    data class Profile(val handle: String) : NotificationTarget

    /** QR 탭: 가입하지 않은 사람이 내 명함을 받았다(건넨 명함을 거두는 곳) */
    data object Qr : NotificationTarget

    /** 조직 화면: 동아리 등록 요청이 승인됐다(`CLUB_REQUEST_RESULT`의 `organizationId`) */
    data class Organization(val id: String) : NotificationTarget

    /** 설정 › 소속(내 동아리 등록 요청의 상태): 동아리 등록 요청이 거절됐다 */
    data object Affiliations : NotificationTarget

    /** 지난 활동 추가 화면(내 등록 요청 목록): 지난 활동 등록 요청이 반려됐다(`PAST_ACTIVITY_REQUEST_RESULT`) */
    data object PastActivityAdd : NotificationTarget

    /** 열 곳이 없다(시험 알림 · 활동이 없는 알림) */
    data object None : NotificationTarget
}

/**
 * 알림 종류 · 활동 · data로 열 곳을 정한다(서버 notification.md "종류"):
 * - `CARD_EXCHANGED`: 가입하지 않은 사람(`guest`)이면 QR 탭, `receivedCardId`가 있으면 그 받은 명함(`GIVEN`과 옛 교환 알림은 늘
 *   있다), `RECEIVED`인데 아직 받은 명함이 없으면 상대의 프로필(`handle`), 그것도 없으면 QR 탭
 * - 그 밖(`RECRUITMENT_OPENED` · 팔로우한 곳의 새 모집 `NEW_RECRUITMENT` · `SELECTION_RESULT` · 회차 취소 `OCCURRENCE_CANCELLED` · 쉬는 날 `OCCURRENCE_SKIPPED` · 모르는 종류 포함):
 *   `activityId`가 있으면 그 활동 상세(일정 카드에 취소 · 쉬는 날이 보인다).
 *   과제 알림(`ASSIGNMENT_POSTED` · `ASSIGNMENT_DUE`)은 상세에서 `data.assignmentId`의 과제를 띄운다
 * - 지난 활동 추가의 알림: 참여 확인 요청이 생김(`CONFIRMATION_REQUESTED`, 호스트용이고 앱에 호스트 화면이 없어 활동 상세) ·
 *   확인 · 거절(`CONFIRMATION_RESULT`)은 활동 상세, 등록 요청의 결과(`PAST_ACTIVITY_REQUEST_RESULT`)는 활동에 이었으면(`LINKED`) 활동 상세,
 *   반려면(`REJECTED`) 지난 활동 추가 화면(내 등록 요청 목록)
 * - `CLUB_REQUEST_RESULT`: 승인(`result` `APPROVED`)이면 그 동아리(`organizationId`)의 조직 화면, 거절이면 설정 › 소속(내 요청 상태)
 *
 * 푸시 data는 어느 앱이든 보낼 수 있는 값이 아니지만(우리 서버만 보낸다) id는 모양을 확인한 뒤에만 쓴다
 */
fun notificationTarget(
    type: String,
    activityId: String?,
    data: Map<String, String>,
): NotificationTarget {
    if (type == CARD_EXCHANGED) {
        val received = data["receivedCardId"]?.takeIf(::isUuid)
        val handle = data["handle"]?.lowercase()?.takeIf(::isHandleFormat)
        return when {
            data["guest"] == "true" -> NotificationTarget.Qr
            received != null -> NotificationTarget.ReceivedCard(received)
            handle != null -> NotificationTarget.Profile(handle)
            else -> NotificationTarget.Qr
        }
    }
    if (type == CLUB_REQUEST_RESULT) {
        val organization = data["organizationId"]?.takeIf(::isUuid)
        return if (data["result"] == "APPROVED" && organization != null) {
            NotificationTarget.Organization(organization)
        } else {
            NotificationTarget.Affiliations
        }
    }
    if (type == PAST_ACTIVITY_REQUEST_RESULT && data["result"] == "REJECTED") {
        return NotificationTarget.PastActivityAdd
    }
    val activity = activityId?.takeIf(::isUuid) ?: return NotificationTarget.None
    val assignment = if (type.startsWith(
            "ASSIGNMENT_",
        )
    ) {
        data["assignmentId"]?.takeIf(::isUuid)
    } else {
        null
    }
    return NotificationTarget.Activity(activity, assignment)
}

const val CARD_EXCHANGED = "CARD_EXCHANGED"
const val RECRUITMENT_OPENED = "RECRUITMENT_OPENED"

/**
 * 팔로우한 조직 · 시리즈의 새 모집(서버 follow.md "새 모집 알림"). `activityId`는 모집이 시작된 활동이고 누르면 그 활동 상세다
 * (목록 줄과 시스템 알림이 같다). `data.followed`(`PROGRAM` · `ORGANIZATION`) · `programId` · `organizationId`는 화면이 쓰지 않는다
 */
const val NEW_RECRUITMENT = "NEW_RECRUITMENT"

/** 동아리 등록 요청의 승인 · 거절(`data.clubRequestId` · `result` · 승인이면 `organizationId`) */
const val CLUB_REQUEST_RESULT = "CLUB_REQUEST_RESULT"

/** 지난 활동 추가: 호스트에게 온 참여 확인 요청(`CONFIRMATION_REQUESTED`) · 요청한 회원에게 온 확인 결과(`CONFIRMATION_RESULT`) · 등록 요청의 결과 */
const val PAST_ACTIVITY_REQUEST_RESULT = "PAST_ACTIVITY_REQUEST_RESULT"

/** 반복 일정의 회차 하나가 취소됨(`data.scheduleId` · `data.date`). 누르면 그 활동 상세 */
const val OCCURRENCE_CANCELLED = "OCCURRENCE_CANCELLED"

/** 쉬는 날이 생겨 회차가 빠짐. 누르면 그 활동 상세 */
const val OCCURRENCE_SKIPPED = "OCCURRENCE_SKIPPED"
