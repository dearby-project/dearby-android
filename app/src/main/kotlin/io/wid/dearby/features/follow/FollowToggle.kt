package io.wid.dearby.features.follow

import io.wid.dearby.entities.follow.FollowResult
import io.wid.dearby.shared.lib.DetailState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow

/** 팔로우 단추를 누른 결과 */
enum class FollowOutcome {
    Done,

    /** 로그인하지 않았다(시트를 닫았거나 쓸 수 있는 제공자가 없다). 알리지 않는다 */
    NotSignedIn,

    /** 팔로우하지 못했다(로그인 뒤 머리를 다시 받지 못한 경우 포함). 원래대로 되돌렸다 */
    FollowFailed,

    /** 팔로우를 취소하지 못했다. 원래대로 되돌렸다 */
    UnfollowFailed,
}

/** 조직 · 프로그램 한 건이 지닌 팔로우 칸 */
data class FollowFields(val followerCount: Int, val following: Boolean?)

/**
 * 조직 · 시리즈 화면의 팔로우 단추(계약 "팔로우"): 누르면 바로 바뀌고 실패하면 되돌린다.
 * 로그인하지 않았으면(`following`이 null) 로그인 시트를 올리고, 로그인하면 한 건을 다시 받아 팔로우 중이 아닐 때만 팔로우한다
 * (이미 팔로우 중이던 사람의 로그인이 팔로우를 취소하지 않게). 팔로우하면 `PUT`의 팔로워 수로, 취소하면 하나 줄여 보인다
 */
suspend fun <T : Any> MutableStateFlow<DetailState<T>>.toggleFollow(
    requireSignIn: suspend () -> Boolean,
    reload: suspend () -> T,
    fields: (T) -> FollowFields,
    withFields: (T, FollowFields) -> T,
    follow: suspend () -> FollowResult,
    unfollow: suspend () -> Unit,
): FollowOutcome {
    val first = (value as? DetailState.Loaded)?.value ?: return FollowOutcome.FollowFailed
    var current = first
    if (fields(current).following == null) {
        if (!requireSignIn()) return FollowOutcome.NotSignedIn
        current = try {
            reload().also { value = DetailState.Loaded(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return FollowOutcome.FollowFailed
        }
        // 로그인하기 전에 이미 팔로우하고 있었다: 이미 원하는 상태다
        if (fields(current).following == true) return FollowOutcome.Done
    }
    val before = fields(current)
    val wasFollowing = before.following == true
    val optimistic = if (wasFollowing) {
        FollowFields((before.followerCount - 1).coerceAtLeast(0), false)
    } else {
        FollowFields(before.followerCount + 1, true)
    }
    value = DetailState.Loaded(withFields(current, optimistic))
    return try {
        if (wasFollowing) {
            unfollow()
        } else {
            val result = follow()
            value =
                DetailState.Loaded(withFields(current, FollowFields(result.followerCount, true)))
        }
        FollowOutcome.Done
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        value = DetailState.Loaded(withFields(current, before))
        if (wasFollowing) FollowOutcome.UnfollowFailed else FollowOutcome.FollowFailed
    }
}
