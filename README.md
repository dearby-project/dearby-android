# dearby-android

Dearby Android 앱입니다. Kotlin과 Jetpack Compose(Material 3)로 만들고, 화면은 [디자인 시안](https://claude.ai/artifact/NT7wjjRMjWdSkQn3D4GzS6)을 따릅니다. 지금은 탭 네 개(홈 · 발견 · 명함 · 내 프로필)와 빈 자리 화면, 테마, 서버 클라이언트, `dearby://` 받는 자리, 로그인(Google · Apple · 디스코드), 처음 프로필 만들기, 내 프로필 탭과 다른 사람 프로필(보기만), 프로필 수정, 설정(계정 · 연결된 로그인 · 탈퇴 · 권한 · 화면 모드 · 지원팀 문의)까지 있습니다.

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
    navigation/  Routes(탭 루트 라우트 · 다른 사람 프로필 라우트) · DeepLink(dearby:// · 디스코드 콜백 해석)
  views/      탭 루트 네 화면: home · discover · cards(빈 자리) · profile(내 프로필 탭) · 안쪽 화면 userprofile(다른 사람 프로필) · settings(설정 · 계정 · 권한 · 화면 모드)
  widgets/    tabbar: 탭 막대(DearbyTab, DearbyTabBar. 스크롤하면 숨는다)
  features/
    auth/          로그인 시트와 제공자별 흐름 · 설정의 연결(SignInController · LoginSheet · Pkce)
    changehandle/  핸들 바꾸기 시트
    editprofile/   프로필 수정의 항목 시트: 연락처 · SNS(ProfileEntrySheet) · 링크(ProfileLinkSheet) · 연결된 GitHub 디스코드(ConnectedEntrySheet) · 시트 틀(EntrySheetFrame) · 저장 실패 문구(ProfileSave)
    createprofile/ 처음 프로필 만들기(ProfileOnboarding · CreateProfileSheet)
    inquiry/       지원팀 문의 시트(InquiryApi · InquirySheet)
  entities/
    session/  Session(로그인 상태 · 토큰 보관 · Bearer 붙이기 · 401 refresh · 로그아웃) · AccountApi(탈퇴)
    identity/ Identity · IdentityApi(연결된 로그인 목록 · 해제) · IdentityStore
    profile/  ProfileApi(내 프로필 · 다른 사람 프로필 · 만들기 · 고치기 · 핸들 확인) · Profile(응답 모양) · ProfileLinks(연락처 · 소셜 링크를 아이콘 줄 · 이메일 전화 줄로) · ProfileEdit(고치기 본문 · 입력 정리 · 항목 종류 · 저장 실패 분류) · ui/HandleField(핸들 입력 칸)
              · MyProfileStore(내 프로필을 나눠 쓴다 · 저장은 한 번에 하나) · Handle(핸들 형식) · ui/ProfileSummary(프로필 머리) · ui/Avatar(첫 글자 원) · 서비스 로고
    project/  Project(응답 모양 · 작업 기간) · ProjectApi(내 프로젝트) · MyProjectsStore · ui/ProjectRow
  shared/
    ui/       DearbyTheme · DearbyColors · DearbyTypography · DearbyShapes · DearbyCard · DearbyGroup(줄 묶음 · 머리글 · 구분선) · DearbyMotion · ThemeMode · DearbyTextField
    lib/      ExternalLink(바깥 링크를 Intent ACTION_VIEW로 연다)
    api/      ApiClient(OkHttp + kotlinx.serialization) · ApiException · ProblemDetail
    storage/  SecureStorage · SecureStore(Android Keystore로 암호화한 작은 저장소) · ThemeModeStore(화면 모드)
```

- 웹과 같은 계층 이름(app · views · widgets · features · entities · shared)으로 패키지를 나누고 아래로만 참조합니다. 쓰는 계층만 만듭니다. 같은 계층끼리는 참조하지 않아, 로그인 뒤 프로필 확인처럼 두 기능을 잇는 일은 `app`(AppGraph · DearbyApp)이 합니다. Kotlin 패키지 이름에 `-`를 쓸 수 없어 웹의 `create-profile`은 `createprofile`입니다.
- 웹은 Next의 pages와 겹치지 않게 FSD의 pages 계층을 views라 부르고, 앱도 같은 이름을 씁니다.

## 프로필 보기

내 프로필 탭(`views/profile`)과 다른 사람 프로필(`views/userprofile`)은 같은 프로필 머리(`entities/profile/ui/ProfileSummary`)를 씁니다(시안 ㉗-a · ㉗-aK · ㉗-i, 보기만. 프로필 수정과 설정은 다른 이슈). 서버 계약은 [profile.md](https://github.com/fixabley/dearby-server/blob/main/docs/api/profile.md) · [project.md](https://github.com/fixabley/dearby-server/blob/main/docs/api/project.md)입니다.

- 머리: 이름 첫 글자 원(사진은 서버에 아직 없다) 옆 이름 · `@핸들` · 직업, 아래 소개(3줄까지), 가입 시기(`2026년 10월에 가입`, 프로필을 만든 시각을 서울 시각으로. 내 프로필에만), 아이콘 줄, 이메일 · 전화 줄. 값이 없는 칸은 그리지 않습니다.
- 아이콘 줄은 웹과 같은 두 묶음입니다(2026-11-10 사용자 결정): `연락처`(디스코드 · LINE · WhatsApp, 메신저 · 통화)와 `SNS`(GitHub · LinkedIn · Behance · Pinterest · Threads · TikTok · Facebook · X · Instagram · Notion, 끝에 사용자가 넣은 링크). 종류 → 묶음 표와 순서는 `ProfileLinks.kt`의 `ServiceKind` 한 곳이고 항목이 없는 묶음은 라벨도 그리지 않습니다. 버튼은 `OutlinedIconButton`(40dp, 누르는 영역 48dp)이고 서비스 로고는 벡터 드로어블(아래 "서비스 로고")이며 화면 읽기 이름은 서비스 이름입니다(Pinterest만 지침의 행동 유도 문구 "Pinterest에서 보기"). 사용자가 넣은 링크는 링크 아이콘(↗)이고 이름은 넣은 제목이나 주소의 호스트입니다.
- 주소 만들기(서버는 사용자 이름만 저장하고 주소는 앱이 붙인다, profile.md "소셜 링크" · "연락처"): GitHub `github.com/{이름}`, LinkedIn `www.linkedin.com/in/{이름}`, Behance `www.behance.net/{이름}`, Pinterest `www.pinterest.com/{이름}`, Threads `www.threads.com/@{이름}`, TikTok `www.tiktok.com/@{이름}`, Facebook `www.facebook.com/{이름 또는 숫자 ID}`, X `x.com/{이름}`, Instagram `www.instagram.com/{이름}`, LINE `https://line.me/R/ti/p/~{ID}`, WhatsApp `https://wa.me/{숫자}`, 디스코드 `https://discord.com/users/{externalId}`(숫자 id가 없으면 항목을 뺀다), Notion은 받은 페이지 주소 그대로. 이름은 경로 조각으로 퍼센트 인코딩합니다(한글 LinkedIn 이름 등). 서버가 주는 주소(Notion · 사용자 링크)는 `http(s)`에 호스트가 있을 때만 쓰고, 열 때도 `https · http · mailto · tel`만 엽니다(`intent:` · `javascript:` 등은 열지 않는다). 모르는 종류는 그리지 않습니다(서버가 종류를 늘려도 깨지지 않는다).
- 이메일 · 전화는 줄(`ListItem`)입니다. 줄을 누르면 값을 복사하고 오른쪽 ↗를 따로 누르면 메일 쓰기 · 전화 걸기(`mailto:` · `tel:`, 숫자와 `+`만)를 엽니다. 복사 확인은 Android 13(API 33) 이상이 시스템 표시를 띄우므로 앱은 알리지 않고, 12L(API 32) 이하에서만 Snackbar로 "복사했어요"를 알립니다. 이메일 · 전화는 본인 확인을 하지 않으니 확인 표시를 붙이지 않습니다. 바깥 링크는 `Intent.ACTION_VIEW`로 열고 열 앱이 없으면 Snackbar로 알립니다.
- 프로젝트(`entities/project`): 프로필 머리가 먼저 보이고 목록은 따로 불러옵니다(불러오는 중 · 빈 목록 `아직 프로젝트가 없어요` · 실패 `다시 시도`). 행은 시안 ㉙-u0대로 이름 · 작업 기간(`2025년 3월 ~ 진행 중`), 오른쪽에 관련 앱 아이콘 3개까지와 GitHub 저장소 수입니다. 앱 아이콘은 이미지 불러오기 라이브러리를 들이지 않아 이름 첫 글자 상자로만 그립니다(원격 `iconUrl`은 프로젝트 상세 이슈가 라이브러리를 들일 때 함께). 프로젝트 상세가 아직 없어 행을 누를 수 없습니다. 모델은 관련 앱과 저장소의 역할 · 확인됨 · 기여 수까지 읽어 두었고 그리는 것은 프로젝트 상세를 만드는 이슈의 몫입니다.
- 상태: 로그아웃 상태는 `로그인`(쓸 수 있는 제공자가 있을 때만), 프로필이 없으면 `아직 프로필이 없어요`와 `프로필 만들기`, 불러오지 못하면 `프로필을 불러오지 못했어요`와 `다시 시도`입니다. 이미 받은 프로필은 탭에 다시 들어와 새로 받는 동안 그대로 보이고, 새로 받지 못해도 지우지 않습니다. 로그아웃하면 프로필과 프로젝트를 비웁니다(`AppGraph`).
- 다른 사람 프로필은 `GET /v1/profiles/{handle}`(열린 경로)를 `authenticated = false`로 부릅니다: 만료된 Bearer를 붙이면 서버가 401로 막기 때문입니다. 핸들은 소문자로 바꿔 형식(3~20자)과 예약어를 확인한 뒤에만 경로에 넣고, 없는 프로필(404)과 불러오기 실패를 구분해 보입니다. 가입일은 오지 않고 교환 요청 버튼은 명함 교환이 생긴 뒤 붙입니다. 라우트 `UserProfileRoute(handle)`는 있지만 들어오는 곳(딥 링크 · 참여자 목록)은 뒤 이슈가 만듭니다: `navController.navigate(UserProfileRoute(handle))`로 엽니다.
- 안전 영역: `DearbyApp`이 바깥 `Scaffold`의 안쪽 여백을 `consumeWindowInsets`로 소비해, 안쪽 화면의 `Scaffold` · 앱 막대가 같은 여백을 다시 더하지 않습니다. 내 프로필 목록은 탭 막대가 숨은 만큼 아래 여백을 직접 더합니다.

## 설정

내 프로필 탭 우상단 톱니(`Icons.Outlined.Settings`, 로그인했을 때만)로 엽니다(시안 ㉗-h · ㉗-hK · ㉗-c · ㉗-c2 · ㉗-e · ㉗-f). 프로필이 없어도 열립니다. 라우트는 `SettingsRoute` · `AccountSettingsRoute` · `PermissionsRoute` · `ThemeModeRoute`로 탭 루트가 아니라 탭 막대가 숨습니다. 줄은 Material 3 `ListItem`을 시안의 inset 그룹처럼 둥근 면(surfaceContainer)에 모았고, 누름은 기본 리플입니다.

| 화면 | 줄 | API |
| --- | --- | --- |
| 설정(`views/settings/SettingsScreen`) | 사진 · 이름 카드(프로필이 있을 때만, 프로필 수정으로) → 계정 설정 → 환경설정(권한 · 화면 모드 값) → 리소스(스토어 리뷰하러 가기 ↗ · 지원팀 문의하기) → 로그아웃(확인 대화상자) → 바닥 줄 `Dearby 버전 (빌드)` · 이용약관 · 개인정보 처리방침 · 오픈소스 라이선스 | `POST /v1/inquiries` |
| 계정(`AccountSettingsScreen`) | 핸들(바꾸기 시트) → 연결된 로그인(연결 · 해제) → 계정 삭제(확인 대화상자) · 가입일 | `PATCH /v1/profiles/me`, `GET /v1/identities/me`, `POST /v1/identities/{google\|apple-web\|discord}`, `DELETE /v1/identities/{provider}`, `DELETE /v1/users/me` |
| 권한(`PermissionsScreen`) | 캘린더 접근: 지금 상태, 누르면 앱 정보 설정 | 없음(`checkSelfPermission`으로 읽기만) |
| 화면 모드(`ThemeModeScreen`) | 시스템 · 라이트 · 다크 라디오 줄 | 없음 |

- 연결은 로그인과 같은 증표 받기(`SignInController.link`)를 쓰고 교환만 다릅니다: 로그인 상태에서 `POST /v1/identities/…`(204)로 보내고 세션은 건드리지 않습니다. 브라우저로 나간 Apple · 디스코드는 대기 로그인(`PendingSignIn.link`)이 콜백을 연결로 잇습니다. 연결 상태(`LinkUiState`)는 로그인 시트 상태와 따로라 연결 실패가 로그인 시트를 열지 않고 알림창으로 나옵니다. 한 번에 한 흐름만 돌고, 연결하러 나간 사이 로그아웃했으면 늦게 온 콜백은 버립니다. 닫은 계정 화면에 남은 연결 실패는 다음에 열 때 알림창으로 나올 수 있습니다. 설정 값이 없거나 서버가 꺼 둔(503 `PROVIDER_DISABLED`) 제공자는 연결 줄도 숨깁니다. 성공하면 목록과 프로필(디스코드 연락처)을 다시 받습니다. 제공자 이름은 연결 주소만 `apple-web`이고 해제 · 목록은 `apple`입니다.
- 해제는 연결이 둘 이상일 때만 보이고 확인 대화상자를 거칩니다. 409 `LAST_SIGN_IN_METHOD`는 알림창, 404(이미 끊김)는 목록만 다시 받습니다. 해제한 뒤 프로필도 다시 받습니다.
- 탈퇴(`AccountApi.delete`)는 복구 없음 · 로그인 연결 끊김 · 30일 뒤 파기 · 핸들 2년 못 씀을 알리는 확인을 받은 뒤 `DELETE /v1/users/me`, 204면 이 기기의 토큰을 지웁니다. 실패하면 로그인을 유지하고 알림창으로 알립니다(401로 refresh까지 거절되면 세션이 끝나 화면이 닫힙니다). 세션이 끝나면 `DearbyApp`이 열려 있던 설정 화면들만 닫고 내 프로필 탭으로 돌아갑니다(다른 화면에서 끝난 세션은 건드리지 않습니다).
- 가입일은 프로필을 만든 날(`joinedAt`, 서울 날짜)입니다. 서버에 계정 가입 시각은 없습니다(auth.md "내 계정"). 프로필이 없으면 가입일 줄도 없습니다.
- 핸들 입력 칸(`HandleField`)은 프로필 만들기와 핸들 바꾸기가 함께 씁니다. 지금 핸들과 같으면 묻지 않고 변경이 꺼져 있습니다.
- 지원팀 문의 시트는 이메일(프로필 이메일 연락처로 미리 채움, 254자)과 내용(2000자)을 보냅니다. 쓴 것이 있으면 스와이프 · 바깥 · 뒤로 가기 · 취소가 한 번 묻습니다(`confirmValueChange`). 429는 "지금은 문의를 받지 못해요" 안내입니다.
- 권한 줄은 앱이 `READ_CALENDAR`를 매니페스트에 선언했는지부터 봅니다. 선언하지 않았으면 "아직 묻지 않음"의 누를 수 없는 줄이고, 선언했으면 허용됨 · 허용 안 됨이며 누르면 앱 정보 설정으로 갑니다. 선언은 캘린더를 쓰는 기능(겹침 확인)이 하고 이 화면은 요청하지 않습니다.
- 스토어 줄은 `https://play.google.com/store/apps/details?id=io.wid.dearby`를 엽니다. 약관 링크는 `DEARBY_WEB_ORIGIN`의 `/terms` · `/privacy` · `/licenses`입니다.
- 아직 없는 것: 알림, 사용 통계 · 광고 데이터 공유, 차단한 사람.

## 프로필 수정

내 프로필 탭 우상단 연필(프로필이 있을 때만, 설정 톱니 왼쪽) 또는 설정 맨 위 사진 · 이름 카드에서 엽니다(시안 ㉗-b, `views/profileedit`, 라우트 `ProfileEditRoute`는 탭 막대가 숨고 세션이 끝나면 설정처럼 닫힙니다). 서버 [프로필 API](https://github.com/fixabley/dearby-server/blob/main/docs/api/profile.md) "고치기"를 따르고 iOS · 웹과 같은 뜻으로 저장합니다. 서버 문서와 컨트롤러 · 요청 DTO는 같았습니다.

| 영역 | 동작 | API |
| --- | --- | --- |
| 첫 글자 원 | 누를 수 없다(사진 바꾸기는 업로드가 붙은 뒤) | 없음 |
| 핸들 | 줄을 누르면 `ChangeHandleSheet` | `PATCH /v1/profiles/me`의 `handle` |
| 기본 | 이름(필수) · 직업 · 소개 칸. 직업 · 소개 칸 끝에 공개 스위치(값이 비면 꺼지고 눌리지 않는다). `완료`가 바뀐 칸만 한 번에 저장하고 닫는다 | `PATCH /v1/profiles/me`의 `name` `job` `jobPublic` `bio` `bioPublic` |
| 연락처 | 이메일 · 전화 · 디스코드 · LINE · WhatsApp | `contacts` 배열 |
| SNS | GitHub · LinkedIn · Behance · Pinterest · Threads · TikTok · Facebook · X · Instagram · Notion | `socialLinks` 배열(Instagram만 `contacts`) |
| 링크 | 개인 사이트 · 블로그, 5개까지 | `links` 배열 |

- 구성: `ProfileEditScreen`이 위 순서로 그립니다. 항목 묶음은 넣은 것만 줄(로고 · 값, 비공개면 자물쇠)이고 아래 "추가" 줄이 아직 안 넣은 종류를 `DropdownMenu`로 고릅니다(남은 종류가 하나면 바로 시트, 링크는 5개가 되면 줄이 사라집니다). 줄을 누르면 항목 시트(`ModalBottomSheet`)입니다. 시트는 입력 칸 + 공개 스위치 줄 → `추가` · `저장`이고 새 항목은 비공개로 시작합니다. 입력이 바뀌면 스와이프 · 바깥 · 뒤로 가기 · 취소가 닫지 않고 한 번 묻고 저장 중에는 내려가지 않습니다. 고치기 시트에는 `추가`/`저장` 왼쪽에 오류색 휴지통 단추가 있고 누르면 확인 대화상자("프로필에서 빠져요. 다시 넣을 수 있어요") 뒤에 지웁니다. 줄을 밀어 지우는 동작은 만들지 않았습니다(되돌리기 알림 없이 지워지고 TalkBack으로 찾기 어렵습니다).
- 편집 화면이라 뒤로 가기 대신 닫기(X)와 `완료`를 둡니다. 초안(이름 · 직업 · 소개와 공개 둘)이 연 때와 다르면 닫기 · 시스템 뒤로가 `수정한 내용을 저장하지 않고 닫을까요?`를 한 번 묻습니다. 저장 중에는 뒤로가 무시됩니다. 초안과 연 때의 기준은 회전 뒤에도 남고(`rememberSaveable`), 열린 시트는 이름(`handle` · `entry:<type>` · `link:<주소>` · `link-new`)으로 남고, 되살아났는데 그릴 항목이 이미 없으면 바로 닫힙니다.
- 저장은 `MyProfileStore.update`가 한 번에 하나만 보냅니다(가는 중이면 `ProfileUpdateBusyException`, 화면은 `updating` 동안 줄 · 단추를 막되 입력 칸은 막지 않아 키보드가 사라지지 않습니다). 본문은 보내는 순간의 프로필에 얹어 만듭니다(`ProfileEditing`): 배열은 통째로 바뀌므로 한 항목을 바꿔도 나머지를 지금의 공개 여부와 함께 다시 보냅니다(응답 모델을 그대로 쓰며 `public: false`는 키가 빠지는데 서버는 빠진 것을 비공개로 읽습니다). `socialLinks`의 github, `contacts`의 discord는 빼고 보냅니다(넣으면 400). 앱이 모르는 종류는 지우지 않고 그대로 돌려보냅니다. 응답은 보낼 때와 세대가 같을 때만 반영하고(그 사이 로그아웃했으면 버립니다) 반영하면 먼저 시작한 `GET`의 늦은 옛 응답을 버립니다. 보낸 뒤에 화면이 사라져 취소돼도 응답은 반영합니다(`NonCancellable`).
- 기본 칸은 연 때와 다른 칸만 보냅니다(iOS는 다섯 칸을 늘 보냅니다): 건드리지 않은 칸을 다른 기기에서 바뀐 값 위에 덮어쓰지 않으려는 것이고, 바뀐 것이 없으면 요청 없이 닫습니다. 직업 · 소개를 비울 때는 빈 문자열을 보냅니다. `ProfilePatch`는 모든 칸의 기본값이 null이어야 합니다(`ApiClient`의 Json이 기본값과 같은 칸을 쓰지 않는 것이 "빼면 그대로"를 만들고, `name: null`은 400 · `job: null`은 직업을 지웁니다).
- 입력 정리는 앱이 입력 도중 바로 고칠 수 있는 것만 합니다(`ProfileInput`): 길이(유니코드 문자 수. 이름 30 · 직업 40 · 소개 150 · 링크 이름 30 · 주소 500), 한 줄 칸의 줄바꿈 · 제어 문자 빼기, 소개 3줄(`\r\n`은 `\n`으로, 줄바꿈은 두 번까지), 프로필 주소를 통째로 붙여 넣으면 사용자 이름만 남기기(`linkedin.com/in/` 등. 옛 주소 `threads.net/@` `twitter.com/` `line.me/ti/p/~`, Facebook `profile.php?id=`, 퍼센트 인코딩 풀기 포함). 한 줄 칸에 붙여 넣은 줄바꿈은 공백이 됩니다. 링크와 Notion 주소에 스킴이 없으면 보낼 때 `https://`를 붙입니다. 서비스별 사용자 이름 규칙과 LINE 소문자 · WhatsApp 숫자만 같은 정리는 서버가 하고, 400의 `detail`을 그대로 보입니다.
- GitHub · 디스코드는 연결돼 있을 때만 줄이 나오고 시트에서 공개 여부만 바꿉니다(`PATCH /v1/social-links/github` · `PATCH /v1/contacts/discord`). 응답이 항목 하나뿐이라 프로필은 서버가 돌려준 `public`으로 로컬에서 치환합니다(요청 본문 `{"public": false}`는 기본값 없이 선언해 `false`가 빠지지 않게 합니다). 연결 · 끊기는 이 화면에서 하지 않습니다(디스코드는 설정 › 계정, GitHub는 저장소 가져오기와 함께).
- WhatsApp 시트에만 "공개로 켜면 번호가 그대로 보여요" 한 줄이 있습니다(서버 문서의 요구). 다른 화면에는 설명 줄을 두지 않습니다.
- 저장 실패(`ProfileSaveFailure`): 네트워크 "인터넷 연결을 확인하고 다시 시도해 주세요", 400 서버 `detail`(없으면 "입력한 내용을 확인해 주세요"), 401 "로그인이 만료됐어요. 다시 로그인해 주세요"(세션이 refresh로 먼저 흡수해 거의 닿지 않고 끝난 세션은 화면이 닫힙니다), 429 "요청이 너무 많아요. 잠시 뒤 다시 시도해 주세요", 409는 `detail`이 있을 때만 그 문장, 나머지 "저장하지 못했어요. 잠시 뒤 다시 시도해 주세요". 404(프로필이 사라졌거나 GitHub · 디스코드 연결이 끊김)는 프로필을 다시 불러와 맞추고 시트를 닫습니다(프로필이 없어지면 화면도 닫힙니다). 시트 안은 빨간 글(화면 읽기 낭독)이고 화면(완료)은 알림창입니다.
- 접근성: 스위치는 "직업 공개" 같은 이름을 직접 주고(머리글 옆 "공개" 글자는 읽지 않습니다), 항목 줄은 하나의 버튼으로 "종류, 값, 공개/비공개, 버튼, 고치기" 순으로 읽습니다. 지우기 단추 이름은 "<종류> 지우기"입니다.
- 아직 없는 것: 사진 바꾸기(업로드), 프로젝트 · 관련 앱 · GitHub 저장소 가져오기(프로젝트 이슈), 활동 이력 · 내 정보(시안 ㉗-b의 나머지), 디스코드 · GitHub 연결 · 끊기.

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

기본은 시스템 설정을 따라 라이트 · 다크를 고르고, 설정 › 화면 모드에서 라이트 · 다크로 고정할 수 있습니다(`ThemeModeStore`, 이 기기 SharedPreferences. `DearbyTheme(mode)`가 정하고 `isDearbyDark()`로 내려 보내므로 화면은 `isSystemInDarkTheme()`를 직접 부르지 않습니다. 상태 표시줄 · 내비게이션 막대 아이콘 밝기는 `SystemBarsEffect`가 다시 정하고, 리소스 한정자 `-night`는 시스템만 따르므로 쓰지 않습니다. 앱이 뜨기 전 창 배경(`themes.xml`)만 아직 시스템을 따라 시스템과 다른 모드로 고정했다면 첫 프레임 전 한순간 어긋날 수 있습니다). 브랜드 청록을 쓰므로 동적 색(Material You)은 쓰지 않습니다. 값의 근거는 시안 설명 글의 "다크 모드" 노트(색 역할 표)와 "글자 계층 · 여백 · 배지와 모서리" 노트입니다.

- 색: `DearbyColors.kt`가 표를 그대로 옮긴 `lightColorScheme` · `darkColorScheme`입니다. 바탕 = background · surface, 면(시트 · 입력 · 검색) = surfaceContainer, 카드 = surfaceContainerHigh, 글자 = onSurface, 보조 글자 = onSurfaceVariant, 구분선 = outlineVariant, 청록 글자 · 아이콘 · 테두리 = primary, 민트 바탕 = primaryContainer(NavigationBar의 선택 알약은 secondaryContainer도 같은 값), 호박 = tertiary, 빨강 = error, 로고 상자 = surfaceContainerHighest. 청록 채움 면(CTA · D-day 배지 · 선택 칩)은 두 모드 모두 `TealFill`(#007F80)에 흰 글자(`OnTealFill`)입니다. 표대로 `surfaceContainerHighest`는 로고 상자(라이트 흰색)라서, 이 칸을 기본으로 쓰는 채움 `TextField`는 입력창을 만들 때 `colors`로 `surfaceContainer`(면)를 넘깁니다. 다크에서 primary(#2FB3B4) 위 흰 글자는 대비가 모자라 Material 3 기본 채움 버튼이 아니라 이 상수를 `containerColor`로 넘겨 씁니다.
- 글자: `DearbyTypography.kt`. Pretendard만, 열 가지 계층을 Material 3 열다섯 칸에 겹쳐 놓았고(대응표는 파일의 KDoc) 새 크기를 만들지 않습니다. 한국어는 단어 중간에서 줄을 바꾸지 않도록 `LineBreak.WordBreak.Phrase`를 모든 칸에 줍니다(한 곳 `KoreanLineBreak`). 이 설정은 Android 13(API 33) 이상에서만 효과가 있고, 한국어에서 시안이 바라는 어절 단위 줄바꿈이 되는지는 실기기에서 아직 확인하지 못했습니다.
- 모서리: `DearbyShapes.kt`. extraSmall 6(작은 마크) · small 12(썸네일 · 버튼 · 메뉴) · medium 16(상세 섹션 카드) · large 20(커버 · 배너 · 카드) · extraLarge 24(바텀 시트). 버튼과 배지는 캡슐입니다. Material 3 기본 shape가 이 표와 다른 컴포넌트는 `shape`를 직접 넘깁니다: `DropdownMenu`는 extraSmall(6)을 쓰므로 `MaterialTheme.shapes.small`(12)을, 칩은 small(12)을 쓰지만 시안은 캡슐입니다.
- 카드: `DearbyCard`. 라이트는 `ElevatedCard` elevation 1dp, 다크는 그림자 대신 0.5dp 흰색 6% 테두리입니다.

### 글꼴

Pretendard 1.3.9 가변 글꼴(`app/src/main/res/font/pretendard_variable.ttf`, 400 · 500 · 600 · 700)을 씁니다. 출처는 [orioncactus/pretendard](https://github.com/orioncactus/pretendard) 1.3.9이고 라이선스는 SIL Open Font License 1.1입니다. 라이선스 전문은 APK에도 실려 있습니다(`app/src/main/assets/licenses/Pretendard-OFL.txt`). 받은 파일을 바꾸지 않고 복사했습니다(SHA-256 `3090ccde0442bb347aa7685d9ba8b17436a60682df6e8f92a9a670de14056e22`, 디자인 시스템 · 웹의 Pretendard와 같은 배포본). 앱에서 가변 글꼴로 굵기를 고르는 방식은 API 26 이상에서 되고 minSdk가 26입니다. 파일이 6.7MB이고 APK에서는 압축되어 약 3MB 늘어납니다.

## 서버 클라이언트

`shared/api/ApiClient`는 OkHttp 위의 `suspend` 함수입니다(`get` · `post` · `postNoContent` · `delete`, 그 밖의 메서드는 `send`). 성공 본문은 JSON(모르는 칸은 무시)으로 읽고, 2xx가 아니면 서버의 오류 본문(RFC 9457 ProblemDetail)에서 `status` · `code` · `detail`을 뽑아 `ApiException`으로 던집니다. 본문이 JSON이 아닌 응답(프록시의 502 등)은 `code`와 `detail`이 null입니다. 네트워크 실패는 `IOException` 그대로입니다. 앱에 하나뿐인 `ApiClient`는 `AppGraph`가 `Session.http`로 만들어 두고 기능에 넘깁니다. 로그인한 사용자용 경로는 그대로 부르면 세션이 Bearer를 붙이고 401이면 refresh합니다(아래 "로그인"의 세션). 요청마다 `authenticated = false`를 주면 `Authenticated` 태그가 실려 Bearer를 붙이지 않고 refresh도 하지 않습니다. 로그인 · nonce처럼 토큰 없이 부르는 경로에 씁니다(서버는 만료된 Bearer가 있으면 열린 경로도 401로 막습니다).

## 로그인

Google · Apple · 디스코드 세 가지입니다([서버 auth.md](https://github.com/fixabley/dearby-server/blob/main/docs/api/auth.md)). 로그인 시트(`features/auth/LoginSheet`, Material 3 바텀 시트)와 프로필 만들기 시트는 `DearbyApp`에 하나씩 있고, 내 프로필 탭이 로그아웃 상태면 `로그인`, 로그아웃은 설정 안에 있습니다(아래 "설정").

| 제공자 | 흐름 | 앱에 넣는 값 |
| --- | --- | --- |
| Google | `POST /v1/auth/google/nonce` → Credential Manager의 Sign in with Google(`GetSignInWithGoogleOption`, 그 nonce를 그대로) → 받은 ID 토큰과 nonce를 `POST /v1/auth/google`로 | `DEARBY_GOOGLE_SERVER_CLIENT_ID`: 서버 `GOOGLE_CLIENT_IDS`에 든 웹 OAuth 클라이언트 id |
| Apple | 웹 방식. verifier(32바이트 난수 base64url)를 만들어 해시를 `POST /v1/auth/apple-web/start`로 맡기고, 받은 애플 인가 주소(`https://appleid.apple.com`일 때만)를 Custom Tab으로 연다 → 서버 콜백이 `dearby://auth/apple?code=`로 돌려보내면 code와 verifier로 `POST /v1/auth/apple-web` | 없음(서버가 인가 주소를 만든다) |
| 디스코드 | PKCE. verifier · S256 challenge · state를 만들어 디스코드 인가 주소(`scope=openid identify email`)를 Custom Tab으로 연다 → `discord-<Client ID>:/authorize/callback`으로 돌아오면 state를 확인하고 `POST /v1/auth/discord {code, codeVerifier, redirectUri}` | `DEARBY_DISCORD_CLIENT_ID`: 디스코드 앱의 숫자 Client ID |

- 값은 서버 주소와 같은 방법(`-P` 속성 > 환경 변수 > `local.properties`)으로 넣고 Debug · Release가 같습니다. 공개 값이지만 코드 · README에 적지 않습니다. 모양이 틀리면 빌드가 실패하고, 없으면 그 버튼을 숨깁니다. 서버가 그 제공자를 꺼 두면(503 `PROVIDER_DISABLED`) 그 실행 동안 버튼을 숨깁니다. 쓸 수 있는 제공자가 하나도 없으면 내 프로필 탭의 `로그인` 버튼도 숨기고 열려 있던 시트는 닫습니다(CTA 없는 시트를 남기지 않는다).
- 로그인 요청에는 Bearer를 붙이지 않습니다. nonce · 로그인은 `authenticated = false`로 부르고, refresh · 로그아웃은 세션이 인터셉터 없는 클라이언트로 직접 보냅니다.
- 취소(Credential Manager 취소, 애플 `error=cancelled`, 디스코드 `error=access_denied`, 브라우저를 닫고 돌아옴)는 알리지 않고 버튼만 다시 풉니다. 실패는 시트 아래 한 줄(서버 `detail`이 있으면 그 문장)로 알리고, 시트가 닫힌 채 콜백이 실패하면 시트를 열어 알립니다.
- 버튼은 같은 폭 · 높이 48의 캡슐입니다. Google은 지침의 바탕(라이트 #FFFFFF · 다크 #131314)과 테두리에 공식 "G"(`res/drawable-nodpi/google_g(_dark).png`, 앱 화면 모드를 따라 고릅니다), Apple은 라이트 검정 · 다크 흰 버튼에 글자만(Apple 로고 자산이 아직 없다), 디스코드는 블러플(#5865F2) 바탕에 흰 공식 심볼(`res/drawable/discord_symbol.xml`)입니다. 순서는 Android 관례로 Google · Apple · 디스코드입니다. 글자는 앱 글꼴(Pretendard 15/600)이라 Google 지침의 Roboto Medium 14와 다릅니다.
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

- 로그인 직후 `GET /v1/profiles/me`(받은 프로필은 `MyProfileStore`가 쥐고 내 프로필 탭이 같은 것을 읽습니다)가 404 `PROFILE_NOT_FOUND`면 로그인 시트가 다 내려간 뒤 프로필 만들기 시트를 엽니다(서버 profile.md "아직 없을 때"). 새로 시작해 로그인 상태를 되찾은 것은 로그인 직후가 아니라 열지 않고, 내 프로필 탭에 올 때 묻고 `프로필 만들기` 버튼을 보입니다. 로그아웃하면 닫고 잊습니다.
- 핸들과 이름만 받습니다. 핸들은 `@` 뒤에 소문자로 바꿔 받고, 형식(3~20자, 영문 소문자 · 숫자 · 밑줄 · 마침표, 마침표는 처음 · 끝 · 연속 불가)이 맞을 때만 입력이 0.3초 멈추면 `GET /v1/profiles/handle/{handle}`로 묻습니다. 쓸 수 있으면 칸 끝에 청록 체크, 아니면 칸 아래 안내가 빨강(형식 · 예약어 · 사용 중 · 확인 실패)입니다. 저장할 때의 400 `HANDLE_*` · 409 `HANDLE_TAKEN`도 같은 자리에 보입니다.
- 이름은 연결된 로그인(`GET /v1/identities/me`)의 이름으로 미리 채우고 30자(유니코드 문자)까지 받습니다.
- `만들기`로 `POST /v1/profiles {handle, name}`, `나중에`나 바깥 누르기로 닫습니다. 409 `PROFILE_ALREADY_EXISTS`(다른 기기에서 먼저 만듦)는 만든 것으로 봅니다. 만든 프로필은 응답 그대로 내 프로필 탭에 바로 보입니다(다른 기기에서 먼저 만들어 409가 오면 다시 받고, 받는 동안은 불러오는 중).

## 서비스 로고

프로필의 연락처 · SNS 아이콘 줄이 서비스 로고를 씁니다. 로고는 디자인 시스템 저장소의 `src/icons.ts`에 든 SVG 경로를 그대로 가져와 벡터 드로어블(`res/drawable/logo_*.xml`)로 옮긴 것입니다: 경로는 그대로이고 24 격자 안 배치(이동 · 배율)만 `icons.ts`와 같은 값으로 `<group>`에 적었습니다. 출처와 조건은 디자인 시스템 README "서비스 로고"를 따르며 상표권은 각 회사에 있습니다. 회사가 요청하면 그 로고를 지우고 링크 아이콘(`ic_arrow_outward`)으로 돌립니다.

- 색: 라이트는 검정, 다크는 흰색 한 가지(글자색 `onSurface`)로만 칠합니다. 브랜드색을 쓰지 않고 모양 · 비율을 바꾸지 않으며 그림자 · 효과 · 다른 도안과의 합성이 없습니다. 이름 글자 없이 로고만 두는 버튼은 화면 읽기 이름에 서비스 이름을 줍니다. 로고는 그 사용자의 서비스 프로필로 잇는 아이콘 줄에서만 씁니다(우리 서비스나 계정의 로고로 쓰지 않는다).
- 공식 자료: GitHub는 [브랜드 툴킷](https://brand.github.com/foundations/logo) 로고 묶음의 `GitHub_Invertocat_Black.svg`, 디스코드는 [브랜드 페이지](https://discord.com/branding) Symbol 묶음의 `Discord-Symbol-Black.svg`(로그인 버튼의 흰 심볼 `discord_symbol.xml`과 같은 경로), LinkedIn은 [[in] 로고 안내](https://brand.linkedin.com/in-logo)의 심볼 `inbug-blue-28`(자기 프로필로 잇는 링크 · 소셜 아이콘 줄에 쓸 수 있고 색은 파랑 · 검정 · 흰색만), Pinterest는 [브랜드 지침](https://business.pinterest.com/brand-guidelines)의 배지 `pinterest.svg`(워드마크 없이 배지만. 지침은 행동 유도 문구를 함께 두라고 하며 아이콘 버튼의 화면 읽기 이름이 서비스 이름이라 그 문구는 없다), X는 [브랜드 툴킷](https://about.x.com/en/who-we-are/brand-toolkit)의 `logo.svg`(검정 · 흰색만, 둘레에 로고 폭만큼 빈 공간. 24 안 14 크기라 다른 로고보다 작다).
- 무료 SVG: Instagram · Threads · Facebook · TikTok · Notion · Behance는 공식 자료를 받을 수 없거나 회사 지침이 허락 없이 로고를 쓰지 못하게 해서, 사용자 결정(2026-11-10)으로 [simple-icons](https://github.com/simple-icons/simple-icons) 16.37.0(CC0-1.0)의 경로를 가져왔습니다(디자인 시스템과 같은 판). CC0는 그림에만 해당하고 상표권은 각 회사에 있으며, TikTok은 사전 서면 허가 없는 로고 사용을, Notion은 단독 로고 사용을, Behance(Adobe)는 라이선스 없는 로고 사용을 지침이 막습니다. 사용자가 이 위험을 듣고 정했습니다.
- Bootstrap Icons: LINE · WhatsApp은 사용자 지시(2026-11-10)로 [Bootstrap Icons](https://github.com/twbs/icons) v1.13.2의 `line.svg` · `whatsapp.svg` 경로를 가져왔습니다. 두 회사의 로고 지침(허락되는 색 · 최소 크기 · 여백)은 확인하지 않았고, LINE은 색 바꾸기를 금지하고 PC 최소 크기를 20px로 둔다는 요약을 본 적이 있어 검정 · 흰색 단색과 19dp가 그 지침과 맞지 않을 수 있습니다. 라이선스 전문은 APK에도 실려 있습니다(`app/src/main/assets/licenses/BootstrapIcons-MIT.txt`, 받은 `LICENSE` 그대로). 전문:

  ```text
  The MIT License (MIT)

  Copyright (c) 2019-2024 The Bootstrap Authors

  Permission is hereby granted, free of charge, to any person obtaining a copy
  of this software and associated documentation files (the "Software"), to deal
  in the Software without restriction, including without limitation the rights
  to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
  copies of the Software, and to permit persons to whom the Software is
  furnished to do so, subject to the following conditions:

  The above copyright notice and this permission notice shall be included in
  all copies or substantial portions of the Software.

  THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
  IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
  FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
  AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
  LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
  OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
  THE SOFTWARE.
  ```

GitHub와 Invertocat 로고는 GitHub, Inc.의, X와 X 로고는 X Corp.의, Instagram · Threads · Facebook과 그 로고는 Meta의, TikTok과 그 로고는 TikTok의, Notion과 그 로고는 Notion의, Behance와 그 로고는 Adobe의, Discord와 Clyde 로고는 Discord Inc.의, LinkedIn과 [in] 로고는 LinkedIn Corporation의, Pinterest와 그 배지는 Pinterest, Inc.의, LINE과 그 로고는 LY Corporation의, WhatsApp과 그 로고는 WhatsApp LLC의 상표입니다.
