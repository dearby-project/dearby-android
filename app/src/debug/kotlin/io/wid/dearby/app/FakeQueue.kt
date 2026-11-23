package io.wid.dearby.app

import android.util.Log
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.time.LocalDate
import java.time.ZoneId

/**
 * 가짜 모드의 맞춤 대기열(서버 recommendation.md의 모양을 흉내 낸다). 카드 하나가 시리즈 하나다(2026-11-23): 시리즈 열두 개에서
 * 여섯 개를 먼저 주고, `activityCount`는 1 · 2 · 3이 섞이고 대표 활동 이름은 `시리즈명 n기` 꼴이다(6번은 시리즈 이름으로 시작하지 않고,
 * 9번은 시리즈 이름과 같다). 신호(찜 · `DISMISS` · `HIDE_PROGRAM` · `INELIGIBLE` · 본 것으로 세는 반응)를 이 실행 동안 기억한다.
 * `DISMISS` · `HIDE_PROGRAM`은 시리즈 전체를 빼고, `INELIGIBLE`은 대표만 빼서 다른 후보가 있으면 다음 대표(`activityCount` 하나 줄어듦)로 남는다.
 * 다음 묶음은 새 시리즈를 먼저, 떨어지면 이미 본 시리즈를 다시 `seen: false`로 뒤에 붙인다. 받은 신호는 logcat 태그 `FakeQueue`에 찍는다.
 * scenario: `queueempty`(오늘 고른 활동 없음) · `queuefail`(대기열이 500) · `queueend`(다음 묶음이 새로 넣는 것이 없다)
 */
internal class FakeQueue(private val scenario: String?) {
    // n은 시리즈(1~12), shift는 자격 안 됨으로 대표가 다음 활동으로 넘어간 횟수. 대표 활동 번호는 n + 100 * shift다
    private class Entry(
        val n: Int,
        var seen: Boolean = false,
        var bookmarked: Boolean = false,
        var shift: Int = 0,
    ) {
        val activityNo get() = n + 100 * shift
        val activityCount get() = 1 + (n - 1) % 3 - shift
    }

    // 모집 상태(2026-11-23 모든 공개 활동): 활동 n을 3으로 나눈 나머지가 1이면 모집 중, 2면 모집 예정, 0이면 모집 마감(6의 배수는 활동 기간까지 끝남)
    private fun statusOf(n: Int) = when (n % 3) {
        1 -> "OPEN"
        2 -> "UPCOMING"
        else -> "CLOSED"
    }

    // "열리면 알림"을 건 활동과 팔로우한 시리즈(PUT · DELETE로 이 실행 동안 기억한다)
    private val alerted = mutableSetOf<Int>()
    private val followed = mutableSetOf<Int>()

    private val today = LocalDate.now(ZoneId.of("Asia/Seoul"))
    private val removed = mutableSetOf<Int>()
    private var bundle: MutableList<Entry>? = null
    private var next = 1

    private val kinds = listOf("BOOTCAMP", "CONTEST", "CONFERENCE", "HACKATHON", "STUDY", "MEETUP")
    private val names = listOf(
        "클라우드 부트캠프", "모바일 앱 공모전", "개발자 컨퍼런스", "AI 해커톤", "알고리즘 스터디", "디자인 밋업",
        "백엔드 부트캠프", "데이터 공모전", "보안 컨퍼런스", "게임 해커톤", "CS 스터디", "프론트엔드 밋업",
    )
    private val fieldNames = listOf("클라우드", "백엔드", "데이터·AI", "디자인")

    private fun uuid(prefix: String, n: Int) = "%s000000-0000-4000-8000-%012d".format(prefix, n)

    private fun fieldId(i: Int) = "f1e10000-0000-4000-8000-%012d".format(i + 1)

