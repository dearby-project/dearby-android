package io.wid.dearby.entities.block

import io.wid.dearby.entities.profile.isHandleFormat
import io.wid.dearby.shared.api.ApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

// 회원 차단(서버 block.md, 계약 02 "QR 교환"의 "차단한 상대와는 교환되지 않습니다", "참가자 목록에서 공유"의
// "신고 · 차단한 상대에게는 내 카드가 보이지 않습니다")

/** 내가 차단한 사람. [name]은 닉네임(비면 핸들), [blockedAt]은 UTC */
@Serializable
data class BlockedUser(
    val handle: String,
    val name: String,
    val imageUrl: String? = null,
    val blockedAt: String? = null,
)

@Serializable
private data class BlockedList(val items: List<BlockedUser> = emptyList())

/**
 * `GET /v1/blocks/me`(최근에 차단한 순, 쪽 없음), `PUT · DELETE /v1/blocks/{handle}`. 차단하기는 이미 차단했어도 200,
 * 풀기는 차단하지 않았어도 204다. 상대에게 알리지 않는다
 */
class BlockApi(private val api: ApiClient) {
    suspend fun list(): List<BlockedUser> = api.get<BlockedList>("/v1/blocks/me").items

    suspend fun block(handle: String): BlockedUser = api.put("/v1/blocks/${path(handle)}")

    suspend fun unblock(handle: String) = api.delete("/v1/blocks/${path(handle)}")

    // 핸들은 링크 · 목록에서 온 값이라 경로 조각에 `/` 등이 들어가지 않게 형식을 본다
    private fun path(handle: String): String {
        val normalized = handle.lowercase()
        require(isHandleFormat(normalized))
        return normalized
    }
}

sealed interface BlocksState {
    data object Loading : BlocksState

    data class Loaded(val items: List<BlockedUser>) : BlocksState

    data object Failed : BlocksState
}

/**
 * 내 차단 목록을 앱 안에서 나눠 쓰고 프로필 신고도 보낸다(설정의 "차단한 사람"과 프로필 · 받은 명함 · 참가자 목록의 메뉴가 "차단하기"와 "차단 풀기"를 가른다).
 * 이미 받은 목록은 다시 묻는 동안 그대로 보이고, 차단 · 풀기는 성공하면 목록에 바로 반영한다.
 * 로그아웃하면 [clear]하고 그 뒤 늦게 도착한 응답은 버린다
 */
class BlockStore(private val api: BlockApi, private val reports: ReportApi) {
    private val _state = MutableStateFlow<BlocksState>(BlocksState.Loading)
    val state: StateFlow<BlocksState> = _state.asStateFlow()

    private var generation = 0

    /** 서버에 다시 묻는다. 목록을 새로 받았으면 true */
    suspend fun load(): Boolean {
        val mine = generation
        if (_state.value is BlocksState.Failed) _state.value = BlocksState.Loading
        val items = try {
            api.list()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (mine != generation) return false
        if (items != null) {
            _state.value = BlocksState.Loaded(items)
        } else if (_state.value !is BlocksState.Loaded) {
            _state.value = BlocksState.Failed
        }
        return items != null
    }

    /** 아직 목록을 받지 않았으면 받는다(메뉴를 그리기 전에) */
    suspend fun ensureLoaded() {
        if (_state.value !is BlocksState.Loaded) load()
    }

    /** 차단하고 목록 맨 앞에 둔다. 서버 오류는 그대로 던진다 */
    suspend fun block(handle: String): BlockedUser {
        val mine = generation
        val blocked = api.block(handle)
        val now = _state.value
        if (mine == generation && now is BlocksState.Loaded) {
            _state.value = BlocksState.Loaded(
                listOf(blocked) + now.items.filterNot { it.handle.equals(blocked.handle, true) },
            )
        }
        return blocked
    }

    /** 차단을 풀고 목록에서 뺀다. 서버 오류는 그대로 던진다 */
    suspend fun unblock(handle: String) {
        val mine = generation
        api.unblock(handle)
        val now = _state.value
        if (mine == generation && now is BlocksState.Loaded) {
            _state.value =
                BlocksState.Loaded(now.items.filterNot { it.handle.equals(handle, true) })
        }
    }

    /** 프로필을 신고한다(차단과 따로다). 서버 오류는 그대로 던진다 */
    suspend fun report(handle: String, reason: ReportReason, detail: String?) =
        reports.reportProfile(handle, reason, detail)

    /** 받은 팀 초대 · 합류 요청의 메시지를 신고한다. 서버 오류는 그대로 던진다 */
    suspend fun reportInvitation(invitationId: String, reason: ReportReason, detail: String?) =
        reports.reportTeamInvitation(invitationId, reason, detail)

    fun clear() {
        generation++
        _state.value = BlocksState.Loading
    }
}
