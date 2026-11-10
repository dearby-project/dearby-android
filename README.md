# dearby-android

Dearby Android 앱입니다. Kotlin과 Jetpack Compose(Material 3)로 만들고, 화면은 [디자인 시안](https://claude.ai/artifact/NT7wjjRMjWdSkQn3D4GzS6)을 따릅니다. 지금은 탭 네 개(홈 · 발견 · 명함 · 내 프로필)와 빈 자리 화면, 테마, 서버 클라이언트, `dearby://` 받는 자리까지 있는 뼈대입니다.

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
- 의존성은 Gradle이 평소 받는 Google · Maven Central 저장소의 것만 쓰고 카탈로그에 적습니다: `navigation-compose`(탭 이동 · 타입 안전 라우트 · 탭별 상태 저장), `okhttp`(HTTP, 로그인 이슈가 인터셉터를 얹을 자리), `kotlinx-serialization-json`(+ 같은 Kotlin 버전의 직렬화 컴파일러 플러그인, 서버 JSON과 오류 본문), `kotlinx-coroutines-android`(클라이언트가 직접 쓰는 코루틴), `material-icons-core`(탭 아이콘. BOM이 정한 버전).
- 출시 서명 설정은 아직 없습니다. 서명 키와 비밀 값은 저장소에 두지 않습니다.

## 비밀 파일

SDK·서명에 쓰는 파일은 `secrets/`(커밋하지 않음)에 둡니다. 옛 배포 폴더에서 옮겨 왔고 아직 앱이 쓰지 않습니다. SDK·출시 서명을 붙일 때 아래 자리로 옮기거나 설정에서 읽습니다. 값은 README·커밋에 적지 않습니다.

| 파일 | 쓰는 곳 | 붙일 때 |
| --- | --- | --- |
| `google-services.json` | Firebase(푸시 등) | Google 서비스 Gradle 플러그인을 붙일 때 `app/`으로 옮깁니다 |
| `android-upload.jks` | Google Play 업로드 키(출시 서명) | 출시 서명 설정에서 읽습니다 |
| `signing.env` | 업로드 키의 경로 · 비밀번호 · 별칭 | 같은 곳 |
| `mobile.env` | `GOOGLE_SERVER_CLIENT_ID`(Credential Manager Google 로그인에서 서버가 검증하는 웹 클라이언트) | 로그인을 붙일 때 |

## 구조(FSD)

```
app/src/main/kotlin/io/wid/dearby/
  app/        MainActivity(edge to edge, singleTask, 링크 받기) · DearbyApp(테마 + 탭 막대 + 이동 조립)
    navigation/  Routes(탭 루트 라우트) · DeepLink(dearby:// 해석)
  views/      탭 루트 네 화면의 빈 자리: home · discover · cards · profile
  widgets/    tabbar: 탭 막대(DearbyTab, DearbyTabBar. 스크롤하면 숨는다)
  shared/
    ui/       DearbyTheme · DearbyColors · DearbyTypography · DearbyShapes · DearbyCard · DearbyMotion
    api/      ApiClient(OkHttp + kotlinx.serialization) · ApiException · ProblemDetail
```

- 웹과 같은 계층 이름(app · views · widgets · features · entities · shared)으로 패키지를 나누고 아래로만 참조합니다. 쓰는 계층만 만듭니다. 로그인은 `features`, 명함 · 활동 도메인은 `entities`에 만들어 갑니다.
- 웹은 Next의 pages와 겹치지 않게 FSD의 pages 계층을 views라 부르고, 앱도 같은 이름을 씁니다.

## 이동과 탭 막대

- 탭 루트(홈 · 발견 · 명함 · 내 프로필)에서만 아래 탭 막대(Material 3 NavigationBar)가 보이고 안쪽 화면에서는 숨깁니다. 새 안쪽 화면은 `app/navigation/Routes.kt`에 라우트를 더하면 막대가 저절로 빠집니다(탭 루트 라우트가 아니므로).
- 탭 루트에서 내용을 아래로 스크롤하면 막대가 숨고 위로 스크롤하면 다시 나옵니다(시안 ①-s). `DearbyApp`이 `BottomAppBarDefaults.exitAlwaysScrollBehavior`의 스크롤 상태를 Scaffold 전체에 연결하므로 탭 안의 `LazyColumn`이나 `verticalScroll`은 따로 할 일이 없습니다. 탭을 바꾸면 막대를 다시 냅니다. 한계: 스크롤이 없는 화면에서는 막대가 숨지 않고, 막대가 완전히 숨으면 안쪽 여백이 0이 되어 내용이 제스처 바 뒤까지 내려갑니다(Material 3 BottomAppBar와 같음). 화면은 자기 아래쪽 안전 영역을 `contentPadding`으로 직접 챙깁니다.
- 화면 전환은 모두 0.3초 안입니다. 탭 전환은 Material 3 fade through(`DearbyMotion`: 나감 90ms, 들어옴 210ms + 지연 90ms). 시스템이 하는 전환(예측형 뒤로 가기 등)은 그대로 둡니다. 새 애니메이션도 300ms를 넘기지 않습니다.
- 탭 이동은 탭마다 상태를 저장하고 복원합니다(`saveState` · `restoreState`).

### 딥 링크

매니페스트가 scheme `dearby`의 `VIEW`를 `MainActivity`로 받습니다(`singleTask`라 로그인 브라우저가 돌려보내도 새 화면을 쌓지 않고 열려 있는 화면의 `onNewIntent`로 들어옵니다). `app/navigation/DeepLink.kt`가 주소를 해석하고(iOS의 `DeepLink`와 같은 모양) `DearbyApp`이 처리합니다. 이동 그래프의 딥 링크(`navDeepLink`)에는 묶지 않았습니다. 로그인 시트가 받는 `dearby://auth/apple?code=…`나 로그인을 거쳐 이어지는 명함 저장 링크는 이동 그래프만으로 못 다루기 때문입니다.

- 지금 받는 것: 탭 루트 `dearby://home` · `discover` · `cards` · `profile`(경로 · 쿼리 없음).
- 받는 화면이 아직 없어 무시하는 것(`Unrecognized`): `dearby://cards/{id}…`(명함 교환), `dearby://auth/apple?code=…|error=…`(애플 웹 로그인 끝), `dearby://social-links/github`(GitHub 연결 콜백). 받는 이슈가 `DeepLink`의 case로 올립니다.
- 어느 앱이든 아무 값이나 실어 보낼 수 있으니 경로와 쿼리는 믿을 수 없는 입력입니다. case를 더할 때 모양과 길이를 엄격히 확인하고, `code` 같은 1회용 값이 든 주소는 로그에 남기지 않습니다.
- 회전이나 프로세스 재생성 뒤에는 처음 intent를 다시 처리하지 않습니다(`savedInstanceState == null`일 때만).

## 테마

시스템 설정을 따라 라이트 · 다크를 고릅니다(앱 안 설정 없음). 브랜드 청록을 쓰므로 동적 색(Material You)은 쓰지 않습니다. 값의 근거는 시안 설명 글의 "다크 모드" 노트(색 역할 표)와 "글자 계층 · 여백 · 배지와 모서리" 노트입니다.

- 색: `DearbyColors.kt`가 표를 그대로 옮긴 `lightColorScheme` · `darkColorScheme`입니다. 바탕 = background · surface, 면(시트 · 입력 · 검색) = surfaceContainer, 카드 = surfaceContainerHigh, 글자 = onSurface, 보조 글자 = onSurfaceVariant, 구분선 = outlineVariant, 청록 글자 · 아이콘 · 테두리 = primary, 민트 바탕 = primaryContainer(NavigationBar의 선택 알약은 secondaryContainer도 같은 값), 호박 = tertiary, 빨강 = error, 로고 상자 = surfaceContainerHighest. 청록 채움 면(CTA · D-day 배지 · 선택 칩)은 두 모드 모두 `TealFill`(#007F80)에 흰 글자(`OnTealFill`)입니다. 표대로 `surfaceContainerHighest`는 로고 상자(라이트 흰색)라서, 이 칸을 기본으로 쓰는 채움 `TextField`는 입력창을 만들 때 `colors`로 `surfaceContainer`(면)를 넘깁니다. 다크에서 primary(#2FB3B4) 위 흰 글자는 대비가 모자라 Material 3 기본 채움 버튼이 아니라 이 상수를 `containerColor`로 넘겨 씁니다.
- 글자: `DearbyTypography.kt`. Pretendard만, 열 가지 계층을 Material 3 열다섯 칸에 겹쳐 놓았고(대응표는 파일의 KDoc) 새 크기를 만들지 않습니다. 한국어는 단어 중간에서 줄을 바꾸지 않도록 `LineBreak.WordBreak.Phrase`를 모든 칸에 줍니다(한 곳 `KoreanLineBreak`). 이 설정은 Android 13(API 33) 이상에서만 효과가 있고, 한국어에서 시안이 바라는 어절 단위 줄바꿈이 되는지는 실기기에서 아직 확인하지 못했습니다.
- 모서리: `DearbyShapes.kt`. extraSmall 6(작은 마크) · small 12(썸네일 · 버튼 · 메뉴) · medium 16(상세 섹션 카드) · large 20(커버 · 배너 · 카드) · extraLarge 24(바텀 시트). 버튼과 배지는 캡슐입니다. Material 3 기본 shape가 이 표와 다른 컴포넌트는 `shape`를 직접 넘깁니다: `DropdownMenu`는 extraSmall(6)을 쓰므로 `MaterialTheme.shapes.small`(12)을, 칩은 small(12)을 쓰지만 시안은 캡슐입니다.
- 카드: `DearbyCard`. 라이트는 `ElevatedCard` elevation 1dp, 다크는 그림자 대신 0.5dp 흰색 6% 테두리입니다.

### 글꼴

Pretendard 1.3.9 가변 글꼴(`app/src/main/res/font/pretendard_variable.ttf`, 400 · 500 · 600 · 700)을 씁니다. 출처는 [orioncactus/pretendard](https://github.com/orioncactus/pretendard) 1.3.9이고 라이선스는 SIL Open Font License 1.1입니다. 라이선스 전문은 APK에도 실려 있습니다(`app/src/main/assets/licenses/Pretendard-OFL.txt`). 받은 파일을 바꾸지 않고 복사했습니다(SHA-256 `3090ccde0442bb347aa7685d9ba8b17436a60682df6e8f92a9a670de14056e22`, 디자인 시스템 · 웹의 Pretendard와 같은 배포본). 앱에서 가변 글꼴로 굵기를 고르는 방식은 API 26 이상에서 되고 minSdk가 26입니다. 파일이 6.7MB이고 APK에서는 압축되어 약 3MB 늘어납니다.

## 서버 클라이언트

`shared/api/ApiClient`는 OkHttp 위의 `suspend` 함수입니다(`get` · `post` · `postNoContent` · `delete`, 그 밖의 메서드는 `send`). 성공 본문은 JSON(모르는 칸은 무시)으로 읽고, 2xx가 아니면 서버의 오류 본문(RFC 9457 ProblemDetail)에서 `status` · `code` · `detail`을 뽑아 `ApiException`으로 던집니다. 본문이 JSON이 아닌 응답(프록시의 502 등)은 `code`와 `detail`이 null입니다. 네트워크 실패는 `IOException` 그대로입니다. `ApiClient(BuildConfig.DEARBY_API_ORIGIN)`로 만듭니다(아직 부르는 화면이 없어 만들어 두지 않았고, 로그인 이슈가 토큰 저장과 함께 조립합니다). 로그인 토큰 붙이기와 401 refresh는 서버 `docs/api/auth.md`의 규칙대로 로그인 이슈가 `OkHttpClient`에 `Interceptor`(토큰 붙이기)와 `Authenticator`(401 → refresh, 동시 요청은 한 번으로)를 달아 얹습니다. 요청마다 `authenticated = false`를 주면 `Authenticated` 태그가 실려, 인터셉터가 로그인 · refresh · nonce에는 Bearer를 붙이지 않을 수 있습니다(서버는 만료된 Bearer가 있으면 열린 경로도 401로 막습니다).