    private fun itemJson(e: Entry): String {
        val n = e.n
        val program = n
        val activityNo = e.activityNo
        val kind = kinds[(program - 1) % kinds.size]
        val fields = listOf((n - 1) % 4, n % 4)
        val fieldJson = fields.joinToString(",") {
            """{"id":"${fieldId(it)}","name":"${fieldNames[it]}"}"""
        }
        val programJson =
            """{"id":"${uuid("9b", program)}","name":"${names[program - 1]}","kind":"$kind",""" +
                """"description":"${names[program - 1]}을 소개하는 한 줄이에요","brandColor":"#${"%06X".format(
                    0x2A6F97 + n * 0x0A1B0C,
                )}",""" +
                """"organization":{"id":"08580000-0000-4000-8000-000000000001",""" +
                """"name":"디어바이","initial":"디","ancestors":[]},""" +
                """"tags":[{"id":"${fieldId(fields[0])}","name":"${fieldNames[fields[0]]}"}],""" +
                """"activityCounts":{"open":1,"upcoming":1,"closed":${e.activityCount}}}"""
        val status = statusOf(n)
        val to = when (status) {
            "OPEN" -> today.plusDays((n + 2).toLong())
            "UPCOMING" -> today.plusDays((n + 10).toLong())
            else -> today.minusDays(3)
        }
        val from = if (status == "UPCOMING") today.plusDays(5) else today.minusDays(5)
        val ended = status == "CLOSED" && n % 6 == 0
        val periodFrom = if (ended) today.minusDays(40) else today.plusDays(30)
        val periodTo = if (ended) today.minusDays(10) else today.plusDays(60)
        // 대표 활동 이름: 보통 `시리즈명 n기`, 6번은 시리즈 이름으로 시작하지 않고 9번은 시리즈 이름과 같다
        val seriesName = names[n - 1]
        val activityName = when (n) {
            6 -> "2026 $seriesName"
            9 -> seriesName
            else -> "$seriesName ${12 + n % 4 - e.shift}기"
        }
        val activity =
            """{"id":"${uuid(
                "9a",
                activityNo,
            )}","programId":"${uuid("9b", program)}","name":"$activityName",""" +
                """"recruitment":{"from":{"date":"$from"},"to":{"date":"$to"}},""" +
                """"period":{"from":{"date":"$periodFrom"},"to":{"date":"$periodTo"}},""" +
                """"place":{"name":"코엑스","short":"서울 강남"},"trackGroups":[],""" +
                """"recruitmentStatus":"$status",""" +
                """"program":$programJson,"joinMode":"EXTERNAL"}"""
        // 근거형 이유(서버는 22자쯤까지 준다): 첫 카드는 긴 글로 칩이 깨지지 않는지 확인한다
        val first = if (n == 1) "관심 표시한 시리즈와 같은 분야예요" else fieldNames[fields[0]]
        val reasons = listOf(
            first,
            programLabel(kind),
            when (status) {
                "OPEN" -> "${to.monthValue}월 ${to.dayOfMonth}일 마감"
                "UPCOMING" -> "${from.monthValue}월 ${from.dayOfMonth}일 모집 시작"
                else -> "지난 기수 · 다음 기수는 팔로우로 알림"
            },
        )
            .joinToString(",") { "\"$it\"" }
        return """{"activity":$activity,"program":$programJson,"fields":[$fieldJson],""" +
            """"reasons":[$reasons],""" +
            """"bookmarked":${e.bookmarked},"liked":${e.bookmarked},"seen":${e.seen},""" +
            """"recruitmentAlert":${activityNo in alerted},""" +
            """"programFollowed":${program in followed},""" +
            """"activityCount":${e.activityCount}}"""
    }

    private fun programLabel(kind: String) = when (kind) {
        "BOOTCAMP" -> "부트캠프"
        "CONTEST" -> "공모전"
        "CONFERENCE" -> "컨퍼런스"
        "HACKATHON" -> "해커톤"
        "STUDY" -> "스터디"
        else -> "밋업"
    }

    private fun current(): MutableList<Entry> = bundle ?: mutableListOf<Entry>().also {
        if (scenario != "queueempty") repeat(INITIAL) { _ -> it.add(Entry(next++)) }
        bundle = it
    }

    private fun live() = current().filter { it.n !in removed }

    private fun bundleJson(): String {
        val items = live()
        return """{"date":"$today","items":[${items.joinToString(",") { itemJson(it) }}],""" +
            """"totalCount":${items.size},"seen":${items.count { it.seen }},"personalized":true}"""
    }

