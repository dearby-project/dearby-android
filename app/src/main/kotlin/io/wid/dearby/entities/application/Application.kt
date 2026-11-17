package io.wid.dearby.entities.application

import io.wid.dearby.entities.myactivity.ApprovalStatus
import io.wid.dearby.entities.myactivity.MyActivity
import io.wid.dearby.shared.api.ApiClient
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.lib.isUuid
import kotlinx.serialization.Serializable

// 앱 참여 신청과 지원서 질문(서버 participation.md "앱 참여 신청" · "지원서 질문과 답변", 계약 02 "신청의 상태")

/** 지원서 질문의 종류 */
enum class QuestionKind(val limit: Int) {
    /** 한 줄 200자 */
    SHORT_TEXT(200),

    /** 여러 줄 5000자 */
    LONG_TEXT(5000),
    SINGLE_CHOICE(0),
    MULTIPLE_CHOICE(0),

    /** https 주소 500자 */
    LINK(500),
    ;

    val choice: Boolean get() = this == SINGLE_CHOICE || this == MULTIPLE_CHOICE
}

@Serializable
data class ApplicationQuestion(
    val id: String,
    val kind: String,
    val title: String,
    val description: String? = null,
    val required: Boolean = false,
    val options: List<String> = emptyList(),
) {
    /** 앱이 모르는 종류(서버가 늘림)는 null. 화면은 그 질문을 그리지 않는다 */
    val questionKind: QuestionKind? get() = QuestionKind.entries.firstOrNull { it.name == kind }
}

@Serializable
private data class QuestionList(val questions: List<ApplicationQuestion> = emptyList())

/** 답 하나. 글 질문은 [text], 고르는 질문은 [choices](선택지 글 그대로). 빈 글 · 빈 choices는 답하지 않은 것이다 */
@Serializable
data class ApplicationAnswer(
    val questionId: String,
    val text: String? = null,
    val choices: List<String>? = null,
)

/** 내가 낸 답(질문의 지금 제목 · 종류와 함께) */
@Serializable
data class SubmittedAnswer(
    val questionId: String,
    val kind: String,
    val title: String,
    val text: String? = null,
    val choices: List<String> = emptyList(),
)

/** 내 신청과 낸 답(`GET /v1/my-applications/{activityId}`) */
@Serializable
data class MyApplication(
    val activityId: String,
    val approvalStatus: ApprovalStatus? = null,
    val appliedAt: String? = null,
    val trackIds: List<String> = emptyList(),
    val answers: List<SubmittedAnswer> = emptyList(),
)

@Serializable
private data class ApplyBody(
    val trackIds: List<String>,
    val answers: List<ApplicationAnswer>? = null,
)

class ApplicationApi(private val api: ApiClient) {
    /** 지원서 질문(토큰 없이). 질문이 없는 활동은 빈 목록 */
    suspend fun questions(activityId: String): List<ApplicationQuestion> {
        require(isUuid(activityId))
        return api.get<QuestionList>(
            "/v1/activities/$activityId/questions",
            authenticated = false,
        ).questions
    }

    /**
     * 신청한다(이미 대기 · 승인이면 고른 구분만 바꾸고, [answers]가 있으면 답을 통째로 바꾼다). 돌려받는 것은 내 활동이다.
     * [answers]가 null이면 본문에서 빠져 저장된 답을 그대로 쓴다
     */
    suspend fun apply(
        activityId: String,
        trackIds: List<String>,
        answers: List<ApplicationAnswer>?,
    ): MyActivity {
        require(isUuid(activityId))
        return api.post(
            "/v1/activities/$activityId/applications",
            ApplyBody(trackIds, answers),
        )
    }

    /** 내 신청과 낸 답. 신청이 없으면(404 `APPLICATION_NOT_FOUND`) null */
    suspend fun mine(activityId: String): MyApplication? {
        require(isUuid(activityId))
        return try {
            api.get("/v1/my-applications/$activityId")
        } catch (e: ApiException) {
            if (e.status == 404) null else throw e
        }
    }

    /**
     * 이 활동을 관리하는가(서버 role.md "내 권한" `GET /v1/activities/{id}/my-permissions`에 `activity.edit`, 웹 · iOS와 같은 판정).
     * 관리하는 사람에게는 참여 막대 대신 웹에서 관리한다는 한 줄을 둔다
     */
    suspend fun managesActivity(activityId: String): Boolean {
        require(isUuid(activityId))
        return "activity.edit" in api.get<MyPermissions>(
            "/v1/activities/$activityId/my-permissions",
        ).permissions
    }
}

@Serializable
private data class MyPermissions(val permissions: List<String> = emptyList())
