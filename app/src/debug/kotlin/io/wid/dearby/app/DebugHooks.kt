package io.wid.dearby.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.res.AssetManager
import android.os.Bundle
import android.os.Process
import androidx.core.content.edit
import io.wid.dearby.entities.activity.ActivityMoment
import io.wid.dearby.entities.activity.ActivityPlace
import io.wid.dearby.entities.notification.OCCURRENCE_CANCELLED
import io.wid.dearby.entities.notification.OCCURRENCE_SKIPPED
import io.wid.dearby.entities.timetable.DayTime
import io.wid.dearby.entities.timetable.TimetableBlock
import io.wid.dearby.entities.timetable.TimetableEntry
import io.wid.dearby.entities.timetable.TimetableItem
import io.wid.dearby.entities.timetable.TodayCard
import io.wid.dearby.entities.timetable.TodayCards
import io.wid.dearby.features.push.PushNotifications
import io.wid.dearby.shared.lib.EmailLinkAuth
import io.wid.dearby.shared.lib.EmailLinkSession
import io.wid.dearby.shared.lib.SeoulZone
import io.wid.dearby.shared.lib.clockText
import io.wid.dearby.shared.storage.SecureStorage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

// Debug 빌드에만 있는 화면 확인용 가짜 데이터(README "가짜 데이터로 화면 보기"). 켜면 로그인한 것처럼 시작하고 서버 요청을 하나도
// 내보내지 않는다: 모든 요청에 src/debug/assets/fake의 고정 응답을 돌려준다. Release에는 src/release의 빈 구현이 들어간다.
// 켜기: adb shell am start -n io.wid.dearby/.app.FakeModeActivity --ez on true [--es scenario <이름>]  (끄기: --ez on false)
// scenario(내 QR이 처음 물을 때 한 번 찍힌 것으로 답한다): redeemed(처음 받는 사람) · known(전에 명함을 받은 사이) ·
// gave(찍힌 뒤 그 사람이 명함을 준다: 받은 명함 목록에 있다) · guest(가입하지 않은 사람)

private const val PREFS = "debug_fake"

// 앱 참여 신청 가짜 활동
private const val JOIN = "eeee0000-0000-4000-8000-000000000001"

// 바깥에서 지원하는 가짜 활동(테크 컨퍼런스, 수집한 활동의 팀)
private const val CONF = "86d00000-0000-4000-8000-000000000001"

private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

internal fun debugStorage(app: Application, real: SecureStorage): SecureStorage =
    if (prefs(app).getBoolean("on", false)) FakeSessionStorage(real) else real

internal fun debugHttpClient(app: Application): OkHttpClient =
    if (prefs(app).getBoolean("on", false)) {
        OkHttpClient.Builder()
            .addInterceptor(
                FakeServer(app.assets, prefs(app).getString("scenario", null)) {
                    prefs(app).getString("live", null)
                },
            )
            .build()
    } else {
        OkHttpClient()
    }

/**
 * 가짜 모드의 이메일 링크: Firebase로 아무것도 보내지 않는다. 보내기는 바로 성공하고, `oobCode`가 든 주소를 링크로 보며 로그인하면 가짜
 * 토큰을 준다. 링크 열기 확인: adb shell am start -a android.intent.action.VIEW
 * -d "https://dearby.wid.io.kr/verify-affiliation?mode=signIn&oobCode=fake&apiKey=fake" io.wid.dearby
 */
internal fun debugEmailLink(app: Application, real: EmailLinkAuth): EmailLinkAuth =
    if (prefs(app).getBoolean("on", false)) FakeEmailLink else real

private object FakeEmailLink : EmailLinkAuth {
    override val available: Boolean = true

    override suspend fun send(email: String, continueUrl: String) = Unit

    override fun isLink(link: String): Boolean = "oobCode=" in link

    override suspend fun signIn(email: String, link: String): EmailLinkSession =
        EmailLinkSession(if (email.startsWith("wrong")) "fake-mismatch" else "fake-token") {}
}

/** 가짜 모드를 켜고 끈다. 앱 범위 객체가 이미 만들어졌으므로 값을 적은 뒤 프로세스를 끝낸다(다음 실행부터 먹는다) */
class FakeModeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 시스템 알림 확인: --es notify activity|card|qr|guest|stage|assignment|cancelled|skipped 로 서버 푸시와 같은 data의 알림을 띄운다(모드는 바꾸지 않는다)
        intent.getStringExtra("notify")?.let {
            PushNotifications.show(this, sampleNotification(it))
            finish()
            return
        }
        // 행사 진행 중 알림 확인: --es live before|far|live|soon|ended|off 로 지금 시각에 맞춘 오늘 카드를 넣는다(README "행사 진행 중 알림")
        intent.getStringExtra("live")?.let {
            val live = (application as DearbyApplication).graph.liveEvent
            val sample = sampleToday(it)
            prefs(this).edit(commit = true) { putString("live", it.takeIf { sample != null }) }
            sample?.let(live::update) ?: live.clear()
            finish()
            return
        }
        prefs(this).edit(commit = true) {
            putBoolean("on", intent.getBooleanExtra("on", true))
            putString("scenario", intent.getStringExtra("scenario"))
        }
        finishAndRemoveTask()
        Process.killProcess(Process.myPid())
    }
}

