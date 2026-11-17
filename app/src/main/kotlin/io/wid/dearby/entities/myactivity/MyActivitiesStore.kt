package io.wid.dearby.entities.myactivity

import io.wid.dearby.entities.activity.ActivityFailure
import io.wid.dearby.entities.activity.ActivityFeedState
import io.wid.dearby.entities.activity.toActivityFailure
import io.wid.dearby.entities.assignment.AssignmentApi
import io.wid.dearby.shared.lib.SeoulZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

/** 홈의 내 활동 묶음을 보이는 상태. [phase]는 공개 목록과 같은 단계라 홈이 세 묶음을 같은 방식으로 그린다 */
data class MyActivitiesState(
    val phase: ActivityFeedState.Phase = ActivityFeedState.Phase.Idle,
    val items: List<MyActivity> = emptyList(),
    /** 처음 받기가 실패했을 때의 까닭([phase]가 Failed일 때만) */
    val failure: ActivityFailure? = null,
    /** 참가 중 카드의 과제 줄(활동 id별). 과제가 없거나 아직 받지 못한 활동은 없다 */
    val tasks: Map<String, ActivityTasks> = emptyMap(),
)

/**
 * 홈의 내 활동 묶음. 한 쪽(5건)만 받는다. 홈이 보일 때마다 다시 받아 상세에서 바꾼 참여가 바로 맞는다.
 * 새로 고침이 실패해도 보이던 목록은 그대로 두고, 로그아웃하면 [clear]로 비운다.
 * 로그아웃 뒤에 늦게 오는 답이 상태를 되살리지 않게 세대 번호로 맞춘다. 상태는 [scope]의 한 스레드(메인)에서만 건드린다
 */
class MyActivitiesStore(
    private val api: MyActivityApi,
    private val scope: CoroutineScope,
    private val assignments: AssignmentApi? = null,
) {
    private val _state = MutableStateFlow(MyActivitiesState())
    val state: StateFlow<MyActivitiesState> = _state.asStateFlow()

    private var generation = 0

    /** 다시 받는다. 실패했으면 false. 부른 쪽이 취소돼도 요청과 반영은 끝까지 간다 */
    suspend fun refresh(): Boolean {
        generation++
        val started = generation
        _state.update {
            if (it.phase !=
                ActivityFeedState.Phase.Loaded
            ) {
                it.copy(phase = ActivityFeedState.Phase.Loading)
            } else {
                it
            }
        }
        return scope.async {
            val result = try {
                Result.success(api.forHome())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            if (started != generation) return@async true
            result.fold(
                onSuccess = { page ->
                    _state.value = MyActivitiesState(
                        phase = ActivityFeedState.Phase.Loaded,
                        // 홈은 활동으로만 그린다(개인 기록은 참여 이력 · 프로필에서 본다)
                        items = page.activities,
                        tasks = _state.value.tasks,
                    )
                    loadTasks(page.activities, started)
                    true
                },
                onFailure = { error ->
                    _state.update {
                        if (it.items.isEmpty()) {
                            it.copy(
                                phase = ActivityFeedState.Phase.Failed,
                                failure = error.toActivityFailure(),
                            )
                        } else {
                            it
                        }
                    }
                    false
                },
            )
        }.await()
    }

    // 참가 중(참여 중 · 대기 중) 카드마다 과제 줄을 받는다. 과제가 없는 활동(이벤트 · 수집한 활동 · 챕터 없음)은 줄이 없다.
    // 실패해도 카드는 다음 일정 줄로 그린다
    private fun loadTasks(items: List<MyActivity>, started: Int) {
        val api = assignments ?: return
        val targets = items.filter {
            it.status == MyActivityStatus.Participating || it.status == MyActivityStatus.Waiting
        }.take(TASK_LOOKUPS)
        if (targets.isEmpty()) return
        scope.launch {
            val now = Instant.now()
            val today = now.atZone(SeoulZone).toLocalDate()
            val found = targets.mapNotNull { item ->
                try {
                    val list = api.mine(item.activityId)
                    if (list.isEmpty()) return@mapNotNull null
                    val chapters = try {
                        api.chapters(item.activityId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyList()
                    }
                    ActivityTasks.of(list, chapters, today, now)?.let { item.activityId to it }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }.toMap()
            if (started == generation) _state.update { it.copy(tasks = found) }
        }
    }

    private companion object {
        const val TASK_LOOKUPS = 6
    }

    /** 선발 단계에 본인 결과를 남기고 목록을 다시 받는다. 실패하면 false(상세에서 다시 남길 수 있다) */
    suspend fun recordStage(scheduleId: String, optionId: String): Boolean = try {
        api.recordStage(scheduleId, optionId)
        refresh()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    /** 로그아웃: 앞 계정의 내 활동이 남지 않게 비운다 */
    fun clear() {
        generation++
        _state.value = MyActivitiesState()
    }
}
