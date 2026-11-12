package io.wid.dearby.entities.profile

import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.takeCodePoints
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.net.URLDecoder

// 프로필 수정(서버 profile.md "고치기: PATCH /v1/profiles/me")의 요청 본문, 입력 정리, 한 항목만 바꾼 배열 만들기.
// 서버는 보낸 칸만 바꾸고(칸을 빼면 그대로, 직업 · 소개는 빈 문자열이면 비움) 소셜 링크 · 링크 · 연락처는 배열을 통째로 바꾼다.
// 그래서 항목 하나를 바꿀 때도 나머지 항목을 지금의 공개 여부와 함께 다시 보낸다(빼면 비공개가 된다). android.*를 쓰지 않는다

/** 서버 규칙의 길이(profile.md "항목"). 글자 수는 유니코드 문자(code point) 기준이다 */
object ProfileLimits {
    const val NAME = 30
    const val JOB = 40
    const val BIO = 150
    const val BIO_LINES = 3
    const val LINK_TITLE = 30
    const val LINK_URL = 500
    const val LINKS = 5
}

/**
 * `PATCH /v1/profiles/me` 본문. 값이 null인 칸은 보내지 않는다(= 그대로).
 * **모든 칸의 기본값이 null이어야 한다**: ApiClient의 Json은 기본값과 같은 칸을 쓰지 않는데(encodeDefaults = false),
 * 이 동작이 "빼면 그대로"를 만든다. 서버에서 `name: null`은 400이고 `job: null`은 직업을 지운다.
 * 직업 · 소개를 비울 때는 빈 문자열을 보내고, `jobPublic` · `bioPublic`을 빼면 그대로다.
 * 배열 항목은 응답 모델을 그대로 쓴다: `public`이 false면 키가 빠지는데 서버는 빠진 것을 비공개로 읽는다.
 * `imageUploadId`는 올린 사진의 업로드 id(한 번만 붙는다)이고 서버에서 `null`은 사진을 지운다. 코틀린 null은 본문에서 빠지므로
 * (= 그대로) 지우기는 [JsonNull]을 실어야 한다: [photo] · [withoutPhoto]로 만든다
 */
@Serializable
data class ProfilePatch(
    val name: String? = null,
    val job: String? = null,
    val jobPublic: Boolean? = null,
    val bio: String? = null,
    val bioPublic: Boolean? = null,
    val socialLinks: List<SocialLink>? = null,
    val links: List<ProfileLink>? = null,
    val contacts: List<Contact>? = null,
    val imageUploadId: JsonElement? = null,
) {
    companion object {
        /** 올린 사진(업로드 id)으로 바꾼다 */
        fun photo(uploadId: String) = ProfilePatch(imageUploadId = JsonPrimitive(uploadId))

        /** 사진을 지운다(`"imageUploadId": null`) */
        fun withoutPhoto() = ProfilePatch(imageUploadId = JsonNull)
    }
}

