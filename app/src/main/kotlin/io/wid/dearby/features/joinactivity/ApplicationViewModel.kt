package io.wid.dearby.features.joinactivity

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.wid.dearby.R
import io.wid.dearby.entities.activity.Activity
import io.wid.dearby.entities.activity.TRACK_MODE_APPLY
import io.wid.dearby.entities.application.ApplicationAnswer
import io.wid.dearby.entities.application.ApplicationApi
import io.wid.dearby.entities.application.ApplicationQuestion
import io.wid.dearby.entities.application.MyApplication
import io.wid.dearby.entities.application.QuestionKind
import io.wid.dearby.entities.myactivity.ApprovalStatus
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.entities.team.ui.teamFailureText
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.takeCodePoints
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** 신청 시트를 무엇으로 열었나 */
enum class ApplicationMode {
    /** 처음 신청(거절된 뒤 다시 신청 포함): 트랙과 지원서 */
    Apply,

    /** 모집 마감 전 트랙 바꾸기(계약 02 "지원할 때 고른 트랙은 모집 마감 전까지 지원자가 바꿀 수 있습니다"): 트랙만 */
    Tracks,

    /** 대기 중인 신청의 답 고치기: 지원서만 */
    Answers,
}

/** 답 칸 하나의 초안 */
data class AnswerDraft(val text: String = "", val choices: List<String> = emptyList())

/** 신청이 끝나고 화면이 한 번 알릴 말 */
enum class ApplicationDone {
    Applied,
    Confirmed,
    TracksChanged,
    AnswersChanged,
    TeamApplied,
    TeamChanged,
}

/**
 * 신청 시트의 지원 방식 묶음(서버 team.md "팀으로 지원하기"): 내가 팀장인 지원 전 팀. [allowsIndividual]이면 `혼자 지원`도 고를 수 있다
 * (개인 또는 팀을 받는 활동). 팀으로 지원하면 팀원마다 신청이 생기고 고른 트랙과 답이 팀원 모두에게 간다
 */
data class TeamApplyOption(
    val name: String,
    val memberCount: Int,
    val minMembers: Int?,
    val maxMembers: Int?,
    val allowsIndividual: Boolean,
) {
    val validSize: Boolean
        get() = (minMembers?.let { memberCount >= it } ?: true) &&
            (maxMembers?.let { memberCount <= it } ?: true)
}

data class ApplicationUiState(
    /** 열린 시트. 닫혀 있으면 null */
    val mode: ApplicationMode? = null,
    /** 지원서 질문. 아직 받지 않았으면 null */
    val questions: List<ApplicationQuestion>? = null,
    val questionsFailed: Boolean = false,
    /** 구분 id → 고른 트랙 id("지원할 때 고름" 구분만) */
    val tracks: Map<String, String> = emptyMap(),
    val drafts: Map<String, AnswerDraft> = emptyMap(),
    val sending: Boolean = false,
    /** 409 `TRACK_FULL`로 정원이 찬 것을 안 트랙(고를 수 없게 한다) */
    val fullTrackIds: Set<String> = emptySet(),
    /** 시트 아래 한 줄 */
    @StringRes val error: Int? = null,
    val errorArg: String? = null,
    /** 서버가 준 문장(그 밖의 400 · 409) */
    val errorDetail: String? = null,
    /** 질문 id → 그 칸 아래 한 줄 */
    val fieldErrors: Map<String, Int> = emptyMap(),
    /** 칸을 비웠거나 고르지 않은 것을 보이기 시작했다(신청을 한 번 누른 뒤) */
    val showMissing: Boolean = false,
    val done: ApplicationDone? = null,
    /** "내 지원서" 시트에 보이는 내 신청. 열려 있지 않으면 null */
    val mine: MyApplication? = null,
    val mineOpen: Boolean = false,
    val mineFailed: Boolean = false,
    /** 팀장인 지원 전 팀(지원 방식 묶음). 없으면 null */
    val team: TeamApplyOption? = null,
    /** 팀으로 보낸다(팀으로 지원하거나 팀으로 낸 신청을 팀장이 바꿈) */
    val asTeam: Boolean = false,
)