    private fun refill() {
        val list = current()
        if (scenario == "queueend") return
        var added = 0
        while (added < SIZE && next <= names.size) {
            list.add(Entry(next++))
            added++
        }
        if (added == 0) {
            // 새 후보가 떨어지면 이미 본 활동을 다시 넣는다(같은 활동은 마지막 자리 하나만)
            val again = live().filter { it.seen }.take(SIZE)
            again.forEach { list.remove(it) }
            again.forEach {
                list.add(Entry(it.n, seen = false, bookmarked = it.bookmarked, shift = it.shift))
            }
        }
    }

    private fun signal(body: String) {
        val json = Json.parseToJsonElement(body).jsonObject
        val id = json["activityId"]?.jsonPrimitive?.content ?: return
        val kind = json["kind"]?.jsonPrimitive?.content ?: return
        Log.d("FakeQueue", "signal $kind $id tag=${json["tagId"]?.jsonPrimitive?.content}")
        val n = id.takeLast(12).toInt() % 100
        when (kind) {
            // 관심 없어요(2026-11-23부터)와 시리즈 숨기기는 그 시리즈 전체를 뺀다
            "DISMISS", "HIDE_PROGRAM" -> {
                removed += n
                current().filter { it.n == n }.forEach { it.bookmarked = false }
            }

            // 자격 안 됨은 대표만 뺀다: 다른 후보가 있으면 다음 대표로 카드가 남는다
            "INELIGIBLE" -> current().filter { it.n == n }.forEach {
                it.shift++
                it.bookmarked = false
                if (it.activityCount < 1) removed += n else it.seen = true
            }

            "OPEN_DETAIL" -> Unit

            else -> current().filter { it.n == n }.forEach {
                it.seen = true
            }
        }
    }

    fun handle(request: Request): Response {
        val path = request.url.encodedPath
        return when {
            path == "/v1/bookmarks/me" -> {
                val marked = current().filter { it.bookmarked && it.n !in removed }.reversed()
                val items = marked.joinToString(",") { itemJson(it) }
                reply(
                    request,
                    200,
                    """{"items":[$items],"nextCursor":null,"totalCount":${marked.size}}""",
                )
            }

            // 찜하기 · 찜 취소(PUT · DELETE /v1/bookmarks/{activityId}): 이 실행 동안 기억한다
            path.startsWith("/v1/bookmarks/") -> {
                val n = path.substringAfterLast('/').takeLast(12).toInt() % 100
                Log.d("FakeQueue", "bookmark ${request.method} $n")
                current().filter { it.n == n }.forEach {
                    it.bookmarked = request.method == "PUT"
                    if (it.bookmarked) it.seen = true
                }
                reply(request, 204, "")
            }

            // 열리면 알림 · 시리즈 팔로우(PUT · DELETE): 이 실행 동안 기억한다
            path.startsWith("/v1/recruitment-alerts/") -> {
                // 열리면 알림은 대표 활동 번호(n + 100 * shift) 기준으로 기억한다
                val n = path.substringAfterLast('/').takeLast(12).toInt()
                Log.d("FakeQueue", "alert ${request.method} $n")
                if (request.method == "PUT") alerted += n else alerted -= n
                reply(request, 204, "")
            }

            path.startsWith("/v1/program-follows/") -> {
                val program = path.substringAfterLast('/').takeLast(12).toInt()
                Log.d("FakeQueue", "follow ${request.method} $program")
                val put = request.method == "PUT"
                if (put) followed += program else followed -= program
                reply(
                    request,
                    if (put) 200 else 204,
                    if (put) """{"followerCount":1,"following":true}""" else "",
                )
            }

            path == "/v1/me/recommendation-signals" -> {
                signal(Buffer().also { request.body?.writeTo(it) }.readUtf8())
                reply(request, 204, "")
            }

            scenario == "queuefail" -> reply(
                request,
                500,
                """{"status":500,"code":"INTERNAL_ERROR"}""",
            )

            path.endsWith("/refill") -> {
                refill()
                reply(request, 200, bundleJson())
            }

            else -> reply(request, 200, bundleJson())
        }
    }

    private fun reply(request: Request, code: Int, body: String): Response = Response.Builder()
        .request(request).protocol(Protocol.HTTP_1_1).code(code).message("fake")
        .body(body.toResponseBody("application/json".toMediaType()))
        .build()

    private companion object {
        const val INITIAL = 6
        const val SIZE = 3
    }
}
