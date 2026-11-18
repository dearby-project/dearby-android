package io.wid.dearby.entities.follow

import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.program.Program
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.lib.isUuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

// 조직 · 시리즈(서버의 프로그램) 팔로우(서버 follow.md, 계약 02 "팔로우"). 누가 팔로우했는지는 아무에게도 보이지 않고 수만 보인다

/** `PUT`의 응답: 팔로워 수와 내가 팔로우한 상태(늘 true) */
@Serializable
data class FollowResult(val followerCount: Int, val following: Boolean = true)

/** 내가 팔로우한 조직 하나. [followedAt]은 팔로우한 시각이다 */
@Serializable
data class FollowedOrganization(val organization: Organization, val followedAt: String? = null)

/** 내가 팔로우한 시리즈(프로그램) 하나 */
@Serializable
data class FollowedProgram(val program: Program, val followedAt: String? = null)

/** `GET /v1/follows/me`: 각각 팔로우한 최근 순, 쪽 없이 전부 */
@Serializable
data class MyFollows(
    val organizations: List<FollowedOrganization> = emptyList(),
    val programs: List<FollowedProgram> = emptyList(),
)

/**
 * `PUT · DELETE /v1/organization-follows/{id}` · `/v1/program-follows/{id}`와 `GET /v1/follows/me`(모두 로그인).
 * `PUT`은 이미 팔로우했어도 200, `DELETE`는 하지 않았어도 204다. id는 링크 · 목록에서 온 값이라 UUID 모양만 받는다
 */
class FollowApi(private val api: ApiClient) {
    suspend fun followOrganization(id: String): FollowResult {
        require(isUuid(id))
        return api.put("/v1/organization-follows/$id")
    }

    suspend fun unfollowOrganization(id: String) {
        require(isUuid(id))
        api.delete("/v1/organization-follows/$id")
    }

    suspend fun followProgram(id: String): FollowResult {
        require(isUuid(id))
        return api.put("/v1/program-follows/$id")
    }

    suspend fun unfollowProgram(id: String) {
        require(isUuid(id))
        api.delete("/v1/program-follows/$id")
    }

    suspend fun mine(): MyFollows = api.get("/v1/follows/me")
}

sealed interface FollowsState {
    data object Loading : FollowsState

    data class Loaded(val follows: MyFollows) : FollowsState

    data object Failed : FollowsState
}

/**
 * 내 팔로우 목록을 앱 안에서 나눠 쓴다(설정 › 팔로우한 곳). 받은 목록은 다시 묻는 동안 그대로 보이고, 팔로우 취소는 바로 목록에서 빼고
 * 실패하면 제자리에 되돌린다. 로그아웃하면 [clear]하고 그 뒤 늦게 도착한 응답은 버린다
 */
class FollowStore(private val api: FollowApi) {
    private val _state = MutableStateFlow<FollowsState>(FollowsState.Loading)
    val state: StateFlow<FollowsState> = _state.asStateFlow()

    private var generation = 0

    suspend fun load() {
        val mine = generation
        if (_state.value is FollowsState.Failed) _state.value = FollowsState.Loading
        val follows = try {
            api.mine()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (mine != generation) return
        if (follows != null) {
            _state.value = FollowsState.Loaded(follows)
        } else if (_state.value !is FollowsState.Loaded) {
            _state.value = FollowsState.Failed
        }
    }

    /** 조직 팔로우를 취소한다. 목록에서 먼저 빼고 실패하면 되돌린다. 됐으면 true */
    suspend fun unfollowOrganization(id: String): Boolean = unfollow(
        remove = {
            it.copy(organizations = it.organizations.filterNot { f -> f.organization.id == id })
        },
        send = { api.unfollowOrganization(id) },
    )

    /** 시리즈 팔로우를 취소한다. 목록에서 먼저 빼고 실패하면 되돌린다. 됐으면 true */
    suspend fun unfollowProgram(id: String): Boolean = unfollow(
        remove = { it.copy(programs = it.programs.filterNot { f -> f.program.id == id }) },
        send = { api.unfollowProgram(id) },
    )

    /** 조직 팔로우 취소를 되돌린다(되돌리기 스낵바): 다시 팔로우하고 목록을 새로 받는다. 됐으면 true */
    suspend fun refollowOrganization(id: String): Boolean = refollow { api.followOrganization(id) }

    /** 시리즈 팔로우 취소를 되돌린다. 됐으면 true */
    suspend fun refollowProgram(id: String): Boolean = refollow { api.followProgram(id) }

    private suspend fun refollow(send: suspend () -> Unit): Boolean {
        try {
            send()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return false
        }
        load()
        return true
    }

    private suspend fun unfollow(
        remove: (MyFollows) -> MyFollows,
        send: suspend () -> Unit,
    ): Boolean {
        val mine = generation
        val before = (_state.value as? FollowsState.Loaded)?.follows ?: return false
        _state.value = FollowsState.Loaded(remove(before))
        return try {
            send()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 그 사이 로그아웃했으면 되돌리지 않는다(앞 계정의 목록이 남지 않게)
            if (mine == generation) _state.value = FollowsState.Loaded(before)
            false
        }
    }

    /** 로그아웃: 앞 계정의 목록이 남지 않게 비우고 늦게 오는 응답을 버린다 */
    fun clear() {
        generation++
        _state.value = FollowsState.Loading
    }
}