// 테크 컨퍼런스(cccc…)의 오늘: 키노트 → 세션 → 고를 시간대 → 점심 → 세션. [kind]에 따라 지금이 어디쯤인지 옮긴다
private fun sampleToday(kind: String): TodayCards? {
    val now = LocalDateTime.now(SeoulZone).withSecond(0).withNano(0)
    val first = when (kind) {
        "before" -> now.plusMinutes(40)

        // 1시간보다 먼저(저절로는 안 뜨고 홈의 "잠금 화면에 띄우기"로만 뜬다)
        "far" -> now.plusHours(3)

        "live" -> now.minusMinutes(60)

        // 1분 뒤 다음 줄로 넘어간다(경계 알람 확인)
        "soon" -> now.minusMinutes(99)

        "ended" -> now.minusMinutes(241)

        else -> return null
    }
    fun moment(at: LocalDateTime) = ActivityMoment(at.toLocalDate(), at.toLocalTime())
    fun dayTime(at: LocalDateTime) = DayTime(0, at.toLocalTime().clockText())
    val plan = listOf(
        Triple(0L, 40L, "오프닝 키노트"),
        Triple(50L, 100L, "검색 품질을 숫자로 관리하기"),
        Triple(110L, 150L, null),
        Triple(150L, 200L, "점심"),
        Triple(200L, 240L, "모바일 앱의 라이브 업데이트"),
    )
    val entries = plan.mapIndexed { index, (from, to, title) ->
        val start = first.plusMinutes(from)
        val end = first.plusMinutes(to)
        val item = title?.let {
            TimetableItem(
                id = "7f000000-0000-4000-8000-00000000010$index",
                kind = if (it == "점심") "BREAK" else "ITEM",
                title = it,
                start = dayTime(start),
                end = dayTime(end),
                place = ActivityPlace(
                    name = if (index ==
                        0
                    ) {
                        "1홀"
                    } else {
                        "2홀"
                    },
                ).takeIf { _ -> it != "점심" },
            )
        }
        TimetableEntry(
            type = if (item == null) "CHOICE" else "ITEM",
            start = dayTime(start),
            end = dayTime(end),
            startAt = moment(start),
            endAt = moment(end),
            item = item,
            count = if (item == null) 3 else null,
        )
    }
    val block = TimetableBlock(
        activityId = "cccc0000-0000-4000-8000-000000000001",
        activityName = "테크 컨퍼런스 2026",
        from = moment(first),
        to = moment(first.plusMinutes(240)),
        place = ActivityPlace(name = "코엑스 그랜드볼룸"),
        entries = entries,
    )
    return TodayCards(now.toLocalDate().toString(), listOf(TodayCard(block, "LIVE")))
}

private fun sampleNotification(kind: String): Map<String, String> = when (kind) {
    "card" -> mapOf(
        "type" to "CARD_EXCHANGED",
        "notificationId" to "a0000000-0000-4000-8000-0000000000a2",
        "title" to "김하늘님이 명함을 줬어요",
        "body" to "받은 명함에서 볼 수 있어요",
        "kind" to "GIVEN",
        "receivedCardId" to "3d06a2bf-0000-4000-8000-000000000001",
        "handle" to "haneul",
    )

    "stage" -> mapOf(
        "type" to "STAGE_QUESTION",
        "notificationId" to "a0000000-0000-4000-8000-0000000000a6",
        "activityId" to "86d00000-0000-4000-8000-000000000001",
        "scheduleId" to "5a000000-0000-4000-8000-000000000003",
        "passedStatusOptionId" to "5b100000-0000-4000-8000-000000000001",
        "round" to "1",
        "title" to "테크 컨퍼런스 2026 · 코딩테스트 발표일이에요",
        "body" to "결과를 남겨 주세요",
    )

    "assignment" -> mapOf(
        "type" to "ASSIGNMENT_DUE",
        "notificationId" to "a0000000-0000-4000-8000-0000000000a7",
        "activityId" to "86d00000-0000-4000-8000-000000000001",
        "assignmentId" to "6e000000-0000-4000-8000-000000000003",
        "title" to "테크 컨퍼런스 2026 선언적 트랜잭션 적용 마감까지 하루 남았어요",
        "body" to "과제를 내 주세요",
    )

    "cancelled" -> mapOf(
        "type" to OCCURRENCE_CANCELLED,
        "notificationId" to "a0000000-0000-4000-8000-0000000000b1",
        "activityId" to "dddd0000-0000-4000-8000-000000000001",
        "scheduleId" to "5d000000-0000-4000-8000-000000000001",
        "date" to LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(4).toString(),
        "title" to "알고리즘 스터디 12기 정규 세션 일정이 취소됐어요",
        "body" to "",
    )

    "skipped" -> mapOf(
        "type" to OCCURRENCE_SKIPPED,
        "notificationId" to "a0000000-0000-4000-8000-0000000000b2",
        "activityId" to "dddd0000-0000-4000-8000-000000000001",
        "title" to "알고리즘 스터디 12기 쉬는 날이 생겼어요",
        "body" to "",
    )

    "follow" -> mapOf(
        "type" to "NEW_RECRUITMENT",
        "notificationId" to "a0000000-0000-4000-8000-0000000000d1",
        "activityId" to "aaaa0000-0000-4000-8000-000000000001",
        "followed" to "PROGRAM",
        "programId" to "79c60000-0000-4000-8000-000000000008",
        "title" to "PM 부트캠프",
        "body" to "PM 부트캠프의 새 모집이 시작됐어요: SSAFY 15기",
    )

    "qr", "guest" -> mapOf(
        "type" to "CARD_EXCHANGED",
        "notificationId" to "a0000000-0000-4000-8000-0000000000a3",
        "title" to if (kind == "guest") "가입하지 않은 사람이 내 명함을 받았어요" else "이도윤님이 내 명함을 받았어요",
        "body" to "",
        "kind" to "RECEIVED",
        "givenCardId" to "3d06a2bf-0000-4000-8000-000000000002",
    ) + if (kind == "guest") mapOf("guest" to "true") else mapOf("handle" to "doyun")

    else -> mapOf(
        "type" to "RECRUITMENT_OPENED",
        "notificationId" to "a0000000-0000-4000-8000-0000000000a1",
        "activityId" to "aaaa0000-0000-4000-8000-000000000001",
        "title" to "SSAFY 15기 모집이 시작됐어요",
        "body" to "지금 지원할 수 있어요",
    )
}