/** 프로필 수정에서 한 칸을 차지하는 종류: 이메일 · 전화와 로고로 보이는 서비스 열세 가지 */
enum class EntryKind(
    val type: String,
    val label: String,
    val group: LinkGroup,
    val service: ServiceKind?,
) {
    Email("email", "이메일", LinkGroup.Contact, null),
    Phone("phone", "전화", LinkGroup.Contact, null),
    Github(ServiceKind.Github),
    Discord(ServiceKind.Discord),
    Line(ServiceKind.Line),
    Whatsapp(ServiceKind.Whatsapp),
    Linkedin(ServiceKind.Linkedin),
    Behance(ServiceKind.Behance),
    Pinterest(ServiceKind.Pinterest),
    Threads(ServiceKind.Threads),
    Tiktok(ServiceKind.Tiktok),
    Facebook(ServiceKind.Facebook),
    X(ServiceKind.X),
    Instagram(ServiceKind.Instagram),
    Notion(ServiceKind.Notion),
    ;

    constructor(service: ServiceKind) : this(service.type, service.label, service.group, service)

    /** 요청 본문에서 이 종류가 들어가는 배열이 contacts인가(아니면 socialLinks). Instagram은 화면에서는 SNS지만 contacts다 */
    val inContacts: Boolean get() = service?.inContacts ?: true

    /** 연결해서 들어오는 종류(GitHub · 디스코드). 값은 읽기만 하고 공개 여부만 바꾼다 */
    val connected: Boolean get() = service?.connected == true

    /**
     * 값을 인증을 거쳐서만 바꾸는 종류(이메일 · 전화, 서버 profile.md "이메일 바꾸기" · "전화 바꾸기"). 고치기로 다른 값이나
     * 없던 값을 보내면 400이라 앱에서는 값을 고치거나 더하지 않고 공개 여부 바꾸기와 지우기만 한다
     */
    val requiresVerification: Boolean get() = this == Email || this == Phone

    /** Notion은 사용자 이름 대신 페이지 주소를 받는다 */
    val isPageUrl: Boolean get() = this == Notion

    /** 입력 칸 앞에 보이는 주소 앞부분. 프로필 주소를 통째로 붙여 넣으면 사용자 이름만 남기는 기준이기도 하다 */
    val urlPrefix: String?
        get() = when (this) {
            Linkedin -> "linkedin.com/in/"
            Behance -> "behance.net/"
            Pinterest -> "pinterest.com/"
            Threads -> "threads.com/@"
            Tiktok -> "tiktok.com/@"
            Facebook -> "facebook.com/"
            X -> "x.com/"
            Instagram -> "instagram.com/"
            Line -> "line.me/R/ti/p/~"
            else -> null
        }

    /** 넘어오는 옛 주소 앞부분(붙여 넣을 때 함께 받는다) */
    val oldUrlPrefix: String?
        get() = when (this) {
            Threads -> "threads.net/@"
            X -> "twitter.com/"
            Line -> "line.me/ti/p/~"
            else -> null
        }

    /** 입력으로 받는 길이(서버 저장 길이보다 조금 넉넉하게. 서버가 정리한 뒤 다시 센다) */
    val maxInput: Int
        get() = when (this) {
            Email -> 254
            Phone, Whatsapp -> 25
            Line, Instagram -> 32
            Notion -> 500
            else -> 100
        }

    companion object {
        fun byType(type: String): EntryKind? = entries.firstOrNull { it.type == type }

        /** 묶음의 종류(아이콘 줄의 순서): 연락처는 이메일 · 전화 다음에 디스코드 · LINE · WhatsApp, SNS는 ServiceKind 순서 */
        fun kindsIn(group: LinkGroup): List<EntryKind> = entries.filter { it.group == group }
    }
}

/**
 * 인증으로 들어온 국제 형식 전화(`+82` 뒤 숫자 10자리, 예 `+821012345678`)를 국내 표기 `010-1234-5678`로 바꾼다
 * (서버 profile.md "연락처": 화면이 바꿔 보인다). 다른 꼴은 그대로 둔다. 보이는 글자만 바꾸고 서버에는 원문을 보낸다
 */
fun domesticPhone(value: String): String {
    val rest = value.removePrefix("+82")
    if (rest == value || rest.length != 10 || !rest.all(Char::isDigit)) return value
    return "0${rest.substring(0, 2)}-${rest.substring(2, 6)}-${rest.substring(6)}"
}

/** 입력 한 칸의 값과 공개 여부 */
data class ProfileEntry(val value: String, val isPublic: Boolean)

/** 직접 넣은 링크 한 개의 값 */
data class LinkEntry(val url: String, val title: String?, val isPublic: Boolean)

/**
 * 줄로 보이는 항목 한 개. [value]는 서버에 저장된 값(사용자 이름 · 번호 · Notion은 스킴이 든 페이지 주소),
 * [verified]는 이메일 · 전화만 true · false다
 */
data class ProfileEntryItem(
    val kind: EntryKind,
    val value: String,
    val isPublic: Boolean,
    val verified: Boolean? = null,
)

