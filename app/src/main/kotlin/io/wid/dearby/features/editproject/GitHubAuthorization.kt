package io.wid.dearby.features.editproject

import io.wid.dearby.shared.lib.sha256Base64Url
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl

// GitHub 인가 요청(서버 profile.md "GitHub 연결" 흐름 2번): PKCE(S256), 무작위 state, scope 없음. 연결(OAuth 앱)과 저장소 가져오기(GitHub App)는
// 주소 · 리디렉션이 같고 `client_id`만 다르다. android.*를 쓰지 않는다

/** 브라우저로 나가는 GitHub 인가의 목적 */
enum class GitHubFlow {
    /** GitHub 계정 연결(OAuth 앱) */
    Connect,

    /** 비공개 · 조직 저장소 가져오기(GitHub App) */
    Grant,
}

object GitHubAuthorization {
    /**
     * 서버 문서의 앱 예시값이다. GitHub 앱 설정의 콜백 주소와 서버의 `GITHUB_REDIRECT_URIS` · `GITHUB_APP_REDIRECT_URIS`에 글자 그대로 같아야 하고
     * 하나라도 다르면 서버가 400으로 거절한다(iOS와 같은 값)
     */
    const val REDIRECT_URI = "dearby://social-links/github"

    /**
     * 인가 주소. 연결은 로그인돼 있어도 연결할 계정을 고르게 한다(`prompt=select_account`). 가져오기는 이미 인가한 사용자는 화면 없이
     * 바로 돌아오고, 연결한 계정과 다른 계정을 고르면 서버가 409로 거절하므로 계정 고르기를 넣지 않는다.
     * 서버 문서의 인가 주소에는 `response_type`이 없어 넣지 않는다
     */
    fun authorizeUrl(flow: GitHubFlow, clientId: String, state: String, verifier: String): HttpUrl =
        HttpUrl.Builder()
            .scheme("https")
            .host("github.com")
            .addPathSegments("login/oauth/authorize")
            .addQueryParameter("client_id", clientId)
            .addQueryParameter("redirect_uri", REDIRECT_URI)
            .addQueryParameter("state", state)
            .addQueryParameter("code_challenge", sha256Base64Url(verifier))
            .addQueryParameter("code_challenge_method", "S256")
            .apply { if (flow == GitHubFlow.Connect) addQueryParameter("prompt", "select_account") }
            .build()

    /** GitHub App 설치 화면. 설치를 마친 뒤 어디로 돌아오는지는 GitHub App 설정의 첫 콜백 주소가 정한다 */
    fun installUrl(appName: String): String? =
        appName.takeIf { it.isNotEmpty() }?.let { "https://github.com/apps/$it/installations/new" }
}

/** 브라우저로 나간 GitHub 인가의 verifier와 state. 암호화 저장소에만 둔다. [userId]는 나간 사이 다른 계정이 되면 콜백을 버리려는 것이다 */
@Serializable
internal data class PendingGitHub(
    val userId: String,
    val flow: GitHubFlow,
    val verifier: String,
    val state: String,
)
