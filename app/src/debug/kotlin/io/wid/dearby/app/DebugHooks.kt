package io.wid.dearby.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.res.AssetManager
import android.os.Bundle
import android.os.Process
import androidx.core.content.edit
import io.wid.dearby.shared.storage.SecureStorage
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Debug 빌드에만 있는 화면 확인용 가짜 데이터(README "가짜 데이터로 화면 보기"). 켜면 로그인한 것처럼 시작하고 서버 요청을 하나도
// 내보내지 않는다: 모든 요청에 src/debug/assets/fake의 고정 응답을 돌려준다. Release에는 src/release의 빈 구현이 들어간다.
// 켜기: adb shell am start -n io.wid.dearby/.app.FakeModeActivity --ez on true [--es scenario redeemed]  (끄기: --ez on false)

private const val PREFS = "debug_fake"

private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

internal fun debugStorage(app: Application, real: SecureStorage): SecureStorage =
    if (prefs(app).getBoolean("on", false)) FakeSessionStorage(real) else real

internal fun debugHttpClient(app: Application): OkHttpClient =
    if (prefs(app).getBoolean("on", false)) {
        OkHttpClient.Builder()
            .addInterceptor(FakeServer(app.assets, prefs(app).getString("scenario", null)))
            .build()
    } else {
        OkHttpClient()
    }

/** 가짜 모드를 켜고 끈다. 앱 범위 객체가 이미 만들어졌으므로 값을 적은 뒤 프로세스를 끝낸다(다음 실행부터 먹는다) */
class FakeModeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs(this).edit(commit = true) {
            putBoolean("on", intent.getBooleanExtra("on", true))
            putString("scenario", intent.getStringExtra("scenario"))
        }
        finishAndRemoveTask()
        Process.killProcess(Process.myPid())
    }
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
// [scenario]가 `redeemed`면 코드 상태를 처음 물을 때 한 번 "찍혔다"고 답한다(교환 알림 카드 확인용)
private class FakeServer(private val assets: AssetManager, private val scenario: String?) :
    Interceptor {
    private var polls = 0

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        val path = url.encodedPath
        val file = when {
            request.method == "DELETE" -> ""

            path == "/v1/profiles/me" -> "profile"

            path == "/v1/profiles/me/activities" -> "profile-activities"

            path == "/v1/projects/me" -> "projects"

            path == "/v1/identities/me" -> "empty-list"

            path == "/v1/my-activities" -> "empty-list"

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

            // 모집 예정인 가짜 활동의 id는 aaaa로 시작한다
            path.startsWith("/v1/activities/aaaa") -> "activity-upcoming"

            path.startsWith("/v1/activities/") -> "activity"

            path == "/v1/cards/me" -> "cards"

            path == "/v1/cards/suggested" -> "card-suggested"

            path.startsWith("/v1/cards") -> "card"

            path == "/v1/card-exchange-codes" -> "code"

            path == "/v1/card-exchange-codes/current" ->
                if (scenario == "redeemed" && polls++ == 0) "code-used" else "code-active"

            path == "/v1/received-cards" -> "received-cards"

            path.endsWith("000000000003") -> "received-card-bare"

            path.startsWith("/v1/received-cards/") -> "received-card"

            path == "/v1/card-exchanges" -> "received-card"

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