/**
 * 입력 정리. 입력 도중 바로 고칠 수 있는 것만 한다: 길이, 줄바꿈, 제어 문자, 프로필 주소 통째로 붙이기.
 * 서버가 정리하는 것(앞 `@` 떼기, LINE 소문자, WhatsApp 숫자만)과 서비스별 사용자 이름 규칙은 서버가 보고
 * 400의 `detail`을 보이므로 여기서 두 벌 두지 않는다
 */
object ProfileInput {
    /** 한 줄 칸: 줄바꿈은 공백으로(붙여 넣은 여러 줄이 단어를 붙이지 않게), 다른 제어 문자는 빼고 [max]자까지 */
    fun line(text: String, max: Int): String = withoutControls(text).takeCodePoints(max)

    /** 소개: `\r\n`은 `\n`으로, 줄바꿈은 두 번까지(세 줄, 넘는 줄바꿈은 공백), 다른 제어 문자는 빼고 150자까지 */
    fun bio(text: String): String {
        var newlines = 0
        val out = StringBuilder()
        var i = 0
        val source = text.replace("\r\n", "\n")
        while (i < source.length) {
            val cp = source.codePointAt(i)
            i += Character.charCount(cp)
            if (cp == '\n'.code) {
                newlines++
                out.append(if (newlines < ProfileLimits.BIO_LINES) '\n' else ' ')
            } else if (!Character.isISOControl(cp)) {
                out.appendCodePoint(cp)
            }
        }
        return out.toString().takeCodePoints(ProfileLimits.BIO)
    }

    /** 종류의 입력 칸 정리. 주소 앞부분이 있는 종류는 프로필 주소를 통째로 붙여 넣으면 사용자 이름만 남긴다 */
    fun entry(text: String, kind: EntryKind): String {
        val cleaned = withoutControls(text)
        val value = if (kind.urlPrefix == null) cleaned else usernameFrom(cleaned, kind)
        return value.takeCodePoints(kind.maxInput)
    }

    /**
     * 붙여 넣은 프로필 주소에서 사용자 이름을 꺼낸다(서버는 주소를 받지 않는다). 스킴 · www · m · mobile, 쿼리 · 조각, 끝 `/`, 앞 `@`를
     * 떼고 앞부분 뒤가 한 칸일 때만 꺼내며 다른 꼴(공유 링크 등)은 그대로 두어 서버가 알린다. Facebook은 `profile.php?id=숫자`의
     * 숫자를 꺼내고, 라틴 외 글자가 든 LinkedIn 이름은 주소에서 퍼센트 인코딩돼 있어 풀어서 돌려준다(서버는 인코딩된 값을 받지 않는다)
     */
    fun usernameFrom(text: String, kind: EntryKind): String {
        val prefix = kind.urlPrefix ?: return text
        var rest = text.trim()
        for (scheme in listOf("https://", "http://")) {
            if (rest.startsWith(scheme, ignoreCase = true)) {
                rest = rest.substring(scheme.length)
                break
            }
        }
        for (host in listOf("www.", "m.", "mobile.")) {
            if (rest.startsWith(host, ignoreCase = true)) {
                rest = rest.substring(host.length)
                break
            }
        }
        val withoutFragment = rest.substringBefore('#')
        val path = withoutFragment.substringBefore('?')
        val query = withoutFragment.substring(path.length).removePrefix("?")

        if (prefix == "facebook.com/" && path.equals("facebook.com/profile.php", true)) {
            val id = query.split('&')
                .firstOrNull { it.substringBefore('=') == "id" }
                ?.substringAfter('=', "")
            return id?.takeIf(String::isNotEmpty) ?: text
        }
        val start = listOfNotNull(prefix, kind.oldUrlPrefix)
            .firstOrNull { path.startsWith(it, ignoreCase = true) } ?: return text
        var name = path.substring(start.length).trimEnd('/')
        if (name.startsWith("@")) name = name.substring(1)
        if (name.isEmpty() || '/' in name) return text
        return percentDecoded(name)
    }

