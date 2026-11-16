package io.wid.dearby.entities.card

import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.profile.EmploymentStatus
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.ServiceKind
import io.wid.dearby.entities.profile.detail
import io.wid.dearby.entities.project.Project
import io.wid.dearby.shared.lib.displayHost
import io.wid.dearby.shared.lib.parenthesizedText
import io.wid.dearby.shared.lib.seoulToday
import java.time.Instant
import java.time.OffsetDateTime

// 명함 화면의 글. android.*를 쓰지 않는다

/** 활동 이름. 프로그램 이름이 따로 오면 앞에 붙인다(`테크 컨퍼런스 · 1회`) */
fun CardActivity.title(): String {
    val programName = program?.name?.trim().orEmpty()
    return if (programName.isEmpty() || name.contains(programName)) name else "$programName · $name"
}

/** 만난 날짜: `11월 16일 (월)`(올해가 아니면 해를 붙인다). 시각을 읽을 수 없으면 null */
fun metDateText(metAt: String, now: Instant): String? =
    runCatching { OffsetDateTime.parse(metAt).toInstant() }.getOrNull()
        ?.let { seoulToday(it).parenthesizedText(seoulToday(now)) }

/** 받은 명함 줄의 만난 곳: `11월 16일 (월) · 테크 컨퍼런스 2026`. 활동 밖에서 교환했으면 날짜만 */
fun ReceivedCard.metLine(now: Instant): String =
    listOfNotNull(metDateText(metAt, now), activity?.title()).joinToString(" · ")

/** 명함에 담을 수 있는 항목 하나와 그 화면 글 */
data class CardItemOption(val item: CardItem, val label: String, val detail: String? = null)

enum class CardItemGroup(val title: String) {
    Basic("기본 정보"),
    Job("직업"),
    Contact("연락처"),
    Sns("SNS"),
    Link("링크"),
    Activity("활동 기록"),
    Project("프로젝트"),
}

/**
 * 지금 프로필에서 명함에 담을 수 있는 항목(서버 card.md "항목"). 값이 없는 항목은 서버가 받지 않아 내지 않는다
 * (구직 중 · 활동 기록 둘은 늘 담을 수 있다). `ref`는 프로필 · 프로젝트 응답의 값을 그대로 쓴다
 */
fun cardItemOptions(
    profile: MyProfile,
    projects: List<Project>,
): List<Pair<CardItemGroup, List<CardItemOption>>> {
    val basic = listOfNotNull(
        profile.realName?.takeIf(String::isNotBlank)?.let {
            CardItemOption(CardItem(CardItemKind.REAL_NAME), "실명", it)
        },
        profile.bio?.takeIf(String::isNotBlank)?.let {
            CardItemOption(CardItem(CardItemKind.BIO), "소개", it)
        },
    )
    val job = buildList {
        EmploymentStatus.of(profile.employmentStatus)?.let {
            add(CardItemOption(CardItem(CardItemKind.EMPLOYMENT_STATUS), "지금 상태", it.label))
        }
        profile.currentJobs.forEach { current ->
            val ref = listOfNotNull(current.organization.id, current.job?.id).joinToString(":")
            add(
                CardItemOption(
                    CardItem(CardItemKind.CURRENT_JOB, ref),
                    current.organization.name,
                    current.detail(),
                ),
            )
        }
        if (profile.desiredJobs.isNotEmpty()) {
            add(
                CardItemOption(
                    CardItem(CardItemKind.DESIRED_JOBS),
                    "희망 직무",
                    profile.desiredJobs.joinToString(", ") { it.name },
                ),
            )
        }
        add(
            CardItemOption(
                CardItem(CardItemKind.JOB_SEEKING),
                "구직 중",
                if (profile.jobSeeking) "켜져 있어요" else "지금은 꺼져 있어요",
            ),
        )
    }
    val contacts = mutableListOf<CardItemOption>()
    val sns = mutableListOf<CardItemOption>()
    profile.contacts.forEach { contact ->
        val item = CardItem(CardItemKind.CONTACT, contact.type)
        val service = ServiceKind.entries.firstOrNull { it.inContacts && it.type == contact.type }
        val label = when (contact.type) {
            "email" -> "이메일"
            "phone" -> "전화"
            else -> service?.label ?: contact.type
        }
        val option = CardItemOption(item, label, contact.value)
        // 화면의 묶음은 프로필과 같다: Instagram은 API에서는 연락처지만 SNS 묶음이다
        if (service == ServiceKind.Instagram) sns += option else contacts += option
    }
    profile.socialLinks.forEach { link ->
        val service = ServiceKind.entries.firstOrNull { !it.inContacts && it.type == link.type }
        sns += CardItemOption(
            CardItem(CardItemKind.SOCIAL_LINK, link.type),
            service?.label ?: link.type,
            link.username ?: link.url,
        )
    }
    val links = profile.links.map { link ->
        val title = link.title?.takeIf(String::isNotBlank)
        CardItemOption(
            CardItem(CardItemKind.LINK, link.url),
            title ?: displayHost(link.url) ?: link.url,
            link.url.takeIf { title != null },
        )
    }
    val activities = listOf(
        CardItemOption(CardItem(CardItemKind.PARTICIPATING_ACTIVITIES), "참여 중인 활동"),
        CardItemOption(CardItem(CardItemKind.PAST_ACTIVITIES), "지난 활동"),
    )
    val projectOptions = projects.map {
        CardItemOption(CardItem(CardItemKind.PROJECT, it.id), it.name)
    }
    return listOf(
        CardItemGroup.Basic to basic,
        CardItemGroup.Job to job,
        CardItemGroup.Contact to contacts,
        CardItemGroup.Sns to sns,
        CardItemGroup.Link to links,
        CardItemGroup.Activity to activities,
        CardItemGroup.Project to projectOptions,
    ).filter { it.second.isNotEmpty() }
}

/** 같은 항목인가. id로 가리키는 종류는 서버가 소문자로 견준다 */
fun CardItem.sameAs(other: CardItem): Boolean =
    kind == other.kind && ref?.lowercase() == other.ref?.lowercase()

/** QR 화면에서 만난 곳으로 고를 수 있는 활동 하나 */
data class MeetingPlace(val activityId: String, val title: String)

fun MyActivity.meetingPlace(): MeetingPlace {
    val programName = activity.program.name
    val title = if (activity.name.contains(programName)) {
        activity.name
    } else {
        "$programName · ${activity.name}"
    }
    return MeetingPlace(activityId, title)
}

/**
 * 오늘 진행 중인 활동(기간에 오늘이 드는 참여 중인 활동). 하나뿐이면 QR을 띄울 때 그 활동이 만난 곳으로 먼저 골라지고,
 * 여럿이면 QR 화면에서 고른다(계약 "홈의 빠른 단추")
 */
fun List<MyActivity>.ongoingToday(now: Instant): List<MyActivity> {
    val today = seoulToday(now)
    return filter { mine ->
        val from = mine.activity.period.from?.date ?: return@filter false
        val to = mine.activity.period.to?.date ?: from
        !today.isBefore(from) && !today.isAfter(to)
    }
}
