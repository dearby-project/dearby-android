package io.wid.dearby.entities.profile

import java.net.URI
import java.net.URLEncoder
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

// 프로필의 연락처 · 소셜 링크 · 링크를 화면 항목으로 바꾼다. android.*를 쓰지 않는다.
// 분류와 순서는 웹(dearby-web entities/profile/lib/link.ts)과 같다(2026-11-10 사용자 결정): 메신저 · 통화가 주류면 연락처,
// 피드에 공유하는 것은 SNS. Instagram은 API에서는 연락처지만 화면에서는 SNS 묶음이다

/** 아이콘 줄의 두 묶음. 화면에 놓이는 순서와 같다 */
enum class LinkGroup { Contact, Sns }

/**
 * 로고로 보이는 서비스. 선언 순서가 줄 안의 순서다: 연결한 계정(GitHub · 디스코드) 먼저, 연락처로 입력하는 LINE · WhatsApp,
 * 사용자 이름을 입력하는 종류(서버 순서, Instagram은 그 끝), 페이지 주소를 받는 Notion
 */
enum class ServiceKind(
    val group: LinkGroup,
    val label: String,
    /** 서버 API의 `type` 값 */
    val type: String,
    /** 아이콘 버튼의 화면 읽기 이름. Pinterest 지침이 배지에 행동 유도 문구를 함께 두라고 해서 다르다 */
    val action: String = label,
    /** API에서 연락처(contacts) 배열에 담기는 종류. 화면의 묶음과 따로다(Instagram은 SNS 묶음이다) */
    val inContacts: Boolean = false,
) {
    Github(LinkGroup.Sns, "GitHub", "github"),
    Discord(LinkGroup.Contact, "디스코드", "discord", inContacts = true),
    Line(LinkGroup.Contact, "LINE", "line", inContacts = true),
    Whatsapp(LinkGroup.Contact, "WhatsApp", "whatsapp", inContacts = true),
    Linkedin(LinkGroup.Sns, "LinkedIn", "linkedin"),
    Behance(LinkGroup.Sns, "Behance", "behance"),
    Pinterest(LinkGroup.Sns, "Pinterest", "pinterest", "Pinterest에서 보기"),
    Threads(LinkGroup.Sns, "Threads", "threads"),
    Tiktok(LinkGroup.Sns, "TikTok", "tiktok"),
    Facebook(LinkGroup.Sns, "Facebook", "facebook"),
    X(LinkGroup.Sns, "X", "x"),
    Instagram(LinkGroup.Sns, "Instagram", "instagram", inContacts = true),
    Notion(LinkGroup.Sns, "Notion", "notion"),
    ;

    /** 값을 입력하지 않고 연결해서 들어오는 종류(GitHub · 디스코드). 프로필 수정은 공개 여부만 바꾼다 */
    val connected: Boolean get() = this == Github || this == Discord
}

/** 아이콘 줄의 한 칸. [kind]가 null이면 사용자가 넣은 링크(링크 아이콘)이고 [label]은 넣은 제목이나 주소의 호스트다 */
data class LinkItem(val kind: ServiceKind?, val label: String, val href: String)

/** 줄로 보이는 연락처(이메일 · 전화) */
enum class LineKind { Email, Phone }

/** [value]는 화면에 보이는 값(복사하는 값), [href]는 메일 쓰기 · 전화 걸기 주소 */
data class ContactLine(val kind: LineKind, val value: String, val href: String)

/** 묶음마다 아이콘 칸들. 칸이 없는 묶음은 돌려주지 않아 빈 라벨을 그리지 않는다 */
fun ProfileContent.linkGroups(): List<Pair<LinkGroup, List<LinkItem>>> {
    val byKind = linkedMapOf<ServiceKind, LinkItem>()
    for (link in socialLinks) {
        val kind = socialKind(link.type) ?: continue
        val href = socialHref(kind, link) ?: continue
        byKind[kind] = LinkItem(kind, kind.action, href)
    }
    for (contact in contacts) {
        val kind = contactKind(contact.type) ?: continue
        val href = contactHref(kind, contact) ?: continue
        byKind[kind] = LinkItem(kind, kind.action, href)
    }
    val custom = links.mapNotNull { link ->
        val href = webUrl(link.url) ?: return@mapNotNull null
        LinkItem(null, link.title?.takeIf(String::isNotBlank) ?: hostOf(href), href)
    }
    return LinkGroup.entries.mapNotNull { group ->
        val items = ServiceKind.entries.filter { it.group == group }.mapNotNull(byKind::get) +
            if (group == LinkGroup.Sns) custom else emptyList()
        if (items.isEmpty()) null else group to items
    }
}

/** 이메일 · 전화 줄(응답의 순서대로). 값이 비었으면 뺀다 */
fun ProfileContent.contactLines(): List<ContactLine> = contacts.contactLines()

/** 연락처 목록만 있을 때(팀원의 연락처 등)의 로고 칸: 디스코드 · LINE · WhatsApp · Instagram(서비스 순서). 주소를 만들 수 없으면 뺀다 */
fun List<Contact>.contactLinkItems(): List<LinkItem> {
    val byKind = linkedMapOf<ServiceKind, LinkItem>()
    for (contact in this) {
        val kind = contactKind(contact.type) ?: continue
        val href = contactHref(kind, contact) ?: continue
        byKind[kind] = LinkItem(kind, kind.action, href)
    }
    return ServiceKind.entries.mapNotNull(byKind::get)
}