    /** 스킴이 없으면 `https://`를 붙인다(서버는 스킴을 붙여 주지 않는다. 시안은 `notion.so/…`처럼 스킴 없이 보여 준다) */
    fun withScheme(url: String): String {
        val trimmed = url.trim()
        return if (trimmed.isEmpty() ||
            SchemePrefix.matches(trimmed)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private val SchemePrefix = Regex("""(?i)[a-z][a-z0-9+.\-]*://.*""")

    private fun withoutControls(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            when {
                cp == '\n'.code || cp == '\r'.code -> out.append(' ')
                !Character.isISOControl(cp) -> out.appendCodePoint(cp)
            }
        }
        return out.toString()
    }

    // `+`는 주소에서 공백이 아니라 그대로의 글자이므로 URLDecoder가 공백으로 바꾸지 않게 미리 인코딩한다
    private fun percentDecoded(name: String): String = try {
        URLDecoder.decode(name.replace("+", "%2B"), "UTF-8")
    } catch (_: IllegalArgumentException) {
        name
    }
}

/** 내 프로필에서 항목을 읽고, 한 항목만 바꾼 배열 본문을 만든다. 본문은 보내는 순간의 프로필에 얹는다 */
object ProfileEditing {
    fun item(kind: EntryKind, profile: MyProfile): ProfileEntryItem? {
        if (kind.inContacts) {
            val contact = profile.contacts.firstOrNull { it.type == kind.type } ?: return null
            val value = contact.value?.takeIf(String::isNotEmpty) ?: return null
            return ProfileEntryItem(kind, value, contact.isPublic, contact.verified)
        }
        val link = profile.socialLinks.firstOrNull { it.type == kind.type } ?: return null
        val value = (if (kind.isPageUrl) link.url else link.username)?.takeIf(String::isNotEmpty)
            ?: return null
        return ProfileEntryItem(kind, value, link.isPublic)
    }

    /** 묶음의 넣은 항목(종류 순서) */
    fun items(group: LinkGroup, profile: MyProfile): List<ProfileEntryItem> =
        EntryKind.kindsIn(group).mapNotNull { item(it, profile) }

    /**
     * 묶음에 더할 수 있는 종류: 아직 넣지 않았고 값을 입력하는 종류. 연결해서 들어오는 종류와 인증을 거쳐야 하는 종류
     * (이메일 · 전화)는 여기서 더하지 않는다
     */
    fun addable(group: LinkGroup, profile: MyProfile): List<EntryKind> = EntryKind.kindsIn(group)
        .filter { !it.connected && !it.requiresVerification && item(it, profile) == null }

    /**
     * [kind]를 [entry]로 바꾼 본문. [entry]가 null이거나 값이 비면 그 종류를 뺀다.
     * 연결해서 넣는 GitHub(소셜 링크)와 디스코드(연락처)는 보내면 400이라 늘 뺀다. 앱이 모르는 종류는 지우지 않고 그대로 보낸다
     */
    fun setting(entry: ProfileEntry?, kind: EntryKind, profile: MyProfile): ProfilePatch {
        val value = entry?.value?.trim()?.takeIf(String::isNotEmpty)
            ?.let { if (kind.isPageUrl) ProfileInput.withScheme(it) else it }
        if (kind.inContacts) {
            val kept = profile.contacts.filter {
                it.type != EntryKind.Discord.type && it.type != kind.type
            }
            val next = if (value != null) {
                kept + Contact(type = kind.type, value = value, isPublic = entry.isPublic)
            } else {
                kept
            }
            return ProfilePatch(contacts = next)
        }
        val kept = profile.socialLinks.filter {
            it.type != EntryKind.Github.type && it.type != kind.type
        }
        val next = if (value != null) {
            kept + SocialLink(
                type = kind.type,
                username = value.takeUnless { kind.isPageUrl },
                url = value.takeIf { kind.isPageUrl },
                isPublic = entry.isPublic,
            )
        } else {
            kept
        }
        return ProfilePatch(socialLinks = next)
    }