// 로그인 토큰 자리에만 가짜 값을 돌려주고 쓰지 않는다(진짜 저장소의 토큰을 건드리지 않는다)
private class FakeSessionStorage(private val real: SecureStorage) : SecureStorage {
    override fun read(key: String): String? = if (key == "session") {
        """{"accessToken":"fake","refreshToken":"fake","userId":"fake-user"}"""
    } else {
        real.read(key)
    }

    override fun write(key: String, value: String?) {
        if (key != "session") real.write(key, value)
    }
}

// 요청을 서버로 보내지 않고(chain.proceed를 부르지 않는다) 경로에 맞는 고정 응답을 돌려준다. 모르는 경로는 404다.
// [scenario]가 있으면 코드 상태를 처음 물을 때 한 번 "찍혔다"고 답한다(찍힘 알림 카드 확인용).
// 찍기는 코드가 `bad`로 시작하면 못 쓰는 코드, `self`로 시작하면 내 QR, `blocked`로 시작하면 차단한 사람의 QR이다.
// 받아 둔 명함 옮기기는 코드가 `fail`로 시작하면 400 GUEST_CLAIM_INVALID, `none`으로 시작하면 0장, 그 밖은 2장이다
private class FakeServer(
    private val assets: AssetManager,
    private val scenario: String?,
    // 행사 진행 중 알림 확인으로 넣은 오늘(--es live). 있으면 오늘 카드도 그것을 준다(앱이 앞에 와 새로 받아도 바뀌지 않게)
    private val liveSample: () -> String?,
) : Interceptor {
    private var polls = 0
    private val queue = FakeQueue(scenario)
    private var shareShown = false

    // 차단 목록: 처음 한 사람(이도윤)이고 차단 · 풀기를 이 실행 동안 기억한다
    private val blocked = mutableListOf(
        """{"handle":"doyun2","name":"이도윤","imageUrl":null,"blockedAt":"2026-11-16T03:40:12Z"}""",
    )

    // 팔로우: 처음에는 컴퓨터공학과(조직) · PM 부트캠프(시리즈)만 팔로우 중이다. 팔로우 · 취소를 이 실행 동안 기억한다.
    // scenario `followfail`이면 팔로우 · 취소가 500으로 실패한다(되돌림 확인)
    private val followedOrganizations = mutableListOf("0d250000-0000-4000-8000-000000000002")
    private val followedPrograms = mutableListOf("79c60000-0000-4000-8000-000000000008")

    // 앱 참여 신청(eeee…): 신청하면 대기, 취소하면 없음. 부산 캠퍼스는 정원이 찼다(409 TRACK_FULL)
    private var joinApplied = scenario == "formation" || scenario == "hostapplied"

    // 팀(eeee…): 처음에는 팀이 없고 베타 팀 초대 하나가 와 있다. 만들면 알파(팀장 나 + 김하늘), 지원하면 지원함, 나가거나 해체하면 없음.
    // scenario `formation`이면 활동 안 팀 꾸리기 기간이고 나는 확정된 참가자다
    private var teamState = if (scenario == "team") "forming" else "none"
    private var inviteAnswered = false
    private val reportedInvitations = mutableSetOf<String>()

    // 수집한 활동의 팀(테크 컨퍼런스): scenario `collected`면 처음부터 내가 팀장인 팀이 있다. 만들면 생기고 나가거나 해체하면 없다
    private var collectedTeam = scenario == "collected"

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        val path = url.encodedPath
        if (path.startsWith("/v1/discover/queue") || path == "/v1/me/recommendation-signals" ||
            path.startsWith("/v1/bookmarks/") ||
            // 대기열 카드의 열리면 알림 · 시리즈 팔로우(가짜 대기열의 활동 · 프로그램 id만)
            (path.startsWith("/v1/recruitment-alerts/") && "/9a000000-" in path) ||
            (path.startsWith("/v1/program-follows/") && "/9b000000-" in path)
        ) {
            return queue.handle(request)
        }
        val file = when {
            // 챕터와 과제: 테크 컨퍼런스(86d0…)에만 있다. 내면 낸 과제, 거두면 처음 과제
            path.startsWith("/v1/assignment-submissions/") ->
                if (request.method == "PUT") "assignment-submitted" else "assignment-withdrawn"

            path.endsWith("/related-activities") ->
                if (path.startsWith("/v1/activities/86d0")) "relating-activities" else "empty-list"

            path.endsWith("/chapters") ->
                if (path.startsWith("/v1/activities/86d0")) "chapters" else "empty-chapters"

            path.endsWith("/assignments") ->
                if (path.startsWith("/v1/activities/86d0")) "assignments" else null

            // 앱 참여 신청: 디어바이 부트캠프 3기(eeee…, 개설자 승인, 캠퍼스 · 과정은 지원할 때 고름, 지원서 질문 다섯)
            path == "/v1/activities/$JOIN/questions" -> "questions-join"

            path == "/v1/activities/$JOIN/applications" -> {
                val body = Buffer().also { request.body?.writeTo(it) }.readUtf8()
                if (body.contains("e1100000-0000-4000-8000-000000000002")) {
                    return Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                        .code(409).message("fake")
                        .body(
                            """{"status":409,"code":"TRACK_FULL","detail":"트랙 정원이 찼습니다 e1100000-0000-4000-8000-000000000002","trackId":"e1100000-0000-4000-8000-000000000002","trackName":"부산"}"""
                                .toResponseBody("application/problem+json".toMediaType()),
                        ).build()
                }
                joinApplied = true
                "my-activity-join"
            }

            path == "/v1/activities/$JOIN/team-settings" ->
                if (scenario == "formation") "team-settings-formation" else "team-settings"

            path == "/v1/my-teams/$JOIN" -> when (teamState) {
                "forming" -> "team-mine"
                "applied" -> "team-mine-applied"
                else -> null
            }

            path == "/v1/team-invitations/me" ->
                if (inviteAnswered || scenario == "formation") "team-inbox-empty" else "team-inbox"

            path.startsWith("/v1/team-invitations/") -> {
                inviteAnswered = true
                if (request.method == "DELETE") "" else "team-invitation"
            }

            path == "/v1/activities/$JOIN/teams" ->
                if (request.method == "POST") {
                    teamState = "forming"
                    "team-mine"
                } else {
                    "team-list"
                }

            path == "/v1/activities/$JOIN/team-candidates" -> "team-candidates"

            path == "/v1/team-opt-outs/$JOIN" -> if (request.method ==
                "PUT"
            ) {
                "team-opt-out-on"
            } else {
                "team-opt-out"
            }

            path == "/v1/my-teams/$CONF" -> if (collectedTeam) "team-collected" else null

            path == "/v1/activities/$CONF/teams" && request.method == "POST" -> {
                collectedTeam = true
                "team-collected"
            }

            path == "/v1/activities/$CONF/team-settings" -> "team-settings-none"

            // 팀 기록: 지원함은 팀원 모두에게, 단계 결과는 이서준을 건너뛴다(내 활동에서 뺀 팀원)
            path.startsWith("/v1/teams/") && path.endsWith("/record") -> "team-record-result"

            path.startsWith("/v1/teams/") && path.endsWith("/stage-records") ->
                "team-record-result-stage"

            path.startsWith("/v1/teams/7a000000-0000-4000-8000-000000000003") -> {
                if (request.method == "DELETE") {
                    collectedTeam = false
                    ""
                } else {
                    "team-collected"
                }
            }

            path.startsWith("/v1/teams/") -> when {
                path.endsWith("/application") -> {
                    teamState = if (request.method == "POST") "applied" else "forming"
                    if (request.method == "POST") joinApplied = true
                    if (teamState == "applied") "team-mine-applied" else "team-mine"
                }

                path.endsWith(
                    "/invitations",
                ) || path.endsWith("/join-requests") -> "team-invitation"

                "/members/fake-user" in path ||
                    (request.method == "DELETE" && path.count { it == '/' } == 3) -> {
                    teamState = "none"
                    ""
                }

                request.method == "DELETE" -> ""

                else -> "team-mine"
            }

            path == "/v1/my-activities/$JOIN" -> {
                if (request.method == "DELETE") {
                    joinApplied = false
                    ""
                } else if (scenario == "formation") {
                    "my-activity-join-approved"
                } else if (joinApplied) {
                    "my-activity-join"
                } else {
                    null
                }
            }

            // 내 권한: scenario `host`면 이 활동을 관리하는 사람(참여 막대 대신 안내 한 줄). `hostapplied`는 그 개설자가 자기 활동에 신청해 둔 상태
            // (담기 타일이 신청 상태와 "신청 취소"를 연다)
            path.endsWith("/my-permissions") -> return ok(
                request,
                if (scenario == "host" || scenario == "hostapplied") {
                    """{"permissions":["activity.edit","participant.view"],"founder":true}"""
                } else {
                    """{"permissions":[],"founder":false}"""
                },
            )

            path == "/v1/my-applications/$JOIN" -> if (joinApplied) "my-application-join" else null

            path.startsWith("/v1/activities/$JOIN") && path.count {
                it == '/'
            } == 3 -> "activity-join"

            // 참가자 목록: 처음에는 꺼져 있고 켜면 세 사람이 보인다(켠 상태는 이 실행 동안 기억)
            "my-activities" in path && path.endsWith("/contact-share") -> {
                if (request.method == "PUT") shareShown = true
                if (request.method == "DELETE") shareShown = false
                if (shareShown) "my-share-on" else "my-share-off"
            }

            // 신고: `minjun`은 이미 신고한 사람(409), 그 밖은 접수
            path == "/v1/reports/profiles" -> {
                val body = Buffer().also { request.body?.writeTo(it) }.readUtf8()
                if (body.contains("\"minjun\"")) {
                    return problem(request, 409, "REPORT_ALREADY_PENDING")
                }
                return ok(request, """{"id":"2800000a-0000-4000-8000-000000000001"}""")
            }

            // 팀 초대 메시지 신고: 처음은 접수, 같은 초대를 다시 신고하면 409(처리 전 신고가 있다)
            path == "/v1/reports/team-invitations" -> {
                val body = Buffer().also { request.body?.writeTo(it) }.readUtf8()
                if (!reportedInvitations.add(body.substringAfter("\"invitationId\":\"").take(36))) {
                    return problem(request, 409, "REPORT_ALREADY_PENDING")
                }
                return ok(request, """{"id":"2800000a-0000-4000-8000-000000000002"}""")
            }

            // 차단한 사람은 참가자 목록에서 빠진다(서버와 같다)
            path.endsWith("/contact-list") ->
                return ok(request, withoutBlocked(read("contact-list")))

            path.startsWith("/v1/organization-follows/") ->
                return follow(request, followedOrganizations, path.substringAfterLast('/'))

            path.startsWith("/v1/program-follows/") ->
                return follow(request, followedPrograms, path.substringAfterLast('/'))

            path == "/v1/follows/me" -> return ok(request, myFollows())

            // 조직 · 프로그램 한 건: 팔로워 수와 내가 팔로우했는지가 붙는다
            request.method == "GET" && path.count { it == '/' } == 3 &&
                path.startsWith("/v1/organizations/") -> {
                val id = path.substringAfterLast('/')
                return ok(
                    request,
                    withFollow(read(organizationFile(id)), id, followedOrganizations),
                )
            }

            request.method == "GET" && path.count { it == '/' } == 3 &&
                path.startsWith("/v1/programs/") -> {
                val id = path.substringAfterLast('/')
                val program = programs().firstOrNull {
                    it.jsonObject["id"]?.jsonPrimitive?.content == id
                } ?: return problem(request, 404, "PROGRAM_NOT_FOUND")
                return ok(request, withFollow(program.toString(), id, followedPrograms))
            }

            path == "/v1/blocks/me" -> return ok(
                request,
                """{"items":[${blocked.joinToString(",")}],"totalCount":${blocked.size}}""",
            )

            path.startsWith("/v1/blocks/") -> {
                val handle = path.removePrefix("/v1/blocks/")
                blocked.removeAll { "\"handle\":\"$handle\"" in it }
                if (request.method != "PUT") return noContent(request)
                val user = """{"handle":"$handle","name":"${fakeName(handle)}","imageUrl":null,""" +
                    """"blockedAt":"${Instant.now()}"}"""
                blocked.add(0, user)
                return ok(request, user)
            }

            path.endsWith("/card-gifts") -> "card-gift"

            // 지난 활동 추가의 "참여했어요"(`PUT …/attendance`): 호스트가 연 활동(eeee…)이면 참여 확인 요청(확인 기다리는 중), 그 밖은
            // 본인 기록 참가 확정(`completed`면 본인 수료 포함). 거두기(`DELETE`)는 처음 기록을 돌려준다
            path.endsWith("/attendance") -> {
                if (request.method == "DELETE") return ok(request, read("my-activity"))
                val body = Buffer().also { request.body?.writeTo(it) }.readUtf8()
                val completed = body.contains("\"completed\":true")
                val patch = if (path.startsWith("/v1/my-activities/eeee")) {
                    """{"status":"AWAITING_CONFIRMATION","approvalStatus":"PENDING","confirmationRequest":true,"requestedCompletion":$completed}"""
                } else if (completed) {
                    """{"attendedAt":"${Instant.now()}","selfRecorded":true,"completion":{"completedAt":"${Instant.now()}","recordedBy":"SELF"}}"""
                } else {
                    """{"attendedAt":"${Instant.now()}","selfRecorded":true}"""
                }
                return ok(request, merged(read("my-activity"), patch))
            }

            // 지난 활동 등록 요청: 목록은 고정(대기 · 반려 · 이어짐 하나씩), 적기 · 고치기는 개인 기록, 지우기는 204
            path == "/v1/past-activity-requests/me" -> "past-requests"

            path.startsWith("/v1/past-activity-requests") ->
                if (request.method == "DELETE") "" else "my-activity-personal"

            // 수료 본인 기록: 남기면 수료(본인이 기록함), 지우면 처음 기록
            path.endsWith("/completion") ->
                if (request.method == "PUT") "my-activity-completed" else "my-activity"

            // 선발 결과 기록: 남기면 마지막 발표에 합격이 붙은 기록, 지우면 처음 기록
            path.startsWith("/v1/stage-records/") ->
                if (request.method == "PUT") "my-activity-recorded" else "my-activity"

            request.method == "DELETE" -> ""

            // 소속: 인증한 소속 둘(하나는 기한이 지남) · 동아리 하나. 인증은 "wrong…" 주소로 보낸 링크면 도메인이 맞지 않다고 답한다
            path == "/v1/affiliations/me" -> "affiliations"

            path == "/v1/affiliations" -> {
                val body = Buffer().also { request.body?.writeTo(it) }.readUtf8()
                if (body.contains("fake-mismatch")) {
                    return problem(request, 400, "EMAIL_DOMAIN_MISMATCH")
                }
                "affiliation-new"
            }

            path == "/v1/club-requests/me" -> "club-requests"

            path == "/v1/club-requests" -> "club-request-new"

            // 조직: 테스트대학교(0d25…01, 하위 둘) · 컴퓨터공학과(…02) · 디어바이(도메인 없음)
            path.endsWith("/registered-programs") -> "registered-programs"

            path.startsWith("/v1/organizations/") && path.endsWith("/programs") ->
                "organization-programs"

            path.endsWith("/children") && path.startsWith("/v1/organizations/") ->
                "organization-children"

            path == "/v1/organizations/0d250000-0000-4000-8000-000000000001" -> "organization-univ"

            path.startsWith("/v1/organizations/0d250000") -> "organization-dept"

            path.startsWith("/v1/organizations/0858") && !path.endsWith("/programs") ->
                "organization-dearby"

            path == "/v1/profiles/me" -> "profile"

            // 알림: 목록 · 안 읽은 수 · 읽음(204) · 설정(PATCH는 보낸 칸을 덮어 돌려준다) · 기기 토큰
            path == "/v1/notifications/me/unread-count" -> "unread-count"

            path.startsWith("/v1/notifications") ->
                if (request.method == "PATCH") "" else "notifications"

            path == "/v1/notification-settings/me" -> {
                if (request.method == "PATCH") {
                    val body = Buffer().also { request.body?.writeTo(it) }.readUtf8()
                    return ok(request, merged(read("notification-settings"), body))
                }
                "notification-settings"
            }

            path == "/v1/push-tokens" -> "push-token"

            path == "/v1/calendar-feeds/me" -> "calendar-feed"

            path == "/v1/profiles/me/activities" -> "profile-activities"

            path == "/v1/projects/me" -> "projects"

            path == "/v1/identities/me" -> "empty-list"

            // 홈의 지원 중 · 참가 중 카드(`status=` 쿼리): 선발 3단계 · 승인 대기 · 과제가 있는 활동 · 다음 일정만 있는 활동.
            // 참여 이력(`status=` 없음)도 같은 목록이다. scenario `emptymine`이면 비어 있다
            path == "/v1/my-activities" ->
                if (scenario != "emptymine") {
                    "my-activities-home"
                } else {
                    "empty-list"
                }

            // 내 기록: 테크 컨퍼런스(86d0…)만 지원함으로 담겨 있다
            path == "/v1/my-activities/86d00000-0000-4000-8000-000000000001" -> "my-activity"

            // 발견 목록: 모집 중은 두 쪽(둘째 쪽에 한 줄이 겹쳐 온다), 모집 예정은 한 쪽, 분야를 고르면 둘을 이은 것
            path == "/v1/discover/activities" -> when {
                url.queryParameter("fieldId") != null -> "discover-field"
                url.queryParameter("recruitmentStatus") == "UPCOMING" -> "discover-upcoming"
                url.queryParameter("cursor") != null -> "discover-open-2"
                else -> "discover-open-1"
            }

            path == "/v1/fields" -> "fields"

            path == "/v1/discover/organizations" ->
                if (url.queryParameter("fieldId") != null) {
                    "discover-organizations-field"
                } else {
                    "discover-organizations"
                }

            // 이름 검색: `zzz`가 든 검색어는 빈 결과
            url.queryParameter("q") != null -> when {
                url.queryParameter("q").orEmpty().contains("zzz") -> "empty-list"
                path == "/v1/activities" -> "search-activities"
                path == "/v1/programs" -> "search-programs"
                else -> "search-organizations"
            }

            path.startsWith("/v1/recruitment-alerts/") ->
                if (request.method == "PUT") "alert-on" else "alert-off"

            path == "/v1/activities" -> "activities"

            // 시간표: 테크 컨퍼런스(cccc…)만 항목이 있다(트랙 셋, 확정된 참가자). 담으면 다른 항목과 겹친다고 답한다.
            // 그 밖의 활동(알고리즘 스터디 등)은 실제 서버처럼 항목이 없는 시간표(200, 빈 목록)로 답한다(404가 아니다)
            path.endsWith("/timetable/mine") ->
                if (path.startsWith(
                        "/v1/activities/cccc",
                    )
                ) {
                    "timetable-mine"
                } else {
                    "timetable-mine-empty"
                }

            path.endsWith("/timetable") ->
                if (path.startsWith("/v1/activities/cccc")) "timetable-conf" else "timetable-empty"

            path.startsWith("/v1/timetable-picks/") -> "pick-result"

            path == "/v1/timetables/me/today" -> {
                val sample = liveSample()?.let(::sampleToday)
                if (sample != null) {
                    return ok(request, Json.encodeToString(TodayCards.serializer(), sample))
                }
                "today"
            }

            path == "/v1/timetables/me" -> "my-timetable"

            // 캘린더 파일: 모집 예정(aaaa…)은 승인이 필요한 활동을 확정 전에 받은 것처럼 409 NOT_CONFIRMED, 그 밖은 고정 ics
            path.endsWith("/calendar.ics") -> {
                if (path.startsWith("/v1/activities/aaaa")) {
                    return problem(request, 409, "NOT_CONFIRMED")
                }
                return ok(
                    request,
                    assets.open("fake/calendar.ics").bufferedReader().use {
                        it.readText()
                    },
                )
            }

            // 쉬는 날: 알고리즘 스터디(dddd…)만 있다(이번 주 하루, 다음 주 사흘)
            path.endsWith("/holidays") ->
                if (path.startsWith("/v1/activities/dddd")) "holidays-study" else "holidays-empty"

            // 타임라인: 모집 예정(aaaa…)은 트랙을 골라야 날짜가 보이고, 알고리즘 스터디(dddd…)는 바뀐 회차 · 취소 · 보강이 있는
            // 반복 일정, 그 밖은 선발 중인 지원자
            path.endsWith("/timeline") -> when {
                path.startsWith("/v1/activities/dddd") -> "timeline-study"
                !path.startsWith("/v1/activities/aaaa") -> "timeline"
                url.queryParameter("trackIds").isNullOrEmpty() -> "timeline-hidden"
                else -> "timeline-picked"
            }

            path.startsWith("/v1/activities/cccc") -> "activity-conf"

            // 반복 일정에 바뀐 회차 · 취소한 회차와 보강 일정이 있는 활동(dddd…)
            path.startsWith("/v1/activities/dddd") -> "activity-study"

            // 모집 예정인 가짜 활동의 id는 aaaa로 시작한다
            path.startsWith("/v1/activities/aaaa") -> "activity-upcoming"

            path.startsWith("/v1/activities/") -> "activity"

            path == "/v1/cards/me" -> "cards"

            path == "/v1/cards/suggested" -> "card-suggested"

            path.startsWith("/v1/cards") -> "card"

            path == "/v1/card-exchange-codes" -> "code"

            path == "/v1/card-exchange-codes/current" ->
                if (scenario != null && polls++ == 0) "code-used-$scenario" else "code-active"

            path == "/v1/guest/claims" -> {
                val body = Buffer().also { request.body?.writeTo(it) }.readUtf8()
                when {
                    body.contains("\"fail") -> return problem(request, 400, "GUEST_CLAIM_INVALID")
                    body.contains("\"none") -> "claims-none"
                    else -> "claims"
                }
            }

            // 나도 명함 주기: 받은 명함의 주인(하린)을 차단했으면 409 USER_BLOCKED
            path.endsWith("/given-card") -> {
                if (blocked.any { "\"handle\":\"harin\"" in it }) {
                    return problem(request, 409, "USER_BLOCKED")
                }
                "received-card-given"
            }

            // 다른 사람의 공개 프로필(핸들과 상관없이 하린)
            path.startsWith("/v1/profiles/") && path.count { it == '/' } == 3 -> "public-profile"

            path == "/v1/received-cards" -> "received-cards"

            path.endsWith("000000000003") -> "received-card-bare"

            path.startsWith("/v1/received-cards/") -> "received-card"

            // 찍기: 코드가 `bad`로 시작하면 못 쓰는 코드, `self`로 시작하면 내 QR
            path == "/v1/card-exchanges" -> {
                val body = Buffer().also { request.body?.writeTo(it) }.readUtf8()
                when {
                    body.contains("\"bad") ->
                        return problem(request, 400, "CARD_EXCHANGE_CODE_INVALID")

                    body.contains("\"self") -> return problem(request, 400, "CARD_EXCHANGE_SELF")

                    body.contains("\"blocked") -> return problem(request, 409, "USER_BLOCKED")

                    else -> "received-card"
                }
            }

            else -> null
        }
        val body = file?.takeIf(String::isNotEmpty)?.let(::read)
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(
                if (file == null) {
                    404
                } else if (body == null) {
                    204
                } else {
                    200
                },
            )
            .message("fake")
            .body((body ?: "").toResponseBody("application/json".toMediaType()))
            .build()
    }

    private fun organizationFile(id: String): String = when {
        id == "0d250000-0000-4000-8000-000000000001" -> "organization-univ"
        id.startsWith("0d250000") -> "organization-dept"
        else -> "organization-dearby"
    }

    private fun programs() = Json.parseToJsonElement(read("search-programs"))
        .jsonObject["items"]?.jsonArray.orEmpty()

    // 팔로워 수: 아이디마다 고정된 값에 내가 팔로우했으면 1을 더한다
    private fun followerCount(id: String, followed: Boolean) =
        20 + (id.hashCode().toLong() and 0xffff).toInt() % 300 + if (followed) 1 else 0

    private fun withFollow(body: String, id: String, followed: List<String>): String {
        val mine = id in followed
        return JsonObject(
            Json.parseToJsonElement(body).jsonObject + mapOf(
                "followerCount" to JsonPrimitive(followerCount(id, mine)),
                "following" to JsonPrimitive(mine),
            ),
        ).toString()
    }

    // PUT은 팔로우하고 수를 돌려주고, DELETE는 취소하고 204다
    private fun follow(request: okhttp3.Request, list: MutableList<String>, id: String): Response {
        if (scenario == "followfail") return problem(request, 500, "INTERNAL_ERROR")
        list.remove(id)
        if (request.method != "PUT") return noContent(request)
        list.add(0, id)
        return ok(request, """{"followerCount":${followerCount(id, true)},"following":true}""")
    }

    private fun myFollows(): String {
        val organizations = followedOrganizations.map { id ->
            """{"organization":${read(organizationFile(id)).let { withId(it, id) }},""" +
                """"followedAt":"2026-11-17T14:51:46+09:00"}"""
        }
        val programs = followedPrograms.mapNotNull { id ->
            programs().firstOrNull { it.jsonObject["id"]?.jsonPrimitive?.content == id }
        }.map { """{"program":$it,"followedAt":"2026-11-17T14:51:46+09:00"}""" }
        return """{"organizations":[${organizations.joinToString(",")}],""" +
            """"programs":[${programs.joinToString(",")}]}"""
    }

    // 아이디가 다른 조직도 같은 고정 응답을 쓰므로 아이디만 맞춘다
    private fun withId(body: String, id: String): String = JsonObject(
        Json.parseToJsonElement(body).jsonObject + ("id" to JsonPrimitive(id)),
    ).toString()

    private fun noContent(request: okhttp3.Request): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(204)
        .message("fake")
        .body("".toResponseBody("application/json".toMediaType()))
        .build()

    private fun fakeName(handle: String): String = when (handle) {
        "haneul" -> "김하늘"
        "seojun" -> "이서준"
        "yuna" -> "최유나"
        "harin" -> "하린"
        "minjun" -> "민준"
        else -> handle
    }

    // 참가자 목록에서 차단한 사람의 줄을 뺀다
    private fun withoutBlocked(list: String): String {
        val root = Json.parseToJsonElement(list).jsonObject
        val items = root["items"]?.jsonArray ?: return list
        val kept = items.filterNot { item ->
            val handle = item.jsonObject["handle"]?.jsonPrimitive?.content
            blocked.any { "\"handle\":\"$handle\"" in it }
        }
        return JsonObject(root + ("items" to JsonArray(kept))).toString()
    }

    private fun ok(request: okhttp3.Request, body: String): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("fake")
        .body(body.toResponseBody("application/json".toMediaType()))
        .build()

    // 고정 응답에 PATCH 본문의 칸을 덮는다(바꾼 설정이 그대로 돌아오게)
    private fun merged(base: String, patch: String): String {
        val json = Json
        val patched = runCatching { json.parseToJsonElement(patch).jsonObject }.getOrNull()
            ?: return base
        val fields = json.parseToJsonElement(base).jsonObject + patched.filterValues {
            it !is JsonNull
        }
        return JsonObject(fields).toString()
    }

    private fun problem(request: okhttp3.Request, status: Int, code: String): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("fake")
            .body(
                """{"status":$status,"code":"$code"}"""
                    .toResponseBody("application/problem+json".toMediaType()),
            )
            .build()

    // 날짜 자리를 채운다: `{{TODAY}}`와 `{{D+3}}` · `{{D-10}}`(오늘에서 며칠 뒤 · 앞), 60초 뒤 끝나는 코드의 `{{EXPIRES}}`
    private fun read(name: String): String {
        val today = LocalDate.now(ZoneId.of("Asia/Seoul"))
        val text = assets.open("fake/$name.json").bufferedReader().use { it.readText() }
            .replace("{{TODAY}}", today.toString())
            .replace("{{EXPIRES}}", Instant.now().plusSeconds(60).toString())
        return Regex("""\{\{D([+-]\d+)\}\}""").replace(text) {
            today.plusDays(it.groupValues[1].toLong()).toString()
        }
    }
}
