package io.wid.dearby.features.follow

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivitySummary
import io.wid.dearby.entities.activity.RecruitmentStatus
import io.wid.dearby.entities.follow.FollowApi
import io.wid.dearby.entities.follow.FollowStore
import io.wid.dearby.entities.follow.FollowsState
import io.wid.dearby.shared.lib.isUuid
import io.wid.dearby.shared.ui.DearbyMintButton
import io.wid.dearby.shared.ui.DearbySpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 발견 목록의 지난 시리즈 줄에 붙는 "시리즈 팔로우"(계약 "한 줄의 단위", 맞춤 대기열의 모집 마감 카드와 같은 말 · 같은 서버 호출):
 * 팔로우하면 다음 기수가 열릴 때 알림을 받는다. 내가 팔로우한 시리즈는 앱 범위의 [FollowStore]에서 읽고(로그인하면 앱이 받아 둔다),
 * 누른 직후에는 서버 답을 기다리지 않고 바로 바꿔 보인다(실패하면 되돌린다). 로그아웃 상태면 로그인 시트부터 올린다
 */
class SeriesFollowController(
    private val api: FollowApi,
    private val store: FollowStore,
    private val requireSignIn: suspend () -> Boolean,
    private val scope: CoroutineScope,
) {
    // 누른 직후의 보이는 상태(시리즈 id → 팔로우했는지). 서버 목록을 다시 받으면 비운다
    private val overrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val _busy = MutableStateFlow<Set<String>>(emptySet())

    /** 보내는 중인 시리즈(그동안 다시 누르지 못한다) */
    val busy: StateFlow<Set<String>> = _busy.asStateFlow()

    /** 내가 팔로우한 시리즈 id. 로그아웃했거나 아직 받지 못했으면 비어 있다 */
    val followed: StateFlow<Set<String>> = combine(store.state, overrides) { state, over ->
        val base = (state as? FollowsState.Loaded)?.follows?.programs
            ?.mapTo(HashSet()) { it.program.id }.orEmpty()
        base.filterNot { over[it] == false }.toSet() + over.filterValues { it }.keys
    }.stateIn(scope, SharingStarted.Eagerly, emptySet())

    init {
        // 서버 목록이 새로 오거나 비워지면(받기 · 로그아웃 · 다른 화면의 팔로우 취소) 눌러 둔 상태는 목록이 대신한다
        scope.launch { store.state.drop(1).collect { overrides.value = emptyMap() } }
    }

    /** 로그인했을 때: 내 팔로우 목록을 받는다 */
    fun load() {
        scope.launch { store.load() }
    }

    /** 시리즈 팔로우를 걸거나 푼다. 같은 시리즈를 겹쳐 누르면 무시한다 */
    suspend fun toggle(programId: String): FollowOutcome {
        if (!isUuid(programId) || programId in _busy.value) return FollowOutcome.Done
        _busy.update { it + programId }
        try {
            if (!requireSignIn()) return FollowOutcome.NotSignedIn
            // 로그인한 직후라 목록을 아직 못 받았으면 받아서 이미 팔로우 중인지 본다(이미 팔로우 중인 사람의 로그인이 팔로우를 풀지 않게)
            if (store.state.value !is FollowsState.Loaded) store.load()
            val wasFollowing = programId in followed.value
            overrides.update { it + (programId to !wasFollowing) }
            return try {
                if (wasFollowing) api.unfollowProgram(programId) else api.followProgram(programId)
                FollowOutcome.Done
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                overrides.update { it - programId }
                if (wasFollowing) FollowOutcome.UnfollowFailed else FollowOutcome.FollowFailed
            }
        } finally {
            _busy.update { it - programId }
        }
    }
}

/** 화면이 알릴 말(됐거나 로그인하지 않았으면 없다) */
fun FollowOutcome.messageRes(): Int? = when (this) {
    FollowOutcome.Done, FollowOutcome.NotSignedIn -> null
    FollowOutcome.FollowFailed -> R.string.follow_failed
    FollowOutcome.UnfollowFailed -> R.string.unfollow_failed
}

/**
 * 지난 시리즈 줄의 "시리즈 팔로우" 단추(작은 캡슐, 맞춤 대기열의 모집 마감 카드와 같은 말): 걸지 않았으면 바탕색 면에 `+ 시리즈 팔로우`,
 * 걸었으면 민트 면에 `✓ 팔로잉`. 면 색 · 아이콘 · 글이 함께 바뀐다(색만으로 알리지 않는다). 화면 읽기는 이름 · 다음 기수 알림 안내 · 켜짐 여부를 읽는다
 */
@Composable
fun SeriesFollowButton(
    followed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val name = stringResource(R.string.queue_program_follow_off) + ", " +
        stringResource(R.string.series_follow_hint)
    val state =
        stringResource(if (followed) R.string.queue_toggle_on else R.string.queue_toggle_off)
    DearbyMintButton(
        onClick = onClick,
        modifier = modifier.clearAndSetSemantics {
            contentDescription = name
            stateDescription = state
            role = Role.Button
            if (enabled) {
                onClick {
                    onClick()
                    true
                }
            }
        },
        enabled = enabled,
        mint = followed,
    ) {
        Icon(
            if (followed) Icons.Outlined.Check else Icons.Outlined.Add,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(
                if (followed) {
                    R.string.queue_program_follow_on
                } else {
                    R.string.queue_program_follow_off
                },
            ),
        )
    }
}

// 지난 시리즈 줄 아래의 "시리즈 팔로우" 단추(다음 기수가 열리면 알림). 글 열의 왼쪽 선에 맞춘다
@Composable
fun SeriesFollowRow(
    activity: ActivitySummary,
    followed: Boolean,
    busy: Boolean,
    onToggle: () -> Unit,
) {
    if (activity.recruitmentStatus != RecruitmentStatus.Closed) return
    Row(Modifier.padding(start = DearbySpacing.gutter + 76.dp, bottom = 6.dp)) {
        SeriesFollowButton(followed = followed, onClick = onToggle, enabled = !busy)
    }
}