    /**
     * 링크 배열 본문. [replacing](고치기 · 지우기 대상의 주소)이 null이면 끝에 더한다. 앞 저장으로 순서가 밀릴 수 있어
     * 주소로 다시 찾고, 그 링크가 이미 없으면(다른 곳에서 지워짐) null이다 = 보낼 것이 없다
     */
    fun settingLink(link: LinkEntry?, replacing: String?, profile: MyProfile): ProfilePatch? {
        val links = profile.links.toMutableList()
        val next = link?.let {
            ProfileLink(
                url = ProfileInput.withScheme(it.url),
                title = it.title?.trim()?.takeIf(String::isNotEmpty),
                isPublic = it.isPublic,
            )
        }
        if (replacing != null) {
            val index = links.indexOfFirst { it.url == replacing }
            if (index < 0) return null
            if (next != null) links[index] = next else links.removeAt(index)
        } else if (next != null) {
            links += next
        }
        return ProfilePatch(links = links)
    }

    /**
     * GitHub(소셜 링크) 또는 디스코드(연락처)의 공개 여부만 바꾼 프로필. 두 곳은 항목 하나만 돌려주는 따로 부르는 API라
     * 서버가 돌려준 값으로 로컬에서 치환한다
     */
    fun settingPublic(profile: MyProfile, kind: EntryKind, isPublic: Boolean): MyProfile {
        val type = kind.type
        return when (kind) {
            EntryKind.Github -> profile.copy(
                socialLinks = profile.socialLinks.map {
                    if (it.type == type) it.copy(isPublic = isPublic) else it
                },
            )

            EntryKind.Discord -> profile.copy(
                contacts = profile.contacts.map {
                    if (it.type == type) it.copy(isPublic = isPublic) else it
                },
            )

            else -> profile
        }
    }
}

/** 저장하지 못한 까닭(화면이 사용자 문구로 바꾼다) */
sealed interface ProfileSaveFailure {
    data object Network : ProfileSaveFailure

    /** 로그인이 만료됐다. 세션이 refresh로 먼저 흡수하므로 refresh까지 거절된 경우에만 닿고, 그때는 화면이 닫힌다 */
    data object Unauthorized : ProfileSaveFailure

    data object TooManyRequests : ProfileSaveFailure

    /** 고치려던 대상이 없다(404): 프로필이 사라졌거나 GitHub · 디스코드 연결이 끊김. 다시 불러와 맞춘다 */
    data object Gone : ProfileSaveFailure

    /** 서버가 사용자에게 보여도 되는 문장으로 거절했다(400 · 409). 문장이 없으면 null */
    data class Rejected(val detail: String?) : ProfileSaveFailure

    data object Generic : ProfileSaveFailure
}

/**
 * 낡은 이메일 · 전화를 보냈다(400): 다른 기기에서 인증으로 값이 바뀐 뒤라 contacts에 실은 값이 지금 저장된 값과 다르다.
 * 프로필을 다시 받아 그 위에 얹어 보내면 통과한다
 */
val Throwable.isStaleVerifiedContact: Boolean
    get() = this is ApiException && status == 400 && code in StaleVerifiedContactCodes

private val StaleVerifiedContactCodes =
    setOf("EMAIL_CHANGE_REQUIRES_VERIFICATION", "PHONE_CHANGE_REQUIRES_VERIFICATION")

fun Throwable.toSaveFailure(): ProfileSaveFailure = when (this) {
    is ApiException -> when (status) {
        400 -> ProfileSaveFailure.Rejected(detail)
        409 -> detail?.let(ProfileSaveFailure::Rejected) ?: ProfileSaveFailure.Generic
        401 -> ProfileSaveFailure.Unauthorized
        404 -> ProfileSaveFailure.Gone
        429 -> ProfileSaveFailure.TooManyRequests
        else -> ProfileSaveFailure.Generic
    }

    is IOException -> ProfileSaveFailure.Network

    else -> ProfileSaveFailure.Generic
}
