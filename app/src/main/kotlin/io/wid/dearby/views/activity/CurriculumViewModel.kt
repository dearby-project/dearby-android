package io.wid.dearby.views.activity

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.R
import io.wid.dearby.entities.assignment.Assignment
import io.wid.dearby.entities.assignment.AssignmentApi
import io.wid.dearby.entities.assignment.Chapter
import io.wid.dearby.entities.session.SessionState
import io.wid.dearby.shared.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class CurriculumState(
    val chapters: List<Chapter> = emptyList(),
    val assignments: List<Assignment> = emptyList(),
    val loaded: Boolean = false,
    val sending: Boolean = false,
) {
    val isEmpty: Boolean get() = chapters.isEmpty() && assignments.isEmpty()
}

/**
 * 활동의 챕터와 내 과제(서버 assignment.md, iOS `CurriculumStore`와 같다). 챕터는 누구나, 과제는 확정된 참가자만(아니면 챕터만 보인다).
 * 받지 못하면 그리지 않는다. 내기 · 거두기(`PUT` · `DELETE /v1/assignment-submissions/{id}`)는 서버가 돌려준 과제로 바꾼다
 */
class CurriculumViewModel(
    private val activityId: String,
    private val api: AssignmentApi,
    private val session: StateFlow<SessionState>,
) : ViewModel() {
    private val _state = MutableStateFlow(CurriculumState())
    val state: StateFlow<CurriculumState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            session.distinctUntilChangedBy { it is SessionState.SignedIn }.collect { load() }
        }
    }

    fun refresh() {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val signedIn = session.value is SessionState.SignedIn
        coroutineScope {
            val chapters = async { runCatching { api.chapters(activityId) }.getOrNull() }
            val assignments = async {
                if (signedIn) runCatching { api.mine(activityId) }.getOrNull() else emptyList()
            }
            val c = chapters.await()
            val a = assignments.await()
            _state.update {
                it.copy(
                    chapters = c ?: it.chapters,
                    assignments = a ?: it.assignments,
                    loaded = true,
                )
            }
        }
    }

    /**
     * 낸다([links] · [memo]) 또는 거둔다([withdraw]). 성공하면 null, 실패하면 알릴 문구
     */
    suspend fun send(
        assignmentId: String,
        links: List<String>,
        memo: String?,
        withdraw: Boolean,
    ): Int? {
        _state.update { it.copy(sending = true) }
        return try {
            val updated = if (withdraw) {
                api.withdraw(assignmentId)
            } else {
                api.submit(assignmentId, links, memo)
            }
            _state.update { s ->
                s.copy(assignments = s.assignments.map { if (it.id == updated.id) updated else it })
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failureText(e)
        } finally {
            _state.update { it.copy(sending = false) }
        }
    }

    private companion object {
        @StringRes
        fun failureText(error: Exception): Int = when {
            error is IOException -> R.string.stage_record_failed_network

            error is ApiException && error.code == "ASSIGNMENT_CLOSED" -> R.string.assignment_closed

            error is ApiException && error.code == "ASSIGNMENT_NOT_OPEN" ->
                R.string.assignment_not_open

            error is ApiException && error.code == "NOT_PARTICIPANT" ->
                R.string.assignment_not_participant

            error is ApiException && error.status == 404 -> R.string.assignment_gone

            error is ApiException && error.status == 400 -> R.string.assignment_invalid

            else -> R.string.assignment_failed
        }
    }
}