/**
 * 앱 참여 신청(서버 participation.md "앱 참여 신청" · "지원서 질문과 답변", 웹 docs/flows/hosting.md "회차 상세와 참여" · "지원서 질문"):
 * 신청 시트의 트랙 고르기("지원할 때 고름" 구분마다 하나, 트랙 정원), 지원서 답, 보내기와 오류, 내 지원서 보기.
 * 신청 응답(내 활동)은 [onRecord]로 상세에 넘긴다. 질문은 시트를 열 때 받는다(받는 동안은 시트를 열지 않는다: 질문 없이 열면 필수 답이 빠진다).
 * 팀으로 지원하기(서버 team.md)는 이 시트에 이어 붙인다
 */
class ApplicationViewModel(private val activityId: String, private val api: ApplicationApi) :
    ViewModel() {
    private val _state = MutableStateFlow(ApplicationUiState())
    val state: StateFlow<ApplicationUiState> = _state.asStateFlow()

    /**
     * 시트를 연다. [record]가 있으면 그 트랙을, 낸 답이 있으면 그 답을 미리 채운다(거절 뒤 다시 신청 · 답 고치기)
     */
    fun open(
        mode: ApplicationMode,
        activity: Activity,
        record: MyActivity?,
        team: TeamApplyOption? = null,
        asTeam: Boolean = false,
    ) {
        val prefill = activity.trackGroups.filter { it.mode == TRACK_MODE_APPLY }
            .mapNotNull { group ->
                group.tracks.firstOrNull { it.id in record?.trackIds.orEmpty() }
                    ?.let { group.id to it.id }
            }.toMap()
        _state.update {
            it.copy(
                mode = mode,
                team = team,
                asTeam = asTeam,
                // 기록이 없으면(처음 신청) 닫기 전에 고른 것을 그대로 둔다
                tracks = prefill.ifEmpty { it.tracks },
                error = null,
                errorDetail = null,
                fieldErrors = emptyMap(),
                showMissing = false,
            )
        }
        if (mode == ApplicationMode.Tracks) return
        viewModelScope.launch {
            if (_state.value.questions == null) loadQuestions()
            // 거절 뒤 다시 신청 · 답 고치기는 낸 답을 채운다
            if (record?.approvalStatus != null) {
                val mine = runCatching { api.mine(activityId) }
                    .getOrElse { if (it is CancellationException) throw it else null }
                mine?.let { m ->
                    _state.update { s ->
                        s.copy(
                            drafts = m.answers.associate { a ->
                                a.questionId to AnswerDraft(a.text.orEmpty(), a.choices)
                            },
                        )
                    }
                }
            }
        }
    }

    fun close() = _state.update { it.copy(mode = null, sending = false) }

    private suspend fun loadQuestions() {
        _state.update { it.copy(questionsFailed = false) }
        try {
            val questions = api.questions(activityId)
            _state.update { it.copy(questions = questions) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _state.update { it.copy(questionsFailed = true) }
        }
    }

    /** 막대의 `지원서`를 보일지 알려고 질문을 미리 받는다(이미 받았으면 그대로) */
    fun prefetchQuestions() {
        if (_state.value.questions != null) return
        viewModelScope.launch { loadQuestions() }
    }

    fun retryQuestions() {
        viewModelScope.launch { loadQuestions() }
    }

    fun setAsTeam(on: Boolean) = _state.update {
        it.copy(asTeam = on, error = null, errorDetail = null)
    }

    fun chooseTrack(groupId: String, trackId: String) = _state.update {
        it.copy(tracks = it.tracks + (groupId to trackId), error = null, errorDetail = null)
    }

    fun onText(question: ApplicationQuestion, text: String) {
        val kind = question.questionKind ?: return
        // 한 줄 칸은 줄바꿈을 공백으로, 여러 줄은 줄바꿈 · 탭만 두고 제어 문자를 뺀다
        val cleaned = when (kind) {
            QuestionKind.LONG_TEXT -> text.replace("\r\n", "\n")
                .filter { it == '\n' || it == '\t' || !Character.isISOControl(it) }

            else -> text.replace('\n', ' ').filter { !Character.isISOControl(it) }
        }.takeCodePoints(kind.limit)
        updateDraft(question.id) { it.copy(text = cleaned) }
    }

    fun onChoice(question: ApplicationQuestion, option: String) {
        val multiple = question.questionKind == QuestionKind.MULTIPLE_CHOICE
        updateDraft(question.id) { draft ->
            val choices = when {
                !multiple -> listOf(option)
                option in draft.choices -> draft.choices - option
                else -> draft.choices + option
            }
            // 선택지 순서로 둔다(서버도 그렇게 저장한다)
            draft.copy(choices = question.options.filter { it in choices })
        }
    }

    private fun updateDraft(id: String, change: (AnswerDraft) -> AnswerDraft) = _state.update {
        it.copy(
            drafts = it.drafts + (id to change(it.drafts[id] ?: AnswerDraft())),
            fieldErrors = it.fieldErrors - id,
        )
    }

    /** 보낸다. 앱에서 막을 수 있는 것(고르지 않은 트랙, 비운 필수 답, https가 아닌 링크)은 칸에 보이고 보내지 않는다 */
    fun submit(
        activity: Activity,
        onRecord: (MyActivity) -> Unit,
        /** 팀으로 보낼 때(서버 `POST /v1/teams/{id}/application`). 실패는 그대로 던진다 */
        onTeamApply: (suspend (List<String>, List<ApplicationAnswer>?) -> Unit)? = null,
    ) {
        val now = _state.value
        val mode = now.mode ?: return
        if (now.sending) return
        val asksTracks = mode != ApplicationMode.Answers
        val asksAnswers = mode != ApplicationMode.Tracks
        val applyGroups = activity.trackGroups.filter {
            it.mode == TRACK_MODE_APPLY && it.tracks.isNotEmpty()
        }
        val questions = now.questions.orEmpty().filter { it.questionKind != null }
        val fieldErrors = if (asksAnswers) localErrors(questions, now.drafts) else emptyMap()
        val missingTrack = asksTracks && applyGroups.any { it.id !in now.tracks }
        if (fieldErrors.isNotEmpty() || missingTrack) {
            _state.update {
                it.copy(
                    fieldErrors = fieldErrors,
                    showMissing = true,
                    error = if (missingTrack) R.string.apply_pick_tracks else null,
                    errorDetail = null,
                )
            }
            return
        }
        // "지원할 때 고름" 구분의 항목만 보낸다(호스트가 배정한 항목은 서버가 그대로 둔다)
        val trackIds = applyGroups.mapNotNull { now.tracks[it.id] }
        val answers = if (asksAnswers && questions.isNotEmpty()) {
            questions.mapNotNull { q ->
                val draft = now.drafts[q.id] ?: return@mapNotNull null
                if (q.questionKind?.choice == true) {
                    draft.choices.takeIf { it.isNotEmpty() }
                        ?.let { ApplicationAnswer(q.id, choices = it) }
                } else {
                    draft.text.trim().takeIf { it.isNotEmpty() }
                        ?.let { ApplicationAnswer(q.id, text = it) }
                }
            }
        } else {
            null
        }
        if (now.asTeam && onTeamApply != null) {
            if (mode == ApplicationMode.Apply && now.team?.validSize == false) return
            _state.update { it.copy(sending = true, error = null, errorDetail = null) }
            viewModelScope.launch {
                try {
                    withContext(NonCancellable) { onTeamApply(trackIds, answers) }
                    val done = if (mode == ApplicationMode.Apply) {
                        ApplicationDone.TeamApplied
                    } else {
                        ApplicationDone.TeamChanged
                    }
                    _state.update { it.copy(mode = null, done = done) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (e is ApiException && e.code == "TRACK_FULL") {
                        fail(e)
                    } else {
                        _state.update { it.copy(error = teamFailureText(e), errorDetail = null) }
                    }
                } finally {
                    _state.update { it.copy(sending = false) }
                }
            }
            return
        }
        _state.update { it.copy(sending = true, error = null, errorDetail = null) }
        viewModelScope.launch {
            try {
                val record = withContext(NonCancellable) {
                    api.apply(activityId, trackIds, answers)
                }
                onRecord(record)
                val done = when (mode) {
                    ApplicationMode.Tracks -> ApplicationDone.TracksChanged

                    ApplicationMode.Answers -> ApplicationDone.AnswersChanged

                    ApplicationMode.Apply ->
                        if (record.approvalStatus == ApprovalStatus.Approved) {
                            ApplicationDone.Confirmed
                        } else {
                            ApplicationDone.Applied
                        }
                }
                _state.update { it.copy(mode = null, done = done) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e)
            } finally {
                _state.update { it.copy(sending = false) }
            }
        }
    }

    private fun fail(e: Exception) {
        if (e !is ApiException) {
            val res = if (e is IOException) R.string.failure_network else R.string.apply_failed
            _state.update { it.copy(error = res) }
            return
        }
        when {
            e.code == "TRACK_FULL" -> _state.update { s ->
                // 정원이 찬 트랙은 고를 수 없게 하고 고른 것을 푼다
                val full = e.trackId ?: e.detail?.substringAfterLast(' ')?.trim()
                val group = full?.let { id -> s.tracks.entries.firstOrNull { it.value == id }?.key }
                s.copy(
                    fullTrackIds = s.fullTrackIds + listOfNotNull(full),
                    tracks = if (group != null) s.tracks - group else s.tracks,
                    error = if (e.trackName !=
                        null
                    ) {
                        R.string.apply_track_full_named
                    } else {
                        R.string.apply_track_full
                    },
                    errorArg = e.trackName,
                )
            }

            e.code == "FULL" -> _state.update { it.copy(error = R.string.apply_full) }

            e.code == "RECRUITMENT_NOT_OPEN" -> _state.update {
                it.copy(error = R.string.apply_not_open)
            }

            e.code == "APPLICATION_REJECTED" -> _state.update {
                it.copy(error = R.string.apply_rejected)
            }

            e.code == "TRACK_CHANGE_CLOSED" -> _state.update {
                it.copy(error = R.string.apply_track_change_closed)
            }

            e.code == "TEAM_APPLICATION" -> _state.update {
                it.copy(error = R.string.apply_team_application)
            }

            e.code == "TEAM_ONLY" -> _state.update { it.copy(error = R.string.apply_team_only) }

            e.code == "IN_TEAM" -> _state.update { it.copy(error = R.string.apply_in_team) }

            e.code == "APPLICATION_DECIDED" -> _state.update {
                it.copy(error = R.string.apply_decided)
            }

            e.code == "ANSWER_REQUIRED" -> {
                val id = e.detail?.trim()?.substringAfterLast(' ')
                _state.update {
                    it.copy(
                        fieldErrors = if (id !=
                            null
                        ) {
                            it.fieldErrors + (id to R.string.apply_answer_required)
                        } else {
                            it.fieldErrors
                        },
                        error = R.string.apply_answer_missing,
                    )
                }
            }

            e.status == 400 && e.detail?.contains("answers") == true -> _state.update {
                it.copy(error = R.string.apply_answer_invalid)
            }

            e.status == 429 -> _state.update { it.copy(error = R.string.failure_too_many_requests) }

            else -> _state.update {
                it.copy(
                    error = if (e.detail == null) R.string.apply_failed else null,
                    errorDetail = e.detail,
                )
            }
        }
    }

    fun doneShown() = _state.update { it.copy(done = null) }

    /** "내 지원서"를 연다(`GET /v1/my-applications/{id}`). 질문도 받아 둔다(답 고치기를 바로 열 수 있게) */
    fun openMine() {
        _state.update { it.copy(mineOpen = true, mineFailed = false) }
        viewModelScope.launch {
            if (_state.value.questions == null) loadQuestions()
            try {
                val mine = api.mine(activityId)
                _state.update { it.copy(mine = mine, mineFailed = mine == null) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(mineFailed = true) }
            }
        }
    }

    fun closeMine() = _state.update { it.copy(mineOpen = false) }

    private fun localErrors(
        questions: List<ApplicationQuestion>,
        drafts: Map<String, AnswerDraft>,
    ): Map<String, Int> = questions.mapNotNull { q ->
        val draft = drafts[q.id] ?: AnswerDraft()
        val empty = if (q.questionKind?.choice == true) {
            draft.choices.isEmpty()
        } else {
            draft.text.isBlank()
        }
        when {
            empty && q.required -> q.id to R.string.apply_answer_required

            !empty && q.questionKind == QuestionKind.LINK &&
                !draft.text.trim().startsWith("https://") -> q.id to R.string.apply_link_https

            else -> null
        }
    }.toMap()
}
