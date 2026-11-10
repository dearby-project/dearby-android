package io.wid.dearby.entities.profile

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 내 프로필을 보이는 상태. Loading은 보일 내용이 아직 없이 묻는 중(또는 아직 묻기 전)이다 */
sealed interface MyProfileState {
    data object Loading : MyProfileState

    data class Loaded(val profile: MyProfile) : MyProfileState

    /** 아직 프로필을 만들지 않았다(404 PROFILE_NOT_FOUND) */
    data object Missing : MyProfileState

    data object Failed : MyProfileState
}

/**
 * 내 프로필 하나를 앱 안에서 나눠 쓴다(내 프로필 탭이 읽고, 처음 프로필 만들기가 있는지 묻는 데 같이 쓴다).
 * 이미 받은 내용이 있으면 다시 묻는 동안 그대로 보이고(깜빡이지 않는다) 묻지 못해도 지우지 않는다.
 * 로그아웃하면 앞 계정의 내용이 남지 않도록 [clear]한다. 그 뒤 늦게 도착한 응답은 버린다
 */
class MyProfileStore(private val profiles: ProfileApi) {
    private val _state = MutableStateFlow<MyProfileState>(MyProfileState.Loading)
    val state: StateFlow<MyProfileState> = _state.asStateFlow()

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

    fun clear() {
        generation++
        _state.value = MyProfileState.Loading
    }
}
