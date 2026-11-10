package io.wid.dearby.entities.profile

import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.api.ApiException
import kotlinx.serialization.Serializable

/** 내 프로필(MyProfile)에서 지금 쓰는 칸만. 나머지 칸은 내 프로필 화면 이슈가 더한다 */
@Serializable
data class MyProfile(val handle: String, val name: String)

@Serializable
private data class CreateProfileBody(val handle: String, val name: String)

@Serializable
private data class HandleAvailability(val available: Boolean, val reason: String? = null)

@Serializable
private data class Identities(val items: List<Identity>)

@Serializable
private data class Identity(val displayName: String? = null)

/** 서버 profile.md의 내 프로필 · 핸들 API(로그인한 사용자용, Bearer를 붙인다) */
class ProfileApi(private val api: ApiClient) {
    /** 내 프로필. 아직 만들지 않았으면(404 PROFILE_NOT_FOUND) null */
    suspend fun myProfile(): MyProfile? = try {
        api.get<MyProfile>("/v1/profiles/me")
    } catch (e: ApiException) {
        if (e.status == 404 && e.code == "PROFILE_NOT_FOUND") null else throw e
    }

    /**
     * 프로필을 만든다. 핸들 규칙에 걸리면 [HandleProblemException], 그 밖의 서버 오류는 [ApiException]이다
     * (409 PROFILE_ALREADY_EXISTS는 다른 기기에서 먼저 만든 것이라 성공처럼 다룬다)
     */
    suspend fun create(handle: String, name: String) {
        try {
            api.post<CreateProfileBody, MyProfile>("/v1/profiles", CreateProfileBody(handle, name))
        } catch (e: ApiException) {
            if (e.status == 409 && e.code == "PROFILE_ALREADY_EXISTS") return
            throw handleProblem(e.code)?.let(::HandleProblemException) ?: e
        }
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
