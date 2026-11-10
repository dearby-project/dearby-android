package io.wid.dearby.entities.profile

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.api.ApiException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class CreateProfileBody(val handle: String, val name: String)

@Serializable
private data class ChangeHandleBody(val handle: String)

// 기본값을 주지 않는다: false가 기본값과 같아 본문에서 빠지면 서버가 400("public이 빠짐")으로 답한다
@Serializable
private data class PublicBody(@SerialName("public") val isPublic: Boolean)

@Serializable
private data class HandleAvailability(val available: Boolean, val reason: String? = null)

@Serializable
private data class Identities(val items: List<Identity>)

@Serializable
private data class Identity(val displayName: String? = null)

/** 서버 profile.md의 프로필 API. 내 프로필 · 핸들 확인은 로그인한 사용자용(Bearer를 붙인다), 다른 사람 프로필은 열린 경로다 */
class ProfileApi(private val api: ApiClient) {
    /** 내 프로필. 아직 만들지 않았으면(404 PROFILE_NOT_FOUND) null */
    suspend fun myProfile(): MyProfile? = try {
        api.get<MyProfile>("/v1/profiles/me")
    } catch (e: ApiException) {
        if (e.status == 404 && e.code == "PROFILE_NOT_FOUND") null else throw e
    }

    /**
     * 다른 사람의 공개용 프로필(교환 전, 주인이 공개로 켠 항목만). 그 핸들의 프로필이 없으면(404 PROFILE_NOT_FOUND) null.
     * 열린 경로라 Bearer를 붙이지 않는다: 서버는 만료된 Bearer가 있으면 열린 경로도 401로 막는다.
     * 형식에 맞지 않는 핸들은 요청 없이 null이다(그래야 경로 조각에 `/` 등이 들어가지 않는다). 핸들은 대소문자를 가리지 않는다
     */
    suspend fun publicProfile(handle: String): PublicProfile? {
        val normalized = handle.lowercase()
        // `handle`은 예약어라 프로필이 없다(그 경로는 핸들 확인 주소의 앞부분이다)
        if (!isHandleFormat(normalized) || normalized == "handle") return null
        return try {
            api.get<PublicProfile>("/v1/profiles/$normalized", authenticated = false)
        } catch (e: ApiException) {
            if (e.status == 404 && e.code == "PROFILE_NOT_FOUND") null else throw e
        }
    }

    /**
     * 프로필을 만들어 돌려준다. 핸들 규칙에 걸리면 [HandleProblemException], 그 밖의 서버 오류는 [ApiException]이다
     * (409 PROFILE_ALREADY_EXISTS는 다른 기기에서 먼저 만든 것이라 성공처럼 다루고 null을 돌려준다)
     */
    suspend fun create(handle: String, name: String): MyProfile? {
        try {
            return api.post<CreateProfileBody, MyProfile>(
                "/v1/profiles",
                CreateProfileBody(handle, name),
            )
        } catch (e: ApiException) {
            if (e.status == 409 && e.code == "PROFILE_ALREADY_EXISTS") return null
            throw handleProblem(e.code)?.let(::HandleProblemException) ?: e
        }
    }

    /**
     * 핸들을 바꿔 고친 프로필을 돌려준다(서버 profile.md "핸들 바꾸기", 옛 핸들은 바로 풀린다).
     * 핸들 규칙에 걸리면 [HandleProblemException], 그 밖의 서버 오류는 [ApiException]이다
     */
    suspend fun changeHandle(handle: String): MyProfile {
        try {
            return api.patch<ChangeHandleBody, MyProfile>(
                "/v1/profiles/me",
                ChangeHandleBody(handle),
            )
        } catch (e: ApiException) {
            throw handleProblem(e.code)?.let(::HandleProblemException) ?: e
        }
    }

    /**
     * 프로필을 고친다(서버 profile.md "고치기"). 보낸 칸만 바뀌고 고친 프로필을 돌려준다.
     * 규칙에 걸리면 400의 `detail`이 실린 [ApiException]이다
     */
    suspend fun patch(patch: ProfilePatch): MyProfile =
        api.patch<ProfilePatch, MyProfile>("/v1/profiles/me", patch)

    /**
     * 연결해서 넣는 GitHub(`PATCH /v1/social-links/github`) · 디스코드(`PATCH /v1/contacts/discord`)의 공개 여부를 바꾸고
     * 서버가 돌려준 공개 여부를 돌려준다(응답이 프로필이 아니라 항목 하나다). 연결이 없으면 404
     */
    suspend fun setConnectedPublic(kind: EntryKind, isPublic: Boolean): Boolean = when (kind) {
        EntryKind.Github -> api.patch<PublicBody, SocialLink>(
            "/v1/social-links/github",
            PublicBody(isPublic),
        ).isPublic

        EntryKind.Discord -> api.patch<PublicBody, Contact>(
            "/v1/contacts/discord",
            PublicBody(isPublic),
        ).isPublic

        else -> throw IllegalArgumentException("not a connected kind")
    }

    /** 핸들을 쓸 수 있는지. 형식에 맞는 핸들만 넘긴다(그래야 경로 조각에 `/` 등이 들어가지 않는다) */
    suspend fun checkHandle(handle: String): HandleCheck {
        require(isHandleFormat(handle))
        val result = api.get<HandleAvailability>("/v1/profiles/handle/$handle")
        return if (result.available) {
            HandleCheck.Available
        } else {
            handleProblem(result.reason)
                ?: HandleCheck.Failed
        }
    }

    /** 이름 칸을 미리 채울 값: 연결된 로그인의 첫 이름(profile.md "만들기"). 없으면 null */
    suspend fun suggestedName(): String? = api.get<Identities>("/v1/identities/me").items
        .firstNotNullOfOrNull { it.displayName?.trim()?.takeIf(String::isNotEmpty) }
}

class HandleProblemException(val check: HandleCheck) : Exception(check.name)
