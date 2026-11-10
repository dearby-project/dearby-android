# dearby-android

Dearby Android 앱입니다. Kotlin과 Jetpack Compose(Material 3)로 만들고, 화면은 [디자인 시안](https://claude.ai/artifact/NT7wjjRMjWdSkQn3D4GzS6)을 따릅니다. 지금은 탭 네 개(홈 · 발견 · 명함 · 내 프로필)와 빈 자리 화면, 테마, 서버 클라이언트, `dearby://` 받는 자리, 로그인(Google · Apple · 디스코드)과 처음 프로필 만들기까지 있습니다.

## 실행

JDK 25와 Android SDK(플랫폼 37)가 필요합니다. 이 맥에서는 Android Studio에 들어 있는 JBR 25(`JAVA_HOME`)와 `~/Library/Android/sdk`를 씁니다.

```sh
./gradlew assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
```

| 명령 | 하는 일 |
| --- | --- |
| `./gradlew assembleDebug` | 디버그 APK 빌드 |
| `./gradlew ktlintCheck` | ktlint 서식 검사(루트와 app의 Kotlin · 빌드 스크립트) |
| `./gradlew ktlintFormat` | ktlint로 서식을 고친다. 고칠 수 없는 위반은 남겨 알린다 |
| `ktlint` | 같은 검사를 Homebrew CLI로(저장할 때 도는 것과 같은 1.8.0) |

- SDK 위치는 `ANDROID_HOME` 환경 변수나 `local.properties`의 `sdk.dir`로 알려 줍니다. `local.properties`는 Android Studio가 만들고 커밋하지 않습니다.
- 화면은 실기기 원격 디버깅으로만 확인하고 에뮬레이터는 띄우지 않습니다(AGENTS.md).
- 코드 모양은 `.editorconfig`를 따릅니다(ktlint intellij_idea 스타일, 4칸 들여쓰기, 줄 길이 100, `@Composable` 함수는 대문자로 시작). Android Studio도 이 파일의 `ij_*` 속성으로 정렬합니다. 줄 길이는 `max_line_length` 한 줄만 바꾸면 됩니다.
- 커밋할 때 `.githooks/pre-commit`이 `./gradlew ktlintCheck`로 전체를 검사하고, 걸리면 커밋을 막습니다. `./gradlew ktlintFormat`으로 고친 뒤 남은 위반은 손으로 고칩니다. 훅 경로는 빌드할 때 Gradle이 git에 연결해 둡니다(`core.hooksPath=.githooks`, 작업 `installGitHooks`). git 저장소가 아니거나 CI면 건너뜁니다.
- CI(`.github/workflows/ci.yml`)는 PR과 main 푸시에서 이 레포 전용 자체 호스트 러너로 ktlint와 `assembleDebug`를 돌립니다. 러너는 이 맥의 `~/Library/Android/sdk`를 쓰므로 플랫폼 37이 거기 있어야 합니다.

## 서버 주소

앱이 부르는 서버 주소는 빌드 설정 `DEARBY_API_ORIGIN`(API)과 `DEARBY_WEB_ORIGIN`(웹, 공유 링크 등)이고 코드에서는 `BuildConfig.DEARBY_API_ORIGIN` · `BuildConfig.DEARBY_WEB_ORIGIN`으로 읽습니다. 값은 `http(s)://호스트[:포트]` 모양입니다(경로 없이, 끝의 `/`는 지웁니다).

| 빌드 | 기본값 | 까닭 |
| --- | --- | --- |
| Debug | API `http://10.0.2.2:8080`, 웹 `http://10.0.2.2:3000` | 에뮬레이터에서 호스트(이 맥)의 로컬 서버입니다. 운영 서버가 아니므로 아무것도 안 넣은 Debug 빌드가 운영으로 나가지는 않습니다 |
| Release | API `https://api.dearby.wid.io.kr`, 웹 `https://dearby.wid.io.kr` | 운영 서버입니다 |

값을 넣는 법(앞의 것이 이깁니다):

1. Gradle 속성: `./gradlew assembleDebug -PDEARBY_API_ORIGIN=https://api.dearby.wid.io.kr -PDEARBY_WEB_ORIGIN=https://dearby.wid.io.kr`
2. 환경 변수: `DEARBY_API_ORIGIN=… DEARBY_WEB_ORIGIN=… ./gradlew assembleDebug`
3. `local.properties`(커밋하지 않음): `DEARBY_API_ORIGIN=…`

**실기기에 Debug를 설치할 때는 위 값을 반드시 넘깁니다.** 기본값(10.0.2.2)은 에뮬레이터용이라 실기기에서는 서버에 닿지 않고(2026-10-25 사고: 값 없이 설치해 API가 동작하지 않았음), 그때는 빌드 로그에 경고가 찍힙니다. 운영 서버를 쓰려면 위 운영 주소를, 이 맥의 로컬 서버를 쓰려면 `adb reverse tcp:8080 tcp:8080`(웹도 쓰면 `tcp:3000`도) 뒤 `http://localhost:8080` · `http://localhost:3000`을 넘기면 무선 연결에서도 LAN 주소 없이 됩니다. Debug 빌드만 `usesCleartextTraffic`을 켜서 http를 허용하고(`app/src/debug/AndroidManifest.xml`) Release는 `https`가 아니면 빌드가 실패합니다(`checkReleaseOrigins`). 주소가 모양에 맞지 않으면 둘 다 실패합니다. 주소를 바꾼 뒤에는 다시 빌드해 설치합니다(BuildConfig에 들어갑니다).

## 빌드 설정

- 버전은 `gradle/libs.versions.toml` 한곳에 적습니다. Gradle 버전은 래퍼(`gradle/wrapper/gradle-wrapper.properties`)에 있고, 받은 배포판을 SHA-256으로 확인합니다.
- Kotlin은 AGP 9의 내장 Kotlin으로 컴파일합니다. `org.jetbrains.kotlin.android` 플러그인은 쓰지 않습니다. AGP가 끌어오는 Kotlin Gradle 플러그인은 Compose 컴파일러 플러그인과 같은 버전(카탈로그의 `kotlin`)으로 올라갑니다.
- JDK: Gradle을 돌리고 컴파일하는 JDK는 25(툴체인으로 고정), 내는 바이트코드는 Android가 지원하는 Java 17입니다.
- applicationId와 namespace는 `io.wid.dearby`입니다. Google Play에 올라간 앱의 id를 이어 쓰므로 바꾸지 않습니다. versionCode는 스토어에 올릴 때마다 올립니다.
- 의존성은 Gradle이 평소 받는 Google · Maven Central 저장소의 것만 쓰고 카탈로그에 적습니다: `navigation-compose`(탭 이동 · 타입 안전 라우트 · 탭별 상태 저장), `okhttp`(HTTP, 세션이 토큰 붙이기와 refresh를 얹는다), `kotlinx-serialization-json`(+ 같은 Kotlin 버전의 직렬화 컴파일러 플러그인, 서버 JSON과 오류 본문), `kotlinx-coroutines-android`(클라이언트가 직접 쓰는 코루틴), `material-icons-core`(탭 아이콘. BOM이 정한 버전), `credentials` · `credentials-play-services-auth`(Credential Manager, Android 13 이하는 Play 서비스로 돈다) · `googleid`(Sign in with Google 요청과 ID 토큰), `browser`(Apple · 디스코드 로그인을 여는 Custom Tab).
- 출시 서명 설정은 아직 없습니다. 서명 키와 비밀 값은 저장소에 두지 않습니다.

## 비밀 파일

SDK·서명에 쓰는 파일은 `secrets/`(커밋하지 않음)에 둡니다. 옛 배포 폴더에서 옮겨 왔고 빌드가 직접 읽지 않습니다. SDK·출시 서명을 붙일 때 아래 자리로 옮기거나 설정에서 읽습니다. 값은 README·커밋에 적지 않습니다.

| 파일 | 쓰는 곳 | 붙일 때 |
| --- | --- | --- |
| `google-services.json` | Firebase(푸시 등) | Google 서비스 Gradle 플러그인을 붙일 때 `app/`으로 옮깁니다 |
| `android-upload.jks` | Google Play 업로드 키(출시 서명) | 출시 서명 설정에서 읽습니다 |
| `signing.env` | 업로드 키의 경로 · 비밀번호 · 별칭 | 같은 곳 |
| `mobile.env` | `GOOGLE_SERVER_CLIENT_ID`(Credential Manager Google 로그인에서 서버가 검증하는 웹 클라이언트) | 그 값을 빌드 설정 `DEARBY_GOOGLE_SERVER_CLIENT_ID`로 넣습니다(아래 "로그인") |

## 구조(FSD)

```
app/src/main/kotlin/io/wid/dearby/
  app/        DearbyApplication(앱 범위 객체 조립 AppGraph) · MainActivity(edge to edge, singleTask, 링크 · 로그인 콜백 받기)
              · DearbyApp(테마 + 탭 막대 + 이동 + 로그인 · 프로필 만들기 시트 조립)
    navigation/  Routes(탭 루트 라우트) · DeepLink(dearby:// · 디스코드 콜백 해석)
  views/      탭 루트 네 화면의 빈 자리: home · discover · cards · profile(로그인 · 로그아웃 자리)
  widgets/    tabbar: 탭 막대(DearbyTab, DearbyTabBar. 스크롤하면 숨는다)
  features/
    auth/          로그인 시트와 제공자별 흐름(SignInController · LoginSheet · Pkce)
    createprofile/ 처음 프로필 만들기(ProfileOnboarding · CreateProfileSheet)
  entities/
    session/  Session(로그인 상태 · 토큰 보관 · Bearer 붙이기 · 401 refresh · 로그아웃)
    profile/  ProfileApi(내 프로필 · 만들기 · 핸들 확인) · Handle(핸들 형식)
  shared/
    ui/       DearbyTheme · DearbyColors · DearbyTypography · DearbyShapes · DearbyCard · DearbyMotion
    api/      ApiClient(OkHttp + kotlinx.serialization) · ApiException · ProblemDetail
    storage/  SecureStorage · SecureStore(Android Keystore로 암호화한 작은 저장소)
```

- 웹과 같은 계층 이름(app · views · widgets · features · entities · shared)으로 패키지를 나누고 아래로만 참조합니다. 쓰는 계층만 만듭니다. 같은 계층끼리는 참조하지 않아, 로그인 뒤 프로필 확인처럼 두 기능을 잇는 일은 `app`(AppGraph · DearbyApp)이 합니다. Kotlin 패키지 이름에 `-`를 쓸 수 없어 웹의 `create-profile`은 `createprofile`입니다.
- 웹은 Next의 pages와 겹치지 않게 FSD의 pages 계층을 views라 부르고, 앱도 같은 이름을 씁니다.

## 이동과 탭 막대

- 탭 루트(홈 · 발견 · 명함 · 내 프로필)에서만 아래 탭 막대(Material 3 NavigationBar)가 보이고 안쪽 화면에서는 숨깁니다. 새 안쪽 화면은 `app/navigation/Routes.kt`에 라우트를 더하면 막대가 저절로 빠집니다(탭 루트 라우트가 아니므로).
- 탭 루트에서 내용을 아래로 스크롤하면 막대가 숨고 위로 스크롤하면 다시 나옵니다(시안 ①-s). `DearbyApp`이 `BottomAppBarDefaults.exitAlwaysScrollBehavior`의 스크롤 상태를 Scaffold 전체에 연결하므로 탭 안의 `LazyColumn`이나 `verticalScroll`은 따로 할 일이 없습니다. 탭을 바꾸면 막대를 다시 냅니다. 한계: 스크롤이 없는 화면에서는 막대가 숨지 않고, 막대가 완전히 숨으면 안쪽 여백이 0이 되어 내용이 제스처 바 뒤까지 내려갑니다(Material 3 BottomAppBar와 같음). 화면은 자기 아래쪽 안전 영역을 `contentPadding`으로 직접 챙깁니다.
- 화면 전환은 모두 0.3초 안입니다. 탭 전환은 Material 3 fade through(`DearbyMotion`: 나감 90ms, 들어옴 210ms + 지연 90ms). 시스템이 하는 전환(예측형 뒤로 가기 등)은 그대로 둡니다. 새 애니메이션도 300ms를 넘기지 않습니다.
- 탭 이동은 탭마다 상태를 저장하고 복원합니다(`saveState` · `restoreState`).

### 딥 링크

매니페스트가 scheme `dearby`와 디스코드 로그인 콜백 scheme(`discord-<Client ID>`)의 `VIEW`를 `MainActivity`로 받습니다(`singleTask`라 로그인 브라우저가 돌려보내도 새 화면을 쌓지 않고 열려 있는 화면의 `onNewIntent`로 들어옵니다). `app/navigation/DeepLink.kt`가 주소를 해석하고(iOS의 `DeepLink`와 같은 모양), 로그인 콜백은 `MainActivity`가 바로 로그인 쪽(`SignInController`)으로, 나머지는 `DearbyApp`이 처리합니다. 이동 그래프의 딥 링크(`navDeepLink`)에는 묶지 않았습니다. 로그인 시트가 받는 `dearby://auth/apple?code=…`나 로그인을 거쳐 이어지는 명함 저장 링크는 이동 그래프만으로 못 다루기 때문입니다.

- 지금 받는 것: 탭 루트 `dearby://home` · `discover` · `cards` · `profile`(경로 · 쿼리 없음), 애플 웹 로그인 끝 `dearby://auth/apple?code=<UUID>` 또는 `?error=cancelled|failed`(둘 중 하나만), 디스코드 로그인 끝 `discord-<Client ID>:/authorize/callback?code=…&state=…`(또는 `error=…&state=…`, `iss`가 있으면 `https://discord.com`). 모르는 쿼리 이름이 있거나 같은 이름이 두 번 오거나 모양 · 길이가 틀리면 `Unrecognized`입니다.
- 받는 화면이 아직 없어 무시하는 것(`Unrecognized`): `dearby://cards/{id}…`(명함 교환), `dearby://social-links/github`(GitHub 연결 콜백). 받는 이슈가 `DeepLink`의 case로 올립니다.
- 어느 앱이든 아무 값이나 실어 보낼 수 있으니 경로와 쿼리는 믿을 수 없는 입력입니다. case를 더할 때 모양과 길이를 엄격히 확인하고, `code` 같은 1회용 값이 든 주소는 로그에 남기지 않습니다.
- 회전이나 프로세스 재생성 뒤에는 처음 intent의 링크를 다시 처리하지 않습니다(`savedInstanceState == null`일 때만). 로그인 콜백은 예외입니다(아래 "로그인").

## 테마

시스템 설정을 따라 라이트 · 다크를 고릅니다(앱 안 설정 없음). 브랜드 청록을 쓰므로 동적 색(Material You)은 쓰지 않습니다. 값의 근거는 시안 설명 글의 "다크 모드" 노트(색 역할 표)와 "글자 계층 · 여백 · 배지와 모서리" 노트입니다.

- 색: `DearbyColors.kt`가 표를 그대로 옮긴 `lightColorScheme` · `darkColorScheme`입니다. 바탕 = background · surface, 면(시트 · 입력 · 검색) = surfaceContainer, 카드 = surfaceContainerHigh, 글자 = onSurface, 보조 글자 = onSurfaceVariant, 구분선 = outlineVariant, 청록 글자 · 아이콘 · 테두리 = primary, 민트 바탕 = primaryContainer(NavigationBar의 선택 알약은 secondaryContainer도 같은 값), 호박 = tertiary, 빨강 = error, 로고 상자 = surfaceContainerHighest. 청록 채움 면(CTA · D-day 배지 · 선택 칩)은 두 모드 모두 `TealFill`(#007F80)에 흰 글자(`OnTealFill`)입니다. 표대로 `surfaceContainerHighest`는 로고 상자(라이트 흰색)라서, 이 칸을 기본으로 쓰는 채움 `TextField`는 입력창을 만들 때 `colors`로 `surfaceContainer`(면)를 넘깁니다. 다크에서 primary(#2FB3B4) 위 흰 글자는 대비가 모자라 Material 3 기본 채움 버튼이 아니라 이 상수를 `containerColor`로 넘겨 씁니다.
- 글자: `DearbyTypography.kt`. Pretendard만, 열 가지 계층을 Material 3 열다섯 칸에 겹쳐 놓았고(대응표는 파일의 KDoc) 새 크기를 만들지 않습니다. 한국어는 단어 중간에서 줄을 바꾸지 않도록 `LineBreak.WordBreak.Phrase`를 모든 칸에 줍니다(한 곳 `KoreanLineBreak`). 이 설정은 Android 13(API 33) 이상에서만 효과가 있고, 한국어에서 시안이 바라는 어절 단위 줄바꿈이 되는지는 실기기에서 아직 확인하지 못했습니다.
- 모서리: `DearbyShapes.kt`. extraSmall 6(작은 마크) · small 12(썸네일 · 버튼 · 메뉴) · medium 16(상세 섹션 카드) · large 20(커버 · 배너 · 카드) · extraLarge 24(바텀 시트). 버튼과 배지는 캡슐입니다. Material 3 기본 shape가 이 표와 다른 컴포넌트는 `shape`를 직접 넘깁니다: `DropdownMenu`는 extraSmall(6)을 쓰므로 `MaterialTheme.shapes.small`(12)을, 칩은 small(12)을 쓰지만 시안은 캡슐입니다.
- 카드: `DearbyCard`. 라이트는 `ElevatedCard` elevation 1dp, 다크는 그림자 대신 0.5dp 흰색 6% 테두리입니다.

### 글꼴

Pretendard 1.3.9 가변 글꼴(`app/src/main/res/font/pretendard_variable.ttf`, 400 · 500 · 600 · 700)을 씁니다. 출처는 [orioncactus/pretendard](https://github.com/orioncactus/pretendard) 1.3.9이고 라이선스는 SIL Open Font License 1.1입니다. 라이선스 전문은 APK에도 실려 있습니다(`app/src/main/assets/licenses/Pretendard-OFL.txt`). 받은 파일을 바꾸지 않고 복사했습니다(SHA-256 `3090ccde0442bb347aa7685d9ba8b17436a60682df6e8f92a9a670de14056e22`, 디자인 시스템 · 웹의 Pretendard와 같은 배포본). 앱에서 가변 글꼴로 굵기를 고르는 방식은 API 26 이상에서 되고 minSdk가 26입니다. 파일이 6.7MB이고 APK에서는 압축되어 약 3MB 늘어납니다.

## 서버 클라이언트

`shared/api/ApiClient`는 OkHttp 위의 `suspend` 함수입니다(`get` · `post` · `postNoContent` · `delete`, 그 밖의 메서드는 `send`). 성공 본문은 JSON(모르는 칸은 무시)으로 읽고, 2xx가 아니면 서버의 오류 본문(RFC 9457 ProblemDetail)에서 `status` · `code` · `detail`을 뽑아 `ApiException`으로 던집니다. 본문이 JSON이 아닌 응답(프록시의 502 등)은 `code`와 `detail`이 null입니다. 네트워크 실패는 `IOException` 그대로입니다. 앱에 하나뿐인 `ApiClient`는 `AppGraph`가 `Session.http`로 만들어 두고 기능에 넘깁니다. 로그인한 사용자용 경로는 그대로 부르면 세션이 Bearer를 붙이고 401이면 refresh합니다(아래 "로그인"의 세션). 요청마다 `authenticated = false`를 주면 `Authenticated` 태그가 실려 Bearer를 붙이지 않고 refresh도 하지 않습니다. 로그인 · nonce처럼 토큰 없이 부르는 경로에 씁니다(서버는 만료된 Bearer가 있으면 열린 경로도 401로 막습니다).

## 로그인

Google · Apple · 디스코드 세 가지입니다([서버 auth.md](https://github.com/fixabley/dearby-server/blob/main/docs/api/auth.md)). 로그인 시트(`features/auth/LoginSheet`, Material 3 바텀 시트)와 프로필 만들기 시트는 `DearbyApp`에 하나씩 있고, 지금은 내 프로필 탭이 로그아웃 상태면 `로그인`, 로그인 상태면 `로그아웃`(프로필이 없으면 `프로필 만들기`도)을 보입니다. 내 프로필 · 설정 화면은 뒤 이슈가 만듭니다.

| 제공자 | 흐름 | 앱에 넣는 값 |
| --- | --- | --- |
| Google | `POST /v1/auth/google/nonce` → Credential Manager의 Sign in with Google(`GetSignInWithGoogleOption`, 그 nonce를 그대로) → 받은 ID 토큰과 nonce를 `POST /v1/auth/google`로 | `DEARBY_GOOGLE_SERVER_CLIENT_ID`: 서버 `GOOGLE_CLIENT_IDS`에 든 웹 OAuth 클라이언트 id |
| Apple | 웹 방식. verifier(32바이트 난수 base64url)를 만들어 해시를 `POST /v1/auth/apple-web/start`로 맡기고, 받은 애플 인가 주소(`https://appleid.apple.com`일 때만)를 Custom Tab으로 연다 → 서버 콜백이 `dearby://auth/apple?code=`로 돌려보내면 code와 verifier로 `POST /v1/auth/apple-web` | 없음(서버가 인가 주소를 만든다) |
| 디스코드 | PKCE. verifier · S256 challenge · state를 만들어 디스코드 인가 주소(`scope=openid identify email`)를 Custom Tab으로 연다 → `discord-<Client ID>:/authorize/callback`으로 돌아오면 state를 확인하고 `POST /v1/auth/discord {code, codeVerifier, redirectUri}` | `DEARBY_DISCORD_CLIENT_ID`: 디스코드 앱의 숫자 Client ID |

- 값은 서버 주소와 같은 방법(`-P` 속성 > 환경 변수 > `local.properties`)으로 넣고 Debug · Release가 같습니다. 공개 값이지만 코드 · README에 적지 않습니다. 모양이 틀리면 빌드가 실패하고, 없으면 그 버튼을 숨깁니다. 서버가 그 제공자를 꺼 두면(503 `PROVIDER_DISABLED`) 그 실행 동안 버튼을 숨깁니다. 쓸 수 있는 제공자가 하나도 없으면 내 프로필 탭의 `로그인` 버튼도 숨기고 열려 있던 시트는 닫습니다(CTA 없는 시트를 남기지 않는다).
- 로그인 요청에는 Bearer를 붙이지 않습니다. nonce · 로그인은 `authenticated = false`로 부르고, refresh · 로그아웃은 세션이 인터셉터 없는 클라이언트로 직접 보냅니다.
- 취소(Credential Manager 취소, 애플 `error=cancelled`, 디스코드 `error=access_denied`, 브라우저를 닫고 돌아옴)는 알리지 않고 버튼만 다시 풉니다. 실패는 시트 아래 한 줄(서버 `detail`이 있으면 그 문장)로 알리고, 시트가 닫힌 채 콜백이 실패하면 시트를 열어 알립니다.
- 버튼은 같은 폭 · 높이 48의 캡슐입니다. Google은 지침의 바탕(라이트 #FFFFFF · 다크 #131314)과 테두리에 공식 "G"(`res/drawable(-night)-nodpi/google_g.png`), Apple은 라이트 검정 · 다크 흰 버튼에 글자만(Apple 로고 자산이 아직 없다), 디스코드는 블러플(#5865F2) 바탕에 흰 공식 심볼(`res/drawable/discord_symbol.xml`)입니다. 순서는 Android 관례로 Google · Apple · 디스코드입니다. 글자는 앱 글꼴(Pretendard 15/600)이라 Google 지침의 Roboto Medium 14와 다릅니다.
- Google "G"는 Google이 공개한 signin-assets.zip의 `PNG @4x` 라이트 · 다크 버튼에서 G 영역 80×80만 잘라 낸 그림으로 iOS와 같은 파일입니다(SHA-256 라이트 `232f08aa…1fd2da` · 다크 `778712f3…eacd14`, 출처와 사용 조건은 옛 모노레포 `shared/assets/prototype/google-sign-in/README.md`). 모서리에 바탕색이 들어 있어 버튼 바탕을 바꾸지 않습니다. 디스코드 심볼은 디자인 시스템 `icons.ts`의 `discord` 경로(디스코드 브랜드 페이지 공식 심볼)를 그대로 옮겼습니다.

### 제공자 설정

실제 로그인에는 콘솔 등록과 위 두 값이 필요합니다. 키 값은 저장소에 두지 않습니다.

- Google: 서버 `GOOGLE_CLIENT_IDS`에 든 웹 OAuth 클라이언트와 같은 Google Cloud 프로젝트에 Android 유형 OAuth 클라이언트를 만듭니다(패키지 `io.wid.dearby`, 서명 인증서 SHA-1). 서명마다 하나씩입니다: Debug 키(`~/.android/debug.keystore`), 업로드 키(`secrets/android-upload.jks`), Play 앱 서명 키(Play Console의 앱 무결성). 앱은 이 Android 클라이언트 id를 쓰지 않고 웹 클라이언트 id를 `DEARBY_GOOGLE_SERVER_CLIENT_ID`로 넣습니다(`secrets/mobile.env`의 `GOOGLE_SERVER_CLIENT_ID`와 같은 값).
- Apple: 서버의 `APPLE_SERVICES_ID` · `APPLE_CALLBACK_URL`(Services ID의 Return URL, 서버의 `/v1/auth/apple-web/callback`)이 있어야 하고 Services ID가 `APPLE_CLIENT_IDS`에 있어야 합니다(서버 auth.md). 앱에 넣을 값은 없습니다.
- 디스코드: 개발자 포털 > OAuth2 > Redirects와 서버 `DISCORD_REDIRECT_URIS`에 `discord-<Client ID>:/authorize/callback`을 넣습니다(iOS와 같은 값). 같은 Client ID를 `DEARBY_DISCORD_CLIENT_ID`로 넣습니다.

### 브라우저 흐름(Apple · 디스코드)과 위조 콜백

- 떠나기 전 verifier(디스코드는 state도)를 `SecureStore`에 둡니다(아래 "토큰 보관"과 같은 암호화). Custom Tab에 있는 동안 앱 프로세스가 끝나도 돌아와서 이어집니다. 콜백 하나에 한 번, 서버를 부르기 전에 꺼내 지웁니다(같은 콜백이 다시 와도 한 번만 처리). 다음 로그인 시작이 덮어쓰고, 만료는 서버가 판단합니다(결과 code가 만료됐으면 401, 처음부터 다시).
- 어느 앱이든 `dearby://auth/apple?code=…`나 디스코드 콜백 주소를 보낼 수 있습니다. 대기 중인 그 제공자의 로그인이 없거나 다른 제공자로 로그인하는 중이면 무시합니다. 로그인을 시작할 때 전에 버려진 대기 로그인을 지웁니다. 애플 `error` 콜백은 대기 로그인을 지우지 않아, 다른 앱이 보낸 `error=cancelled`가 뒤에 올 진짜 code를 막지 못합니다(버튼은 풀린다). 디스코드는 state가 보낸 값과 같아야 받고, code는 PKCE verifier 없이는 바꿀 수 없습니다. 애플은 서버가 state를 돌려주지 않는 대신 결과 code를 verifierHash에 묶어 두어, 다른 사람의 code를 넣어도 이 기기의 verifier로는 401입니다(로그인 CSRF 막힘).
- 콜백은 `MainActivity.onNewIntent`가 화면을 그리기 전에 바로 넘깁니다. 그래서 브라우저를 그냥 닫고 돌아온 경우(`onResume`에 콜백 없음)와 구분해 버튼을 풉니다. Custom Tab을 연 뒤에만 이렇게 풀고(Credential Manager 화면도 `onResume`을 부른다) 대기 중인 로그인은 지우지 않습니다.
- 다른 링크와 달리 로그인 콜백은 `onCreate`의 `savedInstanceState`가 있어도 넘깁니다. 브라우저에 있는 동안 프로세스가 끝났다가 다시 만들어지는 경로가 어느 쪽으로 오는지 실기기에서 아직 확인하지 못했습니다. 넘긴 뒤에는 화면의 intent 주소를 비워 화면 회전에서 다시 꺼내지 않습니다.
- 알려진 한계: 콜백으로 앱이 새로 시작된 뒤 백그라운드에서 프로세스가 끝나 복원되면 시스템이 처음 intent(그 콜백)를 다시 줍니다. 그 사이 새 애플 로그인을 시작했다면 옛 code가 새 verifier로 가서 401로 실패하고 그 시도를 다시 해야 합니다(디스코드는 state가 달라 걸러진다). 서버가 애플 웹 방식에서 앱 state를 돌려주면 풀립니다.
- 애플 웹 방식은 https Return URL만 받아 로컬 서버로는 끝까지 확인할 수 없습니다(서버 auth.md).

### 세션과 토큰

- `entities/session/Session`이 로그인 상태(`SessionState`)와 토큰을 가집니다. 앱이 시작할 때 저장된 토큰이 있으면 서버에 묻지 않고 로그인 상태로 시작합니다.
- 로그인한 사용자용 요청에는 `Authorization: Bearer`를 붙입니다(API 주소의 호스트로 가는 요청만). 401이면 `Authenticator`가 refresh를 한 번 하고 같은 요청을 한 번만 다시 보냅니다. 401은 핸들러에 닿기 전이라 POST도 다시 보내도 됩니다.
- 동시에 여러 요청이 401을 받아도 refresh는 한 번입니다. refresh는 잠금을 쥔 채 돌고, 기다린 요청은 자기가 보낸 토큰이 이 로그인에서 refresh로 바뀐 옛 토큰이면 새 토큰으로 바로 다시 보냅니다(서버가 refresh token을 회전시켜 같은 토큰으로 두 번 하면 두 번째는 401이다). 그 사이 로그아웃하거나 다른 계정으로 로그인했으면 다시 보내지 않습니다(앞 계정의 요청이 뒤 계정 토큰으로 가지 않게). Bearer 없이 나간 요청도 다시 보내지 않습니다.
- refresh가 401이면 토큰을 지우고 로그아웃 상태가 됩니다. 그 밖의 실패(네트워크 오류 · 5xx · 400)면 토큰을 남기고 원래 401을 돌려줍니다. refresh 본문은 한 번만 보냅니다(OkHttp `isOneShot`): 보낸 뒤 연결이 끊겼을 때 OkHttp가 같은 refresh token을 저절로 다시 보내 스스로 401을 맞지 않게 합니다.
- access token(1분)을 미리 refresh하지는 않습니다(계약대로 401일 때만). 그래서 1분 넘게 쉬었다 부르면 요청이 한 번 더 오갑니다.
- 로그아웃은 이 기기의 토큰을 먼저 지우고 `POST /v1/auth/logout`을 기다리지 않고 보냅니다(실패해도 로그아웃은 됩니다). 진행 중이던 refresh가 끝난 뒤의(회전된) refresh token으로 보냅니다.
- 알려진 한계: 서버가 refresh token을 회전시킨 뒤 응답을 받지 못했거나 저장하기 전에 앱이 끝나면 저장된 옛 토큰은 이미 폐기돼 다음 실행에서 로그아웃됩니다(서버에 회전 유예가 없다). 앱 시작 때 토큰을 메인 스레드에서 읽고(Keystore 복호화) 콜백의 대기 로그인도 메인 스레드에서 꺼냅니다. Keystore 일시 오류로 시작 때 읽지 못하면 로그아웃 상태로 시작하고, 다시 로그인하면 옛 refresh token은 서버에 폐기를 알리지 않고 덮어씁니다.

### 토큰 보관

- `shared/storage/SecureStore`: Android Keystore의 AES-256-GCM 키(앱 밖으로 나가지 않음)로 값마다 암호화해 SharedPreferences `secure.xml`에 둡니다. 값의 이름을 AAD로 묶어 다른 이름 자리로 옮겨 놓은 암호문은 풀리지 않습니다. 다시 풀 수 없는 값(키 없음 · 무효화 · 태그 불일치 · 모양이 틀림)은 지우고, Keystore의 일시 오류로는 지우지 않습니다. 평문 SharedPreferences에는 아무것도 두지 않습니다. `security-crypto`(EncryptedSharedPreferences)는 폐기 예정이라 쓰지 않았습니다.
- 백업: `secure.xml`을 자동 백업과 기기 이전에서 뺍니다(`res/xml/data_extraction_rules.xml` API 31 이상, `res/xml/backup_rules.xml` API 30 이하). Keystore 키는 원래 백업되지 않아 다른 기기에 복원돼도 풀 수 없습니다.
- 토큰 · code · Authorization 헤더 · 콜백 주소는 로그에 남기지 않습니다. 앱에 로그 호출과 OkHttp 로깅 인터셉터가 없습니다. 성공 본문의 모양이 틀리면 `ApiClient`가 본문 조각이 실린 직렬화 예외 대신 `UnexpectedBodyException`(메시지에 본문 없음)을 던집니다.

### 처음 프로필 만들기

- 로그인 직후 `GET /v1/profiles/me`가 404 `PROFILE_NOT_FOUND`면 로그인 시트가 다 내려간 뒤 프로필 만들기 시트를 엽니다(서버 profile.md "아직 없을 때"). 새로 시작해 로그인 상태를 되찾은 것은 로그인 직후가 아니라 열지 않고, 내 프로필 탭에 올 때 묻고 `프로필 만들기` 버튼을 보입니다. 로그아웃하면 닫고 잊습니다.
- 핸들과 이름만 받습니다. 핸들은 `@` 뒤에 소문자로 바꿔 받고, 형식(3~20자, 영문 소문자 · 숫자 · 밑줄 · 마침표, 마침표는 처음 · 끝 · 연속 불가)이 맞을 때만 입력이 0.3초 멈추면 `GET /v1/profiles/handle/{handle}`로 묻습니다. 쓸 수 있으면 칸 끝에 청록 체크, 아니면 칸 아래 안내가 빨강(형식 · 예약어 · 사용 중 · 확인 실패)입니다. 저장할 때의 400 `HANDLE_*` · 409 `HANDLE_TAKEN`도 같은 자리에 보입니다.
- 이름은 연결된 로그인(`GET /v1/identities/me`)의 이름으로 미리 채우고 30자(유니코드 문자)까지 받습니다.
- `만들기`로 `POST /v1/profiles {handle, name}`, `나중에`나 바깥 누르기로 닫습니다. 409 `PROFILE_ALREADY_EXISTS`(다른 기기에서 먼저 만듦)는 만든 것으로 봅니다.