/** 연락처 목록의 이메일 · 전화 줄(목록의 순서대로). 값이 비었으면 뺀다 */
fun List<Contact>.contactLines(): List<ContactLine> = mapNotNull { contact ->
    val value = contact.value?.trim()?.takeIf(String::isNotEmpty) ?: return@mapNotNull null
    when (contact.type) {
        "email" -> ContactLine(LineKind.Email, value, "mailto:" + encode(value).replace("%40", "@"))

        // 보이는 글자(복사 값도)는 국내 표기, 걸기 주소는 원문에서 숫자와 +만 남긴다
        "phone" -> ContactLine(
            LineKind.Phone,
            domesticPhone(value),
            "tel:" + value.filter(::isDialable),
        )

        else -> null
    }
}

private fun isDialable(c: Char) = c.isDigit() || c == '+'

private fun socialKind(type: String) =
    ServiceKind.entries.firstOrNull { !it.inContacts && it.type == type }

// Instagram · 디스코드 · LINE · WhatsApp은 API에서는 연락처 배열에 있다. 이메일 · 전화와 모르는 종류는 아이콘이 아니다
private fun contactKind(type: String) =
    ServiceKind.entries.firstOrNull { it.inContacts && it.type == type }

// 서버가 저장한 사용자 이름에 주소 앞부분을 붙인다(서버 profile.md "소셜 링크"). Threads · TikTok은 이름 앞에 @가 붙고,
// Facebook은 사용자 이름이 없는 계정의 숫자 사용자 ID도 같은 꼴이다. Notion은 받은 페이지 주소를 그대로 쓴다
private fun socialHref(kind: ServiceKind, link: SocialLink): String? {
    if (kind == ServiceKind.Notion) return link.url?.let(::webUrl)
    val name = link.username?.trim()?.takeIf(String::isNotEmpty)?.let(::encode) ?: return null
    return when (kind) {
        ServiceKind.Github -> "https://github.com/$name"
        ServiceKind.Linkedin -> "https://www.linkedin.com/in/$name"
        ServiceKind.Behance -> "https://www.behance.net/$name"
        ServiceKind.Pinterest -> "https://www.pinterest.com/$name"
        ServiceKind.Threads -> "https://www.threads.com/@$name"
        ServiceKind.Tiktok -> "https://www.tiktok.com/@$name"
        ServiceKind.Facebook -> "https://www.facebook.com/$name"
        ServiceKind.X -> "https://x.com/$name"
        else -> null
    }
}

// 디스코드는 사용자 이름 주소가 없어 사용자 id(externalId)로 프로필 주소를 만든다. 숫자가 아니면 만들지 않는다
private fun contactHref(kind: ServiceKind, contact: Contact): String? {
    if (kind == ServiceKind.Discord) {
        val id = contact.externalId?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
        return id?.let { "https://discord.com/users/$it" }
    }
    val value = contact.value?.trim()?.takeIf(String::isNotEmpty)?.let(::encode) ?: return null
    return when (kind) {
        ServiceKind.Instagram -> "https://www.instagram.com/$value"
        ServiceKind.Line -> "https://line.me/R/ti/p/~$value"
        ServiceKind.Whatsapp -> "https://wa.me/$value"
        else -> null
    }
}

/** 서버가 준 주소 가운데 http(s)만 연다(호스트가 있어야 한다). 다른 스킴(intent: · javascript: 등)은 null */
internal fun webUrl(url: String): String? {
    val trimmed = url.trim()
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase()
    // 사용자 정보(`https://notion.so@다른.호스트`)가 든 주소는 보이는 곳과 실제 호스트가 다를 수 있어 거절한다
    val web = scheme == "https" || scheme == "http"
    return trimmed.takeIf { web && !uri.host.isNullOrEmpty() && uri.rawUserInfo == null }
}

private fun hostOf(url: String) =
    runCatching { URI(url).host }.getOrNull()?.removePrefix("www.") ?: url

// 경로 조각 하나로 인코딩한다(자바스크립트의 encodeURIComponent와 같게 공백은 %20, ~는 그대로)
private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")
    .replace("+", "%20")
    .replace("%7E", "~")

private val Seoul = ZoneId.of("Asia/Seoul")

private fun parseSeoul(joinedAt: String?): ZonedDateTime? =
    runCatching { OffsetDateTime.parse(joinedAt ?: return null) }.getOrNull()
        ?.atZoneSameInstant(Seoul)

/** 가입 시기 줄: "2026년 10월에 가입". 시각을 읽을 수 없으면 null */
fun joinedLabel(joinedAt: String?): String? =
    parseSeoul(joinedAt)?.let { "${it.year}년 ${it.monthValue}월에 가입" }

/** 계정 화면의 가입일: "2026년 10월 20일 가입"의 날짜 부분. 프로필을 만든 날을 서울 날짜로 본다. 읽을 수 없으면 null */
fun joinedDayLabel(joinedAt: String?): String? =
    parseSeoul(joinedAt)?.let { "${it.year}년 ${it.monthValue}월 ${it.dayOfMonth}일" }
