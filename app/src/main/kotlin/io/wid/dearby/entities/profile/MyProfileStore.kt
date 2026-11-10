package io.wid.dearby.entities.profile

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** 내 프로필을 보이는 상태. Loading은 보일 내용이 아직 없이 묻는 중(또는 아직 묻기 전)이다 */
sealed interface MyProfileState {
    data object Loading : MyProfileState

    data class Loaded(val profile: MyProfile) : MyProfileState

    /** 아직 프로필을 만들지 않았다(404 PROFILE_NOT_FOUND) */
    data object Missing : MyProfileState

    data object Failed : MyProfileState
}

/** 앞의 저장이 아직 가는 중이다 */
class ProfileUpdateBusyException : IllegalStateException("profile update in flight")

/** 프로필을 아직 불러오지 못했다 */
class ProfileNotLoadedException : IllegalStateException("profile not loaded")

/**
 * 내 프로필 하나를 앱 안에서 나눠 쓴다(내 프로필 탭이 읽고, 처음 프로필 만들기가 있는지 묻는 데 같이 쓴다).
 * 이미 받은 내용이 있으면 다시 묻는 동안 그대로 보이고(깜빡이지 않는다) 묻지 못해도 지우지 않는다.
 * 로그아웃하면 앞 계정의 내용이 남지 않도록 [clear]한다. 그 뒤 늦게 도착한 응답은 버린다
 */
class MyProfileStore(private val profiles: ProfileApi) {
    private val _state = MutableStateFlow<MyProfileState>(MyProfileState.Loading)
    val state: StateFlow<MyProfileState> = _state.asStateFlow()

    private val _updating = MutableStateFlow(false)

    /** 고치는 요청이 가는 중(화면이 입력을 막는다. 한 번에 하나만 보낸다) */
    val updating: StateFlow<Boolean> = _updating.asStateFlow()

    // [clear]하거나 새로 정할 때 올린다. 요청을 보낼 때의 값과 달라졌으면 그 응답은 낡은 것이다
    private var generation = 0

    /**
     * 서버에 묻고 새로 받은 결과를 돌려준다(Loaded · Missing · Failed). 보일 내용이 없으면 묻는 동안 Loading이다.
     * 묻지 못해도 받아 둔 내용(Loaded)은 남는다
     */
    suspend fun load(): MyProfileState {
        val mine = generation
        if (_state.value is MyProfileState.Failed) _state.value = MyProfileState.Loading
        val fresh = try {
            profiles.myProfile()?.let(MyProfileState::Loaded) ?: MyProfileState.Missing
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            MyProfileState.Failed
        }
        val keep = fresh is MyProfileState.Failed && _state.value is MyProfileState.Loaded
        if (mine == generation && !keep) _state.value = fresh
        return fresh
    }

    /** 방금 만들었거나 고친 프로필을 바로 보인다(다시 묻지 않는다) */
    fun replace(profile: MyProfile) {
        generation++
        _state.value = MyProfileState.Loaded(profile)
    }

    /**
     * 프로필을 고친다. [build]가 보내는 순간의 프로필에서 본문을 만든다(앞 저장이 반영된 배열에 얹는다). null이면 보낼 것이 없어
     * 그냥 끝난다. 한 번에 하나만 보내며 이미 가는 중이면 [ProfileUpdateBusyException]이다(화면도 [updating] 동안 입력을 막는다).
     * 서버 오류는 그대로 던진다. 보낸 뒤 호출한 쪽이 사라져(화면 회전) 취소돼도 응답은 반영한다: 서버는 이미 바뀌었다.
     * 응답은 보낼 때와 세대가 같을 때만 반영하고(그 사이 로그아웃했으면 버린다) 반영하면 먼저 시작한 묻기의 낡은 응답을 버리게 된다
     */
    suspend fun update(build: (MyProfile) -> ProfilePatch?) {
        acquire()
        try {
            val current = loaded()
            val patch = build(current) ?: return
            val mine = generation
            withContext(NonCancellable) {
                val updated = profiles.patch(patch)
                if (mine == generation) replace(updated)
            }
        } finally {
            _updating.value = false
        }
    }

    /**
     * 연결한 GitHub · 디스코드의 공개 여부를 바꾼다. 응답이 항목 하나뿐이라 프로필은 서버가 돌려준 값으로 로컬에서 치환한다.
     * 한 번에 하나 · 취소 · 세대 규칙은 [update]와 같다
     */
    suspend fun setPublic(kind: EntryKind, isPublic: Boolean) {
        acquire()
        try {
            loaded()
            val mine = generation
            withContext(NonCancellable) {
                val saved = profiles.setConnectedPublic(kind, isPublic)
                val now = (_state.value as? MyProfileState.Loaded)?.profile
                if (mine == generation && now != null) {
                    replace(ProfileEditing.settingPublic(now, kind, saved))
                }
            }
        } finally {
            _updating.value = false
        }
    }

    private fun acquire() {
        if (!_updating.compareAndSet(false, true)) throw ProfileUpdateBusyException()
    }

    // 잠금을 쥔 뒤에 읽는다. 프로필이 없으면 잠금은 부른 쪽의 finally가 푼다
    private fun loaded(): MyProfile =
        (_state.value as? MyProfileState.Loaded)?.profile ?: throw ProfileNotLoadedException()

    fun clear() {
        generation++
        _state.value = MyProfileState.Loading
    }
}
