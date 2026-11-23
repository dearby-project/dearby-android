# dearby-android

Dearby Android 앱입니다. Kotlin과 Jetpack Compose(Material 3)로 만들고, 화면의 구조는 [디자인 시안](https://claude.ai/artifact/NT7wjjRMjWdSkQn3D4GzS6)을, 겉모양(색 · 글자 · 모서리 · 여백 · 부품의 생김새)은 웹 [디자인 시스템](https://github.com/fixabley/dearby-design-system)을 따릅니다(아래 "테마"). 지금은 탭 다섯 개(홈 · 발견 · QR · 연락처 · 내 프로필)와 빈 자리 화면, 테마, 서버 클라이언트, `dearby://` 받는 자리, 로그인(Google · Apple · 디스코드), 처음 프로필 만들기, 내 프로필 탭과 다른 사람 프로필(보기만), 프로필 수정, 설정(계정 · 팔로우한 곳 · 연결된 로그인 · 탈퇴 · 권한 · 화면 모드 · 지원팀 문의), 프로젝트(상세 · 만들기 · 고치기 · 지우기 · 링크로 앱 추가 · GitHub 저장소), 홈 탭(공개 활동 목록)과 활동 상세, 프로그램 · 조직 화면, QR 탭(내 QR · 찍기 · 내 명함 관리) · 연락처 탭(받은 명함 · 찾기), 발견 탭(검색 · 분야로 찾기 · 곧 모집해요 · 조직 · 열리면 알림)까지 있습니다.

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

## 공용 코어

웹 · iOS · Android가 같은 글자와 규칙을 쓰도록 Rust로 만든 공용 코어([dearby-core](https://github.com/fixabley/dearby-core))를 부릅니다. 이 저장소에는 Rust가 필요 없습니다: 코어 저장소가 만든 묶음을 `vendor/dearby-core/`에 넣어 커밋합니다.

- **묶음**: `vendor/dearby-core/`에 생성된 Kotlin 코드(`kotlin/io/wid/dearby/core/dearby_ffi.kt`, 패키지 `io.wid.dearby.core`), ABI별 `jniLibs/{arm64-v8a,armeabi-v7a,x86_64}/libdearby_ffi.so`, JVM용 `host/darwin-aarch64/libdearby_ffi.dylib`, 어느 코어 커밋인지 적힌 `CORE_VERSION`이 있습니다. 손으로 고치지 않습니다. 코어를 올리면 코어 저장소에서 `scripts/vendor.sh android ../dearby-android`를 다시 돌리고 이 폴더의 변경을 커밋합니다.
- **연결**(`app/build.gradle.kts`): `sourceSets`의 `kotlin.srcDir` · `jniLibs.srcDir`로 두 폴더를 가리키고(AGP 9.5에서 그대로 됩니다), 생성 코드가 쓰는 JNA(`net.java.dev.jna:jna` `@aar`)를 더했습니다. `ndk.abiFilters`로 코어의 `.so`가 있는 세 ABI만 APK에 싣습니다: JNA와 CameraX가 가져오는 x86 · mips 폴더가 APK에 있으면 그 ABI의 기기가 코어 없는 쪽을 골라 첫 호출에서 죽습니다. ktlint는 `.editorconfig`의 `[vendor/**] ktlint = disabled`로 이 폴더를 보지 않고, R8로 줄일 때를 위해 `app/proguard-rules.pro`에 keep 규칙을 두었습니다(지금은 줄이지 않습니다).
- **부르는 곳**: 글자는 코어가 정하고 화면은 받은 그대로 놓습니다(`label` · `value` · `remaining` · `spoken`).

| 코어 함수 | 앱에서 |
| --- | --- |
| `feedLine` | 홈 · 전체 목록 · 프로그램 화면의 활동 행 모집 줄(`ActivityLabels.rowLine`), 지난 활동의 상태 줄(`PastActivityLabels.statusLine`) |
| `discoverLine` | 발견 · 검색 결과의 활동 행 모집 줄, 활동 상세 머리의 남은 시간 캡슐(`ActivityLabels.headLine`) |
| `dayHeading` | 날짜 소제목(`ActivityDayHeader`) |
| `dateText` | `LocalDate.parenthesizedText`(`12월 1일 (화)`)를 쓰는 모든 곳 |
| `countdownText` · `daysUntil` | 남은 시간이 지났는지 가리는 데만 씁니다. **글자는 앱의 `shared/lib/Dday.kt`가 정합니다**(2026-11-18 결정): `D-n · 무엇`, 오늘이면 `오늘 · 무엇`, 14일을 넘으면 `12월 24일 (목) · 무엇`(`ddayWithWhat`). 모집 줄의 무엇은 모집 예정이면 `모집 시작`, 아니면 `마감`. 내 활동 행(`MyActivityLabels.nextLine`) · 맞춤 대기열 카드 캡슐(`queueDday`) · 활동 목록 행의 모집 줄(`ActivityLabels.rowSchedule`) · 상세 머리 캡슐(`recruitmentDday`) · 일정 · 과제가 모두 이 함수를 씁니다. 코어의 `countdownText`는 `4시간 19분 후`를 주고 14일 규칙이 없어, 코어를 고치기 전까지 앱이 감쌉니다 |
| `exchangeUrl` · `exchangeCodeFromUrl` | 명함 QR의 주소 만들기와 읽기(`ExchangeQr`) |
| `isHandleFormat` · `handleHint` | 핸들 형식 검사와 안내 글(`entities/profile/Handle.kt`) |

- 값의 약속: 코어의 `now`는 1970년부터의 **초**(`Instant.epochSecond`), 날짜는 서울 달력(`LocalDate.toCore()`), 모르는 시각은 채우지 않고 넘깁니다(`ActivityMoment.toCore()`). 앱의 `RecruitmentStatus`와 이름이 같아 코어의 것은 `import … as CoreStatus`로 받습니다. 첫 호출 때 JNA가 `.so`를 엽니다.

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
- 의존성은 Gradle이 평소 받는 Google · Maven Central 저장소의 것만 쓰고 카탈로그에 적습니다: `navigation-compose`(탭 이동 · 타입 안전 라우트 · 탭별 상태 저장), `okhttp`(HTTP, 세션이 토큰 붙이기와 refresh를 얹는다), `kotlinx-serialization-json`(+ 같은 Kotlin 버전의 직렬화 컴파일러 플러그인, 서버 JSON과 오류 본문), `kotlinx-coroutines-android`(클라이언트가 직접 쓰는 코루틴), `material-icons-core`(탭 아이콘. BOM이 정한 버전), `credentials` · `credentials-play-services-auth`(Credential Manager, Android 13 이하는 Play 서비스로 돈다) · `googleid`(Sign in with Google 요청과 ID 토큰), `browser`(Apple · 디스코드 · GitHub 인가를 여는 Custom Tab), `coil-compose` + `coil-network-okhttp`(Coil 3, 관련 앱의 원격 아이콘. 이미지에는 Bearer를 붙이는 세션 클라이언트를 쓰지 않고 Coil 기본 클라이언트를 씁니다), `camera-camera2` · `camera-lifecycle` · `camera-view`(CameraX, QR 탭 "찍기"의 카메라 미리 보기와 프레임 분석), `zxing:core`(QR 그리기와 읽기. 기기 안에서만 돌고 Play 서비스가 필요 없습니다).
- 출시 서명 설정은 아직 없습니다. 서명 키와 비밀 값은 저장소에 두지 않습니다.

## 비밀 파일

SDK·서명에 쓰는 파일은 `secrets/`(커밋하지 않음)에 둡니다. 옛 배포 폴더에서 옮겨 왔고 빌드가 직접 읽지 않습니다. SDK·출시 서명을 붙일 때 아래 자리로 옮기거나 설정에서 읽습니다. 값은 README·커밋에 적지 않습니다.

| 파일 | 쓰는 곳 | 붙일 때 |
| --- | --- | --- |
| `google-services.json` | Firebase(푸시) | `app/google-services.json`으로 복사해 둡니다(`cp secrets/google-services.json app/`, 커밋하지 않음). 이 파일이 있을 때만 빌드가 Google 서비스 플러그인을 붙입니다(아래 "푸시와 알림") |
| `android-upload.jks` | Google Play 업로드 키(출시 서명) | 출시 서명 설정에서 읽습니다 |
| `signing.env` | 업로드 키의 경로 · 비밀번호 · 별칭 | 같은 곳 |
| `mobile.env` | `GOOGLE_SERVER_CLIENT_ID`(Credential Manager Google 로그인에서 서버가 검증하는 웹 클라이언트) | 그 값을 빌드 설정 `DEARBY_GOOGLE_SERVER_CLIENT_ID`로 넣습니다(아래 "로그인") |

## 구조(FSD)

```
app/src/main/kotlin/io/wid/dearby/
  app/        DearbyApplication(앱 범위 객체 조립 AppGraph) · MainActivity(edge to edge, singleTask, 링크 · 로그인 콜백 받기)
              · DearbyApp(테마 + 탭 막대 + 이동 + 로그인 · 프로필 만들기 시트 조립)
    navigation/  Routes(탭 루트 라우트 · 다른 사람 프로필 · 프로젝트 상세 · 활동 상세 · 프로그램 · 조직 라우트) · DeepLink(dearby:// · 디스코드 콜백 해석) · GitHubCallback(GitHub 인가 콜백 쿼리)
  views/      탭 루트 네 화면: home(홈) · discover(발견 탭) · openactivities(지원할 수 있는 활동의 전체 목록) · pastrecord(지난 활동 추가) · cards(QR 탭: 내 QR · 찍기) · contacts(연락처 탭: 받은 명함 목록 · 찾기) · profile(내 프로필 탭) · 안쪽 화면 activity(활동 상세) · program(프로그램 화면) · organization(조직 화면) · userprofile(다른 사람 프로필) · projectdetail(프로젝트 상세) · profileedit(프로필 수정 · 프로젝트 묶음) · settings(설정 · 계정 · 권한 · 화면 모드) · receivedcard(받은 명함 상세) · mycards(내 명함 관리 · 명함 고치기)
  widgets/    tabbar: 탭 막대(DearbyTab, DearbyTabBar(떠 있는 유리 알약. 스크롤하면 숨는다), DearbyTabScaffold) · activitylist: ActivityRow(활동 목록 행. 지난 활동 스타일 포함. 왼쪽 열의 썸네일 세로 가운데를 글 열의 세로 가운데에 맞춘다: `shared/ui/RowThumbnailAlignment`의 `DearbyThumbnailCenter`, 내 활동 행 · 프로그램 행 · 자리 표시 행도 같다) · ActivityRowPlaceholder · programlist: ProgramRow(조직 화면의 프로그램 행) · organizationlist: OrganizationRow(하위 조직 행) · loadstate: LoadFailureRow · MoreFooter · DetailStatus(다시 시도 줄 · 더 보기 줄 · 상세 상태 자리)
  features/
    auth/          로그인 시트와 제공자별 흐름 · 설정의 연결(SignInController · LoginSheet · Pkce)
    changehandle/  핸들 바꾸기 시트
    editprofile/   프로필 수정의 항목 시트: 연락처 · SNS(ProfileEntrySheet) · 링크(ProfileLinkSheet) · 연결된 GitHub 디스코드(ConnectedEntrySheet) · 저장 실패 문구(ProfileSave)
    editproject/   프로젝트 시트(ProjectSheet) · 링크로 앱 추가(AppAddSheet) · GitHub 저장소 추가(RepositoryAddSheet) · GitHub 인가 요청과 콜백 처리(GitHubAuthorization · GitHubController) · 실패 문구(ProjectFailureText)
    createprofile/ 처음 프로필 만들기(ProfileOnboarding · CreateProfileSheet)
    inquiry/       지원팀 문의 시트(InquiryApi · InquirySheet)
    recruitmentalert/ "열리면 알림" 걸기 · 풀기(RecruitmentAlertController)와 단추(RecruitmentAlertButton · RecruitmentAlertToggle)
    pastrecord/    목록에 없는 활동 추가 · 개인 기록 고치기 시트(PastRecordSheet: 이름 · 조직 검색해 고르기 또는 적기 · 종류 · 시작 끝 달 · 링크 · 수료)
    cardexchange/  QR 읽기(QrScanner: CameraX + ZXing) · 화면 밝기 올리기(KeepScreenBright)
  entities/
    session/  Session(로그인 상태 · 토큰 보관 · Bearer 붙이기 · 401 refresh · 로그아웃) · AccountApi(탈퇴)
    identity/ Identity · IdentityApi(연결된 로그인 목록 · 해제) · IdentityStore
    profile/  ProfileApi(내 프로필 · 다른 사람 프로필 · 만들기 · 고치기 · 핸들 확인) · Profile(응답 모양) · ProfileLinks(연락처 · 소셜 링크를 아이콘 줄 · 이메일 전화 줄로) · ProfileEdit(고치기 본문 · 입력 정리 · 항목 종류 · 저장 실패 분류) · ui/HandleField(핸들 입력 칸)
              · MyProfileStore(내 프로필을 나눠 쓴다 · 저장은 한 번에 하나) · Handle(핸들 형식) · ui/ProfileSummary(프로필 머리) · ui/Avatar(사진 · 첫 글자 원) · 서비스 로고
    project/  Project(응답 모양 · 연 · 월 · 작업 기간) · ProjectEdit(폼 값 · 요청 본문 · 입력 규칙) · ProjectApi · ProjectLookups(미리 보기 · 저장소 목록 · 기여 수 응답) · MyProjectsStore(목록 · 저장은 한 번에 하나)
              · ContributionCounter(기여 수 세기) · GitHubRepositoryCatalog(공개 저장소 목록) · ProjectFailure(실패 분류) · ProjectLabels(글) · ui/ProjectRow · ui/RelatedAppIcon(Coil) · ui/ProjectLabelViews(앱 줄 · 저장소 줄) · ui/ProjectTag
    activity/ ActivityModels(응답 모양 · 서울 날짜 · 시각 읽기) · ActivityApi(공개 목록 · 한 건) · ActivityFeedStore(홈 목록 하나) · ActivityDetailStore(상세) · ActivityLabels(행 · 머리 글 · 날짜 묶기 · 남은 시간)
              · ActivityChoices(구분 안내 판정과 문구) · PastActivityLabels(지난 활동 기준일 · 상태 줄) · ActivityHead · ActivityFailure · ui/(TrackGroupIcon · ActivityFailureText)
    program/  Program(응답 모양: 조직 · 활동 개수) · ProgramKind(종류 글) · ProgramApi(한 건 · 조직별 목록) · ProgramLabels(개수 줄 · 최근 활동 글) · ui/(ProgramThumbnail · ProgramCover · ProgramKindIcon · ProgramKindLabel · ProgramColors)
    card/     Card(명함 · 받은 명함 · 건넨 명함 · 교환 코드의 모양) · CardApi(명함 · 교환 코드 · 교환 · 받은 명함 · 건넨 명함) · CardLabels(만난 곳 글 · 담을 수 있는 항목 · 만난 곳 후보)
              · ExchangeQr(QR에 넣는 주소 만들기 · 읽기 · QR 칸) · ui/QrImage(QR 그리기)
    pastrecord/ PastRecord(내 등록 요청 · 요청 본문 · 폼 값 PastRecordDraft · 종류 목록 · 글) · PastRecordApi(적기 · 내 요청 · 고치기 · 지우기)
    organization/ Organization(응답 모양. 목록 항목은 상위 사슬이 빈 같은 모양) · OrganizationApi(한 건 · 하위 조직) · OrganizationLogo(썸네일 후보 순서) · ui/OrganizationThumbnail
  shared/
    ui/       DearbyTheme · DearbyColors · DearbyTypography · DearbyShapes · DearbySpacing(여백 토큰) · DearbyShadow(dearbyShadow) · DearbyGlass(DearbyBackdropHost · DearbyGlass) · DearbyFloatingTopBar · DearbyLivePill · DearbyCard(카드 · 그림자 · 가는 선) · DearbyGroup(줄 묶음 · 머리글 · 구분선) · DearbyAddRow · DearbyMotion · ThemeMode
              · DearbyButton(채움 · 바탕색 버튼, 체크 칸 · 분할 전환 색) · DearbyTextField(입력 칸) · DearbySwitch · DearbySnackbar(토스트 모양 SnackbarHost) · DearbyPopup(메뉴 · 대화상자 · 시트의 다크 선)
              · EntrySheetFrame(항목 시트 틀) · MonthPickerDialog(연 · 월 고르기) · SharedBounds(공유 요소 전환) · RememberNow
              · DearbyChoiceSheet(하나 고르기 바텀 시트) · DearbyChip(고르는 칩) · DearbySegmented(분할 전환) · DearbyViewToggle(보기 전환 아이콘 단추)
              · LogoTile(로고 후보 타일) · BrandColor · DearbyBannerHead(배너 + 걸친 로고) · DearbyCountLine · DearbyListCard · DearbyMetaLine
    lib/      Core(공용 코어에 넘기는 날짜 변환) · ExternalLink(바깥 링크를 Intent ACTION_VIEW로 연다) · Pkce(PKCE · state 난수) · Text(글자 수 자르기 · 한 줄 입력 정리) · SeoulDate(서울 날짜 · 시각 글) · SquareImage(고른 그림을 정사각 JPEG로 줄이기) · Uuid · WebUrl · PagedFeed(쪽으로 이어 받는 목록) · DetailState(상세 한 건 상태) · Share(웹 주소 · 공유 시트)
    api/      ApiClient(OkHttp + kotlinx.serialization) · ApiException · ProblemDetail · UploadApi(파일 올리기: 올릴 주소 받기 + 저장소 PUT)
    storage/  SecureStorage · SecureStore(Android Keystore로 암호화한 작은 저장소) · ThemeModeStore(화면 모드)
```

- 웹과 같은 계층 이름(app · views · widgets · features · entities · shared)으로 패키지를 나누고 아래로만 참조합니다. 쓰는 계층만 만듭니다. 같은 계층끼리는 참조하지 않아, 로그인 뒤 프로필 확인처럼 두 기능을 잇는 일은 `app`(AppGraph · DearbyApp)이 합니다. Kotlin 패키지 이름에 `-`를 쓸 수 없어 웹의 `create-profile`은 `createprofile`입니다.
- 웹은 Next의 pages와 겹치지 않게 FSD의 pages 계층을 views라 부르고, 앱도 같은 이름을 씁니다.

## 보기 전환

계약 DECISIONS 2026-11-18: 내용은 같고 보여 주는 모양만 바뀌는 전환은 세그먼트 탭 대신 작은 아이콘 단추(`shared/ui/DearbyViewToggle`)입니다. 제목 줄 오른쪽에 두고, 단추마다 48dp 누르는 자리(기본 리플)이며, 고른 것은 민트 원 위의 청록 아이콘이고 나머지는 보조색 아이콘입니다. 접근성 이름(`contentDescription`)은 `격자로 보기` · `목록으로 보기` · `달력으로 보기`이고 `selected` 상태로 읽힙니다. 쓰는 곳: 시간표 화면 전체의 격자 · 목록(앱 막대 `actions`), 활동 상세 일정 카드의 달력 · 목록(`TimelineCard`의 `trailing`). 내용이 바뀌는 전환은 세그먼트(`DearbySegmented`)를 그대로 둡니다: 시간표 `내 일정 | 전체`, 내 프로필 `활동 | 프로젝트`, QR 탭 `내 QR | 찍기`, GitHub 저장소 넣기 `고르기 | 직접 입력`.

## 프로필 보기

내 프로필 탭(`views/profile`)과 다른 사람 프로필(`views/userprofile`)은 같은 프로필 머리(`entities/profile/ui/ProfileSummary`)를 씁니다(시안 ㉗-a · ㉗-aK · ㉗-i, 보기만. 프로필 수정과 설정은 다른 이슈). 서버 계약은 [profile.md](https://github.com/fixabley/dearby-server/blob/main/docs/api/profile.md) · [project.md](https://github.com/fixabley/dearby-server/blob/main/docs/api/project.md)입니다.

- 머리: 프로필 사진 원(사진이 없거나 받는 동안 · 받지 못했을 때는 이름 첫 글자) 옆 이름 · `@핸들` · 직업, 아래 소개(3줄까지), 가입 시기(`2026년 10월에 가입`, 프로필을 만든 시각을 서울 시각으로. 내 프로필에만), 아이콘 줄, 이메일 · 전화 줄. 값이 없는 칸은 그리지 않습니다.
- 아이콘 줄은 웹과 같은 두 묶음입니다(2026-11-10 사용자 결정): `연락처`(디스코드 · LINE · WhatsApp, 메신저 · 통화)와 `SNS`(GitHub · LinkedIn · Behance · Pinterest · Threads · TikTok · Facebook · X · Instagram · Notion, 끝에 사용자가 넣은 링크). 종류 → 묶음 표와 순서는 `ProfileLinks.kt`의 `ServiceKind` 한 곳이고 항목이 없는 묶음은 라벨도 그리지 않습니다. 버튼은 `OutlinedIconButton`(40dp, 누르는 영역 48dp)이고 서비스 로고는 벡터 드로어블(아래 "서비스 로고")이며 화면 읽기 이름은 서비스 이름입니다(Pinterest만 지침의 행동 유도 문구 "Pinterest에서 보기"). 사용자가 넣은 링크는 링크 아이콘(↗)이고 이름은 넣은 제목이나 주소의 호스트입니다.
- 주소 만들기(서버는 사용자 이름만 저장하고 주소는 앱이 붙인다, profile.md "소셜 링크" · "연락처"): GitHub `github.com/{이름}`, LinkedIn `www.linkedin.com/in/{이름}`, Behance `www.behance.net/{이름}`, Pinterest `www.pinterest.com/{이름}`, Threads `www.threads.com/@{이름}`, TikTok `www.tiktok.com/@{이름}`, Facebook `www.facebook.com/{이름 또는 숫자 ID}`, X `x.com/{이름}`, Instagram `www.instagram.com/{이름}`, LINE `https://line.me/R/ti/p/~{ID}`, WhatsApp `https://wa.me/{숫자}`, 디스코드 `https://discord.com/users/{externalId}`(숫자 id가 없으면 항목을 뺀다), Notion은 받은 페이지 주소 그대로. 이름은 경로 조각으로 퍼센트 인코딩합니다(한글 LinkedIn 이름 등). 서버가 주는 주소(Notion · 사용자 링크)는 `http(s)`에 호스트가 있을 때만 쓰고, 열 때도 `https · http · mailto · tel`만 엽니다(`intent:` · `javascript:` 등은 열지 않는다). 모르는 종류는 그리지 않습니다(서버가 종류를 늘려도 깨지지 않는다).
- 이메일 · 전화는 줄(`ListItem`)입니다. 줄을 누르면 값을 복사하고 오른쪽 ↗를 따로 누르면 메일 쓰기 · 전화 걸기(`mailto:` · `tel:`, 숫자와 `+`만)를 엽니다. 복사 확인은 Android 13(API 33) 이상이 시스템 표시를 띄우므로 앱은 알리지 않고, 12L(API 32) 이하에서만 Snackbar로 "복사했어요"를 알립니다. 이 머리에는 인증 표시를 붙이지 않습니다(시안 ㉗-a · ㉗-i에 없고, 인증 여부는 프로필 수정에서만 보입니다). 인증된 전화(`+82` 뒤 10자리)는 여기서도 `010-1234-5678`로 보이고 복사하며 걸기 주소(`tel:`)만 원문을 씁니다. 바깥 링크는 `Intent.ACTION_VIEW`로 열고 열 앱이 없으면 Snackbar로 알립니다.
- 프로젝트(`entities/project`): 프로필 머리가 먼저 보이고 목록은 따로 불러옵니다(불러오는 중 · 빈 목록 `아직 프로젝트가 없어요` · 실패 `다시 시도`). 행은 시안 ㉙-u0대로 이름 · 작업 기간(`2025년 3월 ~ 진행 중`), 오른쪽에 관련 앱 아이콘 3개까지와 GitHub 저장소 수입니다. 앱 아이콘은 서버가 준 원격 `iconUrl`(App Store 아이콘이나 올린 아이콘)을 Coil로 그리고, 없거나 받는 동안 · 받지 못했을 때는 이름 첫 글자 상자입니다(아래 "프로젝트"). 줄을 누르면 프로젝트 상세로 갑니다.
- 상태: 로그아웃 상태는 `로그인`(쓸 수 있는 제공자가 있을 때만), 프로필이 없으면 `아직 프로필이 없어요`와 `프로필 만들기`, 불러오지 못하면 `프로필을 불러오지 못했어요`와 `다시 시도`입니다. 이미 받은 프로필은 탭에 다시 들어와 새로 받는 동안 그대로 보이고, 새로 받지 못해도 지우지 않습니다. 로그아웃하면 프로필과 프로젝트를 비웁니다(`AppGraph`).
- 다른 사람 프로필은 `GET /v1/profiles/{handle}`(열린 경로)를 `authenticated = false`로 부릅니다: 만료된 Bearer를 붙이면 서버가 401로 막기 때문입니다. 핸들은 소문자로 바꿔 형식(3~20자)과 예약어를 확인한 뒤에만 경로에 넣고, 없는 프로필(404)과 불러오기 실패를 구분해 보입니다. 가입일은 오지 않고 교환 요청 버튼은 명함 교환이 생긴 뒤 붙입니다. 라우트 `UserProfileRoute(handle)`는 있지만 들어오는 곳(딥 링크 · 참여자 목록)은 뒤 이슈가 만듭니다: `navController.navigate(UserProfileRoute(handle))`로 엽니다.
- 안전 영역: `DearbyApp`이 바깥 `Scaffold`의 안쪽 여백을 `consumeWindowInsets`로 소비해, 안쪽 화면의 `Scaffold` · 앱 막대가 같은 여백을 다시 더하지 않습니다. 내 프로필 목록은 탭 막대가 숨은 만큼 아래 여백을 직접 더합니다.

## 명함

QR 탭(`views/cards`), 연락처 탭(`views/contacts`)과 받은 명함 상세(`views/receivedcard`), 내 명함 관리(`views/mycards`)입니다. 탭은 계약 02 "QR 교환"대로 다섯 개(홈 · 발견 · QR · 연락처 · 내 프로필, 2026-11-17 사용자 결정)이고 QR 탭은 다른 탭과 같은 모양(Material Symbols `qr_code_2`)이며 연락처 탭은 `contacts` 아이콘입니다. 규칙은 계약(dearby-contracts `product/05-profile.md` "명함", `02-states-policies.md` "QR 교환")과 서버의 [card.md](https://github.com/fixabley/dearby-server/blob/main/docs/api/card.md) · [card-exchange.md](https://github.com/fixabley/dearby-server/blob/main/docs/api/card-exchange.md)를 따릅니다. 겉모양은 새로 만들지 않고 이 앱의 기존 부품을 씁니다: 분할 전환(내 프로필 탭과 같은 SegmentedButton), 섹션 카드(`DearbyCard`), 줄 묶음과 머리글(`DearbyGroup` · `DearbyGroupHeader`), `ListItem` 줄, `DearbyButton` · `DearbyOutlineButton`, 빈 상태(`DearbyEmptyState`), 바텀 시트 · 대화상자.

- **QR 탭 첫 화면**: 맨 위 분할 전환 `내 QR | 찍기`, 그 아래 QR 카드(또는 카메라)와 만난 곳 줄입니다. 탭 막대는 기본 그대로이고 가운데 솟은 단추는 없습니다. 로그아웃 · 프로필 없음 · 불러오기 실패는 내 프로필 탭과 같은 화면입니다. 앱 막대 오른쪽 단추가 내 명함 관리를 엽니다(내 프로필 탭의 `내 명함` 줄도 같은 화면).
- **연락처 탭**: 맨 위 찾기 칸(닉네임 · 실명 · 핸들 · 소속 줄에 든 글로 화면에서 거른다. 받은 명함이 하나도 없으면 칸을 두지 않는다) 아래 받은 명함 목록입니다. 탭에 올 때마다 다시 받습니다. 받은 명함 상세는 늘 이 탭 위에 열립니다(목록 줄 · QR로 받은 직후 · 내 QR이 찍힌 카드의 `받은 명함 보기`). 받아 둔 명함 옮기기의 토스트도 여기에 뜹니다.
- **내 QR**: 건넬 명함 칩(누르면 고르기 시트, 먼저 골라 둘 명함은 `GET /v1/cards/suggested`) → QR(누르면 화면 가득 크게) → `닉네임 · @핸들` → `N초 뒤 새 코드로 바뀌어요`. QR의 내용은 `<DEARBY_WEB_ORIGIN>/x#<code>`입니다(코드는 조각에 있어 브라우저로 열어도 서버에 가지 않습니다). 코드는 `CardsViewModel`이 받습니다: 60초가 되면, 찍히면(2초마다 `GET /v1/card-exchange-codes/current`), 명함이나 만난 곳을 바꾸면 새 코드를 받고, 받지 못하면 `새로 고침`을 보입니다. 코드 값은 로그에 남기지 않습니다.
- **코드는 탭이 보이는 동안에만**: 이 탭이 맨 앞이고(다른 탭 · 안쪽 화면 · 앱이 뒤로 가면 아님) `내 QR`일 때에만 코드를 만들고, 가려지면 안 쓴 코드를 끕니다(`DELETE /v1/card-exchange-codes/current`). 같은 동안 창의 밝기를 끝까지 올리고(`KeepScreenBright`, 권한 없이 이 창만) 가려지면 원래 값으로 되돌립니다.
- **만난 곳**: 참여 중인 활동(`GET /v1/profiles/me/activities`) 가운데 고릅니다. 오늘이 기간에 드는 활동이 하나면 그 활동이 먼저 골라지고, 여럿이거나 없으면 `활동 없이 날짜만 남아요`로 시작합니다.
- **찍혔을 때**(코드 상태 `USED`): 찍으면 QR을 띄운 사람의 명함만 건네집니다(2026-11-16 결정, 찍은 사람의 명함은 저절로 오지 않음). 카드는 `○○님이 내 명함을 받았어요`와 `거두기`(확인 "거두면 ○○님에게는 공개 프로필만 보여요. 이미 본 내용은 되돌릴 수 없어요" 뒤 `DELETE /v1/given-cards/{id}`)이고 QR은 새 코드로 바뀝니다. 찍힌 순간에 `receivedCardId`가 이미 있으면(전에 받은 사이) 문구는 그대로 두고 `받은 명함 보기`를 함께 둡니다. 없었으면 카드가 떠 있는 동안 5초마다(탭이 보일 때만) 받은 명함 목록을 다시 읽어 그 사람이 생기면 `○○님이 명함을 줬어요`와 `받은 명함 보기`로 바꿉니다. `redeemedByGuest`면 `가입하지 않은 사람이 내 명함을 받았어요`, 얼굴 자리 `?`, `거두기`만(확인 글은 "그 사람에게는")입니다.
- **찍기**: 카메라 권한은 `찍기`에 처음 들어올 때 묻습니다. 거절하면 까닭과 `카메라 허용`(시스템이 더는 묻지 않으면 `설정 열기`)을 보입니다. CameraX 프레임의 밝기 면을 ZXing으로 읽고(기기 안에서만, 사진을 남기지 않음) 이 빌드의 웹 주소와 호스트가 같은 `/x#<43자 코드>`만 받습니다: 다른 QR을 서버에 보내면 못 쓰는 코드로 세어져 교환이 10분 잠기기 때문입니다. 읽으면 고르거나 확인하는 단계 없이 바로 `POST /v1/card-exchanges` `{code}`(본문에 cardId 없음)로 상대의 명함을 받고(카메라 아래 `명함을 받고 있어요`), 받은 명함 상세를 열어 `○○님의 명함을 받았어요`를 알립니다. 실패하면 카메라 아래와 토스트로 까닭을 알립니다(`쓸 수 없는 QR이에요. 상대 화면의 새 QR을 다시 찍어 주세요` · `내 QR이에요. 상대의 QR을 찍어 주세요` · `명함을 받지 못했어요. 다시 시도해 주세요`). 400(못 쓰는 코드 · 내 코드)이 난 코드는 같은 QR이 계속 보여도 다시 보내지 않고(틀린 코드 10번이면 서버가 10분 잠근다, 실패한 코드는 메모리에만), 429면 1분 동안 읽지 않습니다. 앱 링크 `/x#코드`도 같은 길입니다. Debug 기본 웹 주소(10.0.2.2)로 빌드한 앱은 운영 앱의 QR을 받지 않습니다.
- **받은 명함**: 목록은 닉네임, 받은 소속 한 줄, `만난 날짜 · 활동`이고 내가 명함을 준 사람(`givenCard`) 줄에는 `명함 줌` 배지가 붙습니다(최근에 처음 만난 순, 서버 순서 그대로). 상세의 활동 기록 줄에는 수료(`수료 11월 16일 (월)`, 본인이 남겼으면 ` · 본인이 기록함`, 서버 #266)를 붙입니다. 상세는 머리 → 줄 명함 → 만난 곳(바꾸기 · 붙이기: 내가 참가한 활동만) → 받은 항목 → 메모(300자, 본인만)입니다. 메신저 · SNS · 링크는 한 번 눌러 열고, 전화 · 이메일은 누르면 걸기 · 메일 쓰기, 길게 누르면 복사입니다(내 프로필의 "누르면 복사"와 다릅니다: 계약 "받은 항목은 누르면 바로 이어집니다"). 받지 못한 항목은 그리지 않습니다. 메뉴의 `받은 명함에서 빼기`는 확인 뒤 지웁니다.
- **나도 명함 주기**(받은 명함 상세의 `줄 명함` 묶음): `givenCard`가 null이면 나갈 명함 이름(`GET /v1/cards/suggested?activityId=`, 모르면 `마지막에 건넨 명함`)과 `바꾸기`(명함이 여러 장일 때만), `나도 명함 주기` → `PUT /v1/received-cards/{id}/given-card`(직접 고르지 않았으면 본문 없이, 골랐으면 `{cardId}`) → 토스트 `○○님에게 명함을 줬어요`. 준 뒤에는 `{명함 이름} 명함을 줬어요`, `바꾸기`(같은 PUT에 `{cardId}`, 토스트 `건넨 명함을 바꿨어요`), `거두기`(확인 뒤 `DELETE /v1/given-cards/{givenCard.id}`, 토스트 `건넨 명함을 거뒀어요`). 명함이 한 장도 없으면 `○○님에게 줄 명함이 아직 없어요`와 `명함 만들기`입니다. 고르기 시트는 내 QR의 건넬 명함과 같은 부품(`entities/card/ui/CardPickerSheet`)입니다.
- **웹에서 받아 둔 명함 옮기기**(가입하지 않은 채 웹에서 받은 명함, 서버 card-exchange.md "가입한 뒤 옮기기"): 웹의 "앱 열기"는 Android에서 `intent://claim#Intent;scheme=dearby;package=io.wid.dearby;S.claim_code=<코드>;…;end`로 앱을 열어 `dearby://claim` + 문자열 extra `claim_code`로 코드가 옵니다. 앱 링크 `https://dearby.wid.io.kr/claim#<코드>`와 `dearby://claim#<코드>`도 받습니다. 코드는 메모리에만 두고(로그 · 저장소에 남기지 않고 받은 즉시 intent의 주소와 extra를 지운다) `GuestClaimCoordinator`(app)가 로그인 시트(로그아웃이면) → 프로필 만들기(없으면) → `POST /v1/guest/claims` `{code}` 순으로 처리한 뒤 연락처 탭 첫 화면에서 알리고 받은 명함을 새로 읽습니다: 옮기는 동안 `받아 둔 명함을 연락처함으로 옮기고 있어요`, 끝나면 `받아 둔 명함 n장을 연락처함으로 옮겼어요`(0장이면 토스트 없이), 실패(400 `GUEST_CLAIM_INVALID` 등)는 `받아 둔 명함을 옮기지 못했어요. 웹의 받은 명함 화면에서 다시 눌러 주세요`를 길게(10초) 둡니다. 404 `PROFILE_NOT_FOUND`면 코드는 서버에 남으므로 프로필을 만든 뒤 한 번 더 보냅니다. 로그인 시트나 프로필 만들기를 그냥 닫으면 코드를 버립니다. 앱이 꺼져 있다가 링크로 켜져도 첫 intent에서 받습니다.
- **내 명함 관리**: 5장까지, 기본 명함 표시, 명함마다 이름 · 기본 여부 · 담을 항목(지금 프로필에 값이 있는 것만) · 지우기. 항목을 빼거나 받은 사람이 있는 명함을 지울 때는 "상대 화면에서 사라져요"를 먼저 알리고, 지울 때는 다른 명함으로 바꿀지 거둘지 고릅니다(409 `CARD_IN_USE`).
- **바로가기**: 앱 아이콘을 길게 누르면 `QR 교환`이 나오고(`res/xml/shortcuts.xml`) `dearby://cards`로 QR 탭을 엽니다.
- **홈의 빠른 단추**: `QR 교환`은 QR 탭이 생겨 뺐습니다. `오늘 시간표`는 아래 "시간표"(오늘 일정이 없으면 단추 없음).
- **가짜 데이터로 화면 보기(Debug만)**: (시간표는 테크 컨퍼런스만 항목이 있고 다른 활동은 실제 서버처럼 항목이 없는 200 응답이라 "아직 시간표가 없어요"가 보입니다.) 로그인 없이 로그인 뒤 화면을 보려면 `adb -s <에뮬레이터> shell am start -n io.wid.dearby/.app.FakeModeActivity --ez on true`로 켜고 앱을 다시 엽니다(끄기는 `--ez on false`). 내 QR이 찍힌 상태는 `--es scenario <이름>`: `redeemed`(처음 받는 사람) · `known`(전에 받은 사이) · `gave`(찍힌 뒤 명함을 줌) · `guest`(가입하지 않은 사람). 옮기기는 코드가 `fail…`이면 실패, `none…`이면 0장, 그 밖은 2장입니다. 켜면 로그인한 것처럼 시작하고 모든 서버 요청에 `app/src/debug/assets/fake`의 고정 응답을 돌려주며 서버로는 아무것도 보내지 않습니다. 코드는 `app/src/debug`에만 있고 Release에는 빈 구현(`app/src/release`)이 들어갑니다.
- 아직 없는 것: 받은 명함 찾기 · 활동별 묶기, 건넨 명함 목록(상대마다 바꾸기 · 거두기. `GET /v1/given-cards`의 모양은 `receiver`가 null · `guest: true`인 게스트 기록까지 읽게 해 두었다), 연락처 앱으로 내보내기. 교환 알림(`CARD_EXCHANGED`)을 누르면 여는 곳은 아래 "푸시와 알림"입니다.

## 설정

내 프로필 탭 우상단 톱니(`Icons.Outlined.Settings`, 로그인했을 때만)로 엽니다(시안 ㉗-h · ㉗-hK · ㉗-c · ㉗-c2 · ㉗-e · ㉗-f). 프로필이 없어도 열립니다. 라우트는 `SettingsRoute` · `AccountSettingsRoute` · `PermissionsRoute` · `ThemeModeRoute`로 탭 루트가 아니라 탭 막대가 숨습니다. 줄은 Material 3 `ListItem`을 바탕색에 1dp 선을 두른 모서리 12의 묶음(`DearbyGroup`, 웹 ItemGroup)에 모았고, 누름은 기본 리플입니다.

| 화면 | 줄 | API |
| --- | --- | --- |
| 설정(`views/settings/SettingsScreen`) | 사진 · 이름 카드(프로필이 있을 때만, 프로필 수정으로) → 계정 설정 → 환경설정(권한 · 화면 모드 값) → 리소스(스토어 리뷰하러 가기 ↗ · 지원팀 문의하기) → 로그아웃(확인 대화상자) → 바닥 줄 `Dearby 버전 (빌드)` · 이용약관 · 개인정보 처리방침 · 오픈소스 라이선스 | `POST /v1/inquiries` |
| 계정(`AccountSettingsScreen`) | 핸들(바꾸기 시트) → 연결된 로그인(연결 · 해제) → 계정 삭제(확인 대화상자) · 가입일 | `PATCH /v1/profiles/me`, `GET /v1/identities/me`, `POST /v1/identities/{google\|apple-web\|discord}`, `DELETE /v1/identities/{provider}`, `DELETE /v1/users/me` |
| 알림(`NotificationSettingsScreen`) | 시스템 알림이 꺼져 있으면 맨 위 "알림이 꺼져 있어요" · `알림 켜기` → 모집 › 새 모집 알림 → 내 활동 › 선발 결과 묻기(스위치) | `GET` · `PATCH /v1/notification-settings/me` |
| 소속(`AffiliationsScreen`, 계정 설정 아래 `소속`) | 안내 → (보낸 메일이 있으면) `{주소}로 인증 메일을 보냈어요` · 다시 보내기(60초) · 그만두기 → 인증한 소속(도메인 · 기한, 기한이 지나면 `기한 지남` · `다시 인증`, 지우기 확인, `소속 추가`) → 동아리(참가 기록으로 생긴 소속, `본인이 기록함`) → 동아리 등록 요청(내 요청의 `확인 중` · `등록됨` · `등록하지 않음`과 까닭, `동아리 등록 요청` 시트) | `GET /v1/affiliations/me`, `POST /v1/affiliations`, `DELETE /v1/affiliations/{id}`, `GET` · `POST /v1/club-requests(/me)` |
| 캘린더 구독(`CalendarSubscriptionScreen`) | 안내 글 → `Google 캘린더에 구독` · `주소 복사` → `새 주소 만들기`(확인 대화상자) → 캘린더에 들어가는 것(확정 · 선발 중 · 찜) | `GET` · `POST /v1/calendar-feeds/me` |
| 차단한 사람(`BlockedUsersScreen`, 소속 아래) | 안내 → 최근에 차단한 순으로 사진 · 이름 · `@핸들 · 2026년 11월 15일 차단`과 `풀기`(묻지 않음), 줄을 누르면 공개 프로필. 비면 "차단한 사람이 없어요" | `GET /v1/blocks/me`, `DELETE /v1/blocks/{handle}` |
| 권한(`PermissionsScreen`) | 캘린더 접근: 지금 상태, 누르면 앱 정보 설정 | 없음(`checkSelfPermission`으로 읽기만) |
| 화면 모드(`ThemeModeScreen`) | 시스템 · 라이트 · 다크 라디오 줄 | 없음 |

- **소속 인증**(서버 affiliation.md, 계약 02 "소속" [미정 D-16]): `소속 추가` 시트에서 조직을 이름으로 찾고(하위 조직이 있으면 그 아래에서, 학과처럼 최하위 조직만 소속이 된다. 동아리는 고르지 않는다) → 고른 조직과 상위 조직의 홈페이지 도메인으로 주소를 미리 확인 → `인증 메일 받기`. 웹의 프로필 이메일 인증(웹 docs/flows/contact-verification.md)과 같은 Firebase 이메일 링크 로그인이고(`shared/lib/FirebaseEmailLink`, 의존성 `firebase-auth`), 돌아올 주소는 `${DEARBY_WEB_ORIGIN}/verify-affiliation?organizationId=<조직>`(앱 링크로 이 앱이 받는다, 웹의 `/verify-email`과 갈라 프로필 이메일이 바뀌지 않게, 웹도 같은 주소). 링크의 `organizationId`가 있으면 그 조직으로 잇고, 이 기기에 보낸 기록이 없으면(웹에서 보낸 메일) 메일을 받은 주소를 물어 이어 간다. 보낸 주소 · 조직 · 계정 · 시각을 이 기기의 암호화 저장소에 1시간 둔다. 링크를 열면 설정 › 소속을 열고(로그아웃이면 로그인부터) `signInWithEmailLink` → ID 토큰 → `POST /v1/affiliations {organizationId, idToken}` → Firebase 사용자 지우기 · 로그아웃(`features/affiliation/AffiliationVerifier`, 앱 범위). 오류 문장: 503 `EMAIL_VERIFICATION_DISABLED`와 Firebase 설정이 없는 빌드는 "지금은 소속 인증을 할 수 없어요"(추가를 막는다), `EMAIL_DOMAIN_MISMATCH` · `ORGANIZATION_HAS_NO_DOMAIN` · `ORGANIZATION_NOT_LEAF` · `CLUB_USES_PARTICIPATION` · 토큰 오류(링크 만료) · 429 · 다른 기기에서 연 링크, 연결 실패 · 502는 같은 토큰으로 `다시 시도`. 가짜 모드는 Firebase를 부르지 않는다(보내기는 바로 성공, `oobCode`가 든 주소를 링크로 본다, `wrong…` 주소면 서버가 도메인이 맞지 않다고 답한다).
- 연결은 로그인과 같은 증표 받기(`SignInController.link`)를 쓰고 교환만 다릅니다: 로그인 상태에서 `POST /v1/identities/…`(204)로 보내고 세션은 건드리지 않습니다. 브라우저로 나간 Apple · 디스코드는 대기 로그인(`PendingSignIn.link`)이 콜백을 연결로 잇습니다. 연결 상태(`LinkUiState`)는 로그인 시트 상태와 따로라 연결 실패가 로그인 시트를 열지 않고 알림창으로 나옵니다. 한 번에 한 흐름만 돌고, 연결하러 나간 사이 로그아웃했으면 늦게 온 콜백은 버립니다. 닫은 계정 화면에 남은 연결 실패는 다음에 열 때 알림창으로 나올 수 있습니다. 설정 값이 없거나 서버가 꺼 둔(503 `PROVIDER_DISABLED`) 제공자는 연결 줄도 숨깁니다. 성공하면 목록과 프로필(디스코드 연락처)을 다시 받습니다. 제공자 이름은 연결 주소만 `apple-web`이고 해제 · 목록은 `apple`입니다.
- 해제는 연결이 둘 이상일 때만 보이고 확인 대화상자를 거칩니다. 409 `LAST_SIGN_IN_METHOD`는 알림창, 404(이미 끊김)는 목록만 다시 받습니다. 해제한 뒤 프로필도 다시 받습니다.
- 탈퇴(`AccountApi.delete`)는 복구 없음 · 로그인 연결 끊김 · 30일 뒤 파기 · 핸들 2년 못 씀을 알리는 확인을 받은 뒤 `DELETE /v1/users/me`, 204면 이 기기의 토큰을 지웁니다. 실패하면 로그인을 유지하고 알림창으로 알립니다(401로 refresh까지 거절되면 세션이 끝나 화면이 닫힙니다). 세션이 끝나면 `DearbyApp`이 열려 있던 설정 화면들만 닫고 내 프로필 탭으로 돌아갑니다(다른 화면에서 끝난 세션은 건드리지 않습니다).
- 캘린더 구독(서버 calendar-feed.md, iOS와 같은 문구): `Google 캘린더에 구독`은 `webcalUrl`을 받는 캘린더 앱이 있으면 그 앱으로 열고, 없으면(Google 캘린더 앱은 `webcal`도 주소 구독도 받지 않는다) https 주소(`url`)를 복사한 뒤 "Google 캘린더 웹의 ‘다른 캘린더 › URL로 추가’에 붙여 넣으면 이 기기의 Google 캘린더에도 보여요" 대화상자와 `URL로 추가 열기`(`calendar.google.com/calendar/r/settings/addbyurl`)를 보입니다. `새 주소 만들기`는 "지금 주소는 바로 끊겨요…"를 물은 뒤 `POST`합니다. 주소는 로그에 남기지 않습니다.
- 가입일은 프로필을 만든 날(`joinedAt`, 서울 날짜)입니다. 서버에 계정 가입 시각은 없습니다(auth.md "내 계정"). 프로필이 없으면 가입일 줄도 없습니다.
- 핸들 입력 칸(`HandleField`)은 프로필 만들기와 핸들 바꾸기가 함께 씁니다. 지금 핸들과 같으면 묻지 않고 변경이 꺼져 있습니다.
- 지원팀 문의 시트는 이메일(프로필 이메일 연락처로 미리 채움, 254자)과 내용(2000자)을 보냅니다. 쓴 것이 있으면 스와이프 · 바깥 · 뒤로 가기 · 취소가 한 번 묻습니다(`confirmValueChange`). 429는 "지금은 문의를 받지 못해요" 안내입니다.
- 권한 줄: 허용했으면 "허용됨", 허용하지 않았고 앱이 아직 묻지 않았으면(`CalendarPermissionMemory`의 `asked`가 false) "아직 묻지 않음"의 누를 수 없는 줄, 물었는데 허용하지 않았으면 "허용 안 됨"이고 누르면 앱 정보 설정으로 갑니다. `READ_CALENDAR`는 매니페스트에 선언했고 요청은 이 화면이 아니라 활동의 "내 캘린더와 겹치는지 보기"가 합니다.
- 스토어 줄은 `https://play.google.com/store/apps/details?id=io.wid.dearby`를 엽니다. 약관 링크는 `DEARBY_WEB_ORIGIN`의 `/terms` · `/privacy` · `/licenses`입니다.
- **신고와 차단**(서버 block.md · report.md, 계약 02 "차단한 상대와는 교환되지 않습니다" · "신고 · 차단한 상대에게는 내 카드가 보이지 않습니다", 웹 docs/flows/cards.md "신고와 차단"과 같은 문구): 공개 프로필(로그인했고 내 프로필이 아닐 때만) · 받은 명함의 앱 막대 ⋯와 참가자 목록 줄 끝 ⋯에 `신고하기` · `차단하기`(오류색, 이미 차단했으면 `차단 풀기`로 묻지 않고 바로). 차단했는지는 앱 범위 `BlockStore`(`entities/block`, 로그아웃하면 비움)의 `GET /v1/blocks/me`로 압니다. 차단 확인 대화상자 "{이름}님을 차단할까요?" → `PUT /v1/blocks/{handle}`. 참가자 목록에서 차단하면 그 줄을 뺍니다. 신고 시트(`features/block/ReportSheet`): 사유 넷 중 하나, 자세한 내용(500자, 기타면 꼭) → `POST /v1/reports/profiles`, 보내는 동안 닫히지 않고, 되면 "신고했어요. 운영팀이 살펴볼게요" 뒤에 아직 차단하지 않은 사람이면 "{이름}님도 차단할까요?"를 묻습니다. 409 `REPORT_ALREADY_PENDING` · 404는 시트 안의 문장. 409 `USER_BLOCKED`(내가 차단한 사람의 QR 찍기 · 나도 명함 주기)는 "차단한 사람과는 명함을 주고받을 수 없어요. 설정 › 차단한 사람에서 풀 수 있어요"(QR은 같은 코드를 다시 보내지 않습니다). 상대가 나를 차단한 경우는 서버가 드러내지 않아(400 · 404) 지금 문장 그대로입니다. 가짜 데이터: 차단 목록 한 사람, 찍기 코드가 `blocked…`면 409, 하린을 차단하면 나도 명함 주기가 409, 신고는 `minjun`이면 409, 같은 팀 초대 메시지를 두 번 신고하면 409.
- 아직 없는 것: 사용 통계 · 광고 데이터 공유, 행사 진행 중 표시 스위치(서버 `eventInProgress`. 진행 중 알림이 생길 때 더한다).

## 프로필 수정

내 프로필 탭 우상단 연필(프로필이 있을 때만, 설정 톱니 왼쪽) 또는 설정 맨 위 사진 · 이름 카드에서 엽니다(시안 ㉗-b, `views/profileedit`, 라우트 `ProfileEditRoute`는 탭 막대가 숨고 세션이 끝나면 설정처럼 닫힙니다). 서버 [프로필 API](https://github.com/fixabley/dearby-server/blob/main/docs/api/profile.md) "고치기"를 따르고 iOS · 웹과 같은 뜻으로 저장합니다. 서버 문서와 컨트롤러 · 요청 DTO는 같았습니다.

| 영역 | 동작 | API |
| --- | --- | --- |
| 사진 | 원 아래 `사진 바꾸기`로 Photo Picker에서 고르면 완료와 따로 바로 올려 붙인다(아래). 사진이 있으면 `사진 바꾸기`가 작은 메뉴(사진 고르기 · 사진 지우기)를 열고 없으면 바로 고른다(메뉴는 시안에 없고 사용자 결정, 2026-11-12) | `POST /v1/uploads`, 저장소 `PUT`, `PATCH /v1/profiles/me`의 `imageUploadId` |
| 핸들 | 줄을 누르면 `ChangeHandleSheet` | `PATCH /v1/profiles/me`의 `handle` |
| 기본 | 이름(필수) · 직업 · 소개 칸. 직업 · 소개 칸 끝에 공개 스위치(값이 비면 꺼지고 눌리지 않는다). `완료`가 바뀐 칸만 한 번에 저장하고 닫는다 | `PATCH /v1/profiles/me`의 `name` `job` `jobPublic` `bio` `bioPublic` |
| 연락처 | 이메일 · 전화 · 디스코드 · LINE · WhatsApp. 이메일 · 전화는 값을 고치지 않는다(아래) | `contacts` 배열 |
| SNS | GitHub · LinkedIn · Behance · Pinterest · Threads · TikTok · Facebook · X · Instagram · Notion | `socialLinks` 배열(Instagram만 `contacts`) |
| 링크 | 개인 사이트 · 블로그, 5개까지 | `links` 배열 |

- 구성: `ProfileEditScreen`이 위 순서로 그립니다. 항목 묶음은 넣은 것만 줄(로고 · 값, 비공개면 자물쇠)이고 아래 "추가" 줄이 아직 안 넣은 종류를 `DropdownMenu`로 고릅니다(남은 종류가 하나면 바로 시트, 링크는 5개가 되면 줄이 사라집니다). 줄을 누르면 항목 시트(`ModalBottomSheet`)입니다. 시트는 입력 칸 + 공개 스위치 줄 → `추가` · `저장`이고 새 항목은 비공개로 시작합니다. 입력이 바뀌면 스와이프 · 바깥 · 뒤로 가기 · 취소가 닫지 않고 한 번 묻고 저장 중에는 내려가지 않습니다. 고치기 시트에는 `추가`/`저장` 왼쪽에 오류색 휴지통 단추가 있고 누르면 확인 대화상자("프로필에서 빠져요. 다시 넣을 수 있어요") 뒤에 지웁니다. 줄을 밀어 지우는 동작은 만들지 않았습니다(되돌리기 알림 없이 지워지고 TalkBack으로 찾기 어렵습니다).
- 편집 화면이라 뒤로 가기 대신 닫기(X)와 `완료`를 둡니다. 초안(이름 · 직업 · 소개와 공개 둘)이 연 때와 다르면 닫기 · 시스템 뒤로가 `수정한 내용을 저장하지 않고 닫을까요?`를 한 번 묻습니다. 저장 중에는 뒤로가 무시됩니다. 초안과 연 때의 기준은 회전 뒤에도 남고(`rememberSaveable`), 열린 시트는 이름(`handle` · `entry:<type>` · `link:<주소>` · `link-new`)으로 남고, 되살아났는데 그릴 항목이 이미 없으면 바로 닫힙니다.
- 저장은 `MyProfileStore.update`가 한 번에 하나만 보냅니다(가는 중이면 `ProfileUpdateBusyException`, 화면은 `updating` 동안 줄 · 단추를 막되 입력 칸은 막지 않아 키보드가 사라지지 않습니다). 본문은 보내는 순간의 프로필에 얹어 만듭니다(`ProfileEditing`): 배열은 통째로 바뀌므로 한 항목을 바꿔도 나머지를 지금의 공개 여부와 함께 다시 보냅니다(응답 모델을 그대로 쓰며 `public: false`는 키가 빠지는데 서버는 빠진 것을 비공개로 읽습니다). `socialLinks`의 github, `contacts`의 discord는 빼고 보냅니다(넣으면 400). 앱이 모르는 종류는 지우지 않고 그대로 돌려보냅니다. 응답은 보낼 때와 세대가 같을 때만 반영하고(그 사이 로그아웃했으면 버립니다) 반영하면 먼저 시작한 `GET`의 늦은 옛 응답을 버립니다. 보낸 뒤에 화면이 사라져 취소돼도 응답은 반영합니다(`NonCancellable`).
- 기본 칸은 연 때와 다른 칸만 보냅니다(iOS는 다섯 칸을 늘 보냅니다): 건드리지 않은 칸을 다른 기기에서 바뀐 값 위에 덮어쓰지 않으려는 것이고, 바뀐 것이 없으면 요청 없이 닫습니다. 직업 · 소개를 비울 때는 빈 문자열을 보냅니다. `ProfilePatch`는 모든 칸의 기본값이 null이어야 합니다(`ApiClient`의 Json이 기본값과 같은 칸을 쓰지 않는 것이 "빼면 그대로"를 만들고, `name: null`은 400 · `job: null`은 직업을 지웁니다).
- 입력 정리는 앱이 입력 도중 바로 고칠 수 있는 것만 합니다(`ProfileInput`): 길이(유니코드 문자 수. 이름 30 · 직업 40 · 소개 150 · 링크 이름 30 · 주소 500), 한 줄 칸의 줄바꿈 · 제어 문자 빼기, 소개 3줄(`\r\n`은 `\n`으로, 줄바꿈은 두 번까지), 프로필 주소를 통째로 붙여 넣으면 사용자 이름만 남기기(`linkedin.com/in/` 등. 옛 주소 `threads.net/@` `twitter.com/` `line.me/ti/p/~`, Facebook `profile.php?id=`, 퍼센트 인코딩 풀기 포함). 한 줄 칸에 붙여 넣은 줄바꿈은 공백이 됩니다. 링크와 Notion 주소에 스킴이 없으면 보낼 때 `https://`를 붙입니다. 서비스별 사용자 이름 규칙과 LINE 소문자 · WhatsApp 숫자만 같은 정리는 서버가 하고, 400의 `detail`을 그대로 보입니다.
- GitHub · 디스코드는 연결돼 있을 때만 줄이 나오고 시트에서 공개 여부만 바꿉니다(`PATCH /v1/social-links/github` · `PATCH /v1/contacts/discord`). 응답이 항목 하나뿐이라 프로필은 서버가 돌려준 `public`으로 로컬에서 치환합니다(요청 본문 `{"public": false}`는 기본값 없이 선언해 `false`가 빠지지 않게 합니다). 연결 · 끊기는 이 화면에서 하지 않습니다(디스코드는 설정 › 계정, GitHub는 저장소 가져오기와 함께).
- 이메일 · 전화는 서버가 인증을 거친 값으로만 바꾸므로(다른 값이나 없던 값을 보내면 400 `EMAIL_CHANGE_REQUIRES_VERIFICATION` · `PHONE_CHANGE_REQUIRES_VERIFICATION`) 앱에서 값을 고치거나 더하지 않습니다(`EntryKind.requiresVerification`). 인증된 줄(`verified` true)에만 오른쪽에 `인증됨`이 붙고(시안 ㉗-b에 `인증됨`뿐이라 false는 아무것도 붙이지 않습니다) 비공개면 자물쇠가 그 오른쪽에 붙으며, 줄을 누르면 시트에서 값을 글자로 보이고 공개 스위치와 지우기만 합니다. 연락처 추가 메뉴에는 이 둘이 없습니다(남는 종류가 없으면 추가 줄도 없습니다). 지우기 확인은 "지우면 새로 인증해야 다시 넣을 수 있어요"입니다. 인증된 전화(`+82` 뒤 10자리)는 `010-1234-5678`로 바꿔 보이고(`domesticPhone`, 서버에는 원문) 값은 서버에 저장된 글자 그대로 다시 보내므로 400이 나지 않습니다. 다른 기기가 인증으로 값을 바꾼 뒤에야 400이 나는데, 그때는 프로필을 다시 받아 새 프로필에 얹어 한 번 더 보냅니다(LINE 같은 다른 연락처 저장은 그대로 됩니다). 이메일 · 전화 시트 자신의 낡은 값이면 또 400이라 서버 문장이 이 상황에 맞지 않아 보이지 않고, 404처럼 프로필을 다시 받아 맞춘 뒤 시트를 닫습니다(`runSave`).
- WhatsApp 시트에만 "공개로 켜면 번호가 그대로 보여요" 한 줄이 있습니다(서버 문서의 요구). 다른 화면에는 설명 줄을 두지 않습니다.
- 저장 실패(`ProfileSaveFailure`): 네트워크 "인터넷 연결을 확인하고 다시 시도해 주세요", 400 서버 `detail`(없으면 "입력한 내용을 확인해 주세요"), 401 "로그인이 만료됐어요. 다시 로그인해 주세요"(세션이 refresh로 먼저 흡수해 거의 닿지 않고 끝난 세션은 화면이 닫힙니다), 429 "요청이 너무 많아요. 잠시 뒤 다시 시도해 주세요", 409는 `detail`이 있을 때만 그 문장, 나머지 "저장하지 못했어요. 잠시 뒤 다시 시도해 주세요". 404(프로필이 사라졌거나 GitHub · 디스코드 연결이 끊김)는 프로필을 다시 불러와 맞추고 시트를 닫습니다(프로필이 없어지면 화면도 닫힙니다). 시트 안은 빨간 글(화면 읽기 낭독)이고 화면(완료)은 알림창입니다.
- 접근성: 스위치는 "직업 공개" 같은 이름을 직접 주고(머리글 옆 "공개" 글자는 읽지 않습니다), 항목 줄은 하나의 버튼으로 "종류, 값, (인증된 이메일 · 전화는 인증됨), 공개/비공개, 버튼, 고치기" 순으로 읽습니다. 지우기 단추 이름은 "<종류> 지우기"입니다.
- 사진(서버 profile.md "사진" · uploads.md, 웹 `photo.ts`와 같은 흐름): 고르면 `ProfileEditViewModel.changePhoto`가 그림을 정사각형 가운데 자르기 · 한 변 512px(작은 원본은 키우지 않음) · JPEG 품질 85로 줄이고(`shared/lib/SquareImage`, 어떤 형식이든 JPEG로 다시 인코딩해 HEIC(Android 9 이상) · 투명 PNG(흰 바탕)도 같은 길이고 EXIF 회전을 따르며 EXIF · GPS는 새 파일에 복사하지 않습니다), `UploadApi.upload`로 업로드 id를 받아 저장소에 PUT한 뒤 `PATCH /v1/profiles/me`에 `imageUploadId`만 보냅니다(이름 · 직업 · 소개 초안과 따로 가서 `완료`와 닫기 확인에 얽히지 않습니다). 올리는 동안 `busy`가 켜져 화면 위 진행 막대가 뜨고 닫기 · 완료 · 다른 저장 · `사진 바꾸기`가 막힙니다. 성공하면 Snackbar "사진을 바꿨어요"를 보입니다. 저장소 PUT은 Authorization · 쿠키 없이, 앱이 더하는 헤더 없이 서버가 준 `content-type`만 붙여 보냅니다(OkHttp 기본 헤더 Host · User-Agent · Accept-Encoding · Content-Length는 서명 밖입니다. 세션 클라이언트도 Bearer를 우리 API 주소에만 붙이지만 토큰 붙이기 · refresh에 얽히지 않게 인터셉터가 없는 별도 `OkHttpClient`로 보내고, 본문에는 종류를 주지 않아 서버가 준 헤더가 그대로 나갑니다). 실패하면 알림창(`PhotoFailure`, 웹 문장)에 `다시 시도`가 있고 실패한 단계부터 다시 합니다: 저장(PATCH)이 연결 실패 · 5xx면 같은 업로드 id로 저장만, 그 밖(`UPLOAD_NOT_FOUND` · `UPLOAD_MISMATCH` · 저장소 PUT 실패 · 429 등)은 같은 사진으로 올릴 주소부터 새로 올립니다(한 업로드 id는 한 번만 붙습니다). 그림을 읽지 못했거나(그림이 아님 · 너무 커서 메모리 모자람) 저장소가 꺼져 있으면 다시 시도가 없습니다. 서버가 저장소 설정이 없으면(503 `STORAGE_DISABLED`, 올릴 주소 받기든 PATCH든) "지금은 사진을 바꿀 수 없어요"(웹과 같은 문구)를 보이고 그 화면에서 `사진 바꾸기`를 숨깁니다. 응답의 `imageUrl`은 `Avatar`(`SubcomposeAsyncImage`, `https`만)가 그립니다. 사진 지우기는 `PATCH /v1/profiles/me`에 `{"imageUploadId": null}`을 보내고(`ProfilePatch.withoutPhoto`: 코틀린 null은 본문에서 빠져 "그대로"가 되므로 `JsonNull`을 싣습니다) 성공하면 Snackbar "사진을 지웠어요", 실패하면 알림창(다시 시도 없이 `사진 지우기`를 다시 고릅니다)입니다. 지우기는 저장소를 쓰지 않아 저장소가 꺼져 있어도 서버는 받지만, 그 화면에서는 `사진 바꾸기`와 함께 숨깁니다. 프로필 만들기(`POST /v1/profiles`)에는 사진 칸 시안이 없어 `imageUploadId`를 연결하지 않았습니다.
- 맨 아래 `프로젝트` 묶음은 아래 "프로젝트"에 있습니다.
- 아직 없는 것: 이메일 · 전화 값 바꾸기(Firebase 인증, fixabley/dearby-android#74), 활동 이력 · 내 정보(시안 ㉗-b의 나머지), 디스코드 연결 · 끊기와 GitHub 끊기.

## 앱 링크

운영 웹 주소(`https://dearby.wid.io.kr`)의 링크를 기기 카메라나 다른 앱에서 열면 이 앱이 열려 해당 화면으로 갑니다(Android App Links). 앱이 없으면 웹이 열립니다.

- **받는 주소**(`AndroidManifest.xml`의 `autoVerify` intent-filter, 호스트 `dearby.wid.io.kr`): `/x`(명함 QR), `/claim`(받아 둔 명함 옮기기), `/discover`, `/cards` · `/cards/…`, `/activities/…`, `/programs/…`, `/organizations/…`, `/users/…`, `/verify-affiliation`(소속 인증 메일의 링크). 로그인 콜백(`/auth/…`) · `/open` · 설정 · 약관은 받지 않아 브라우저가 엽니다.
- **경로 → 화면**(`app/navigation/DeepLink.kt`의 `web`): `/activities/{id}` 활동 상세, `/programs/{id}` 프로그램, `/organizations/{id}` 조직, `/users/{handle}` 다른 사람 프로필, `/discover` 발견 탭, `/cards…` QR 탭, `/x#<코드>` QR 탭이 바로 받고 연락처 탭 위에 받은 명함 상세, `/claim#<코드>` 받아 둔 명함 옮기기 뒤 연락처 탭(코드가 없거나 모양이 틀리면 연락처 탭). `dearby://` 링크와 같은 길(`MainActivity` → `DearbyApp`)로 처리합니다. id는 UUID, 핸들은 형식이 맞을 때만 그 화면으로 가고 아니면 가까운 탭 루트로 갑니다(브라우저로 되돌리지 않습니다). 로그인이 필요한 곳(QR 탭 · 연락처 탭 · QR 받기)은 로그아웃이면 로그인 시트를 먼저 올리고 이어 갑니다. 탭으로 가는 링크는 그 탭의 첫 화면을 엽니다(안쪽 화면에서 링크를 받아도 저장해 둔 안쪽 화면을 되살리지 않는다).
- **명함 QR**: 주소의 조각에서 코어 `exchangeCodeFromUrl`이 코드를 꺼냅니다. 코드는 1회용이라 로그에 남기지 않고 intent의 주소를 비웁니다. 코어는 이 빌드의 웹 주소(`DEARBY_WEB_ORIGIN`)와 호스트가 다르면 코드를 거절하므로, 웹 주소가 기본값(10.0.2.2)인 Debug 빌드는 운영 QR 링크를 받아도 받기 없이 QR 탭만 엽니다(다른 서버의 코드를 로컬 서버에 보내지 않습니다). 그 밖의 운영 링크는 Debug 기본 빌드에서도 화면을 열지만 내용은 그 빌드의 서버에서 찾습니다.
- **자동 인증**: 웹의 `https://dearby.wid.io.kr/.well-known/assetlinks.json`에 패키지 `io.wid.dearby`와 서명 인증서의 SHA-256 지문이 있어야 링크가 묻지 않고 앱으로 열립니다. 서명마다 지문이 다릅니다: Debug 키(`./gradlew signingReport`), 업로드 키, Play 앱 서명 키(Play Console의 앱 무결성). 스토어 배포본은 Play 앱 서명 키의 지문이어야 합니다.
- **확인**: 연결 파일이 나가기 전에는 `adb shell am start -a android.intent.action.VIEW -d "https://dearby.wid.io.kr/activities/<id>" io.wid.dearby`처럼 패키지를 지정해 화면 이동을 봅니다. 나간 뒤에는 `adb shell pm verify-app-links --re-verify io.wid.dearby` 뒤 `adb shell pm get-app-links io.wid.dearby`에서 `dearby.wid.io.kr: verified`인지 봅니다.

## 이동과 탭 막대

- 탭 루트(홈 · 발견 · QR · 연락처 · 내 프로필)에서만 아래 탭 막대(`DearbyTabBar`, 시안 `.tabs`의 떠 있는 유리 알약)가 보이고 안쪽 화면에서는 숨깁니다. 새 안쪽 화면은 `app/navigation/Routes.kt`에 라우트를 더하면 막대가 저절로 빠집니다(탭 루트 라우트가 아니므로).
- 탭 막대는 화면 위에 떠 있어 레이아웃 자리를 차지하지 않습니다(`DearbyTabScaffold`: 화면 `Scaffold` + 겹친 막대). 탭 루트의 목록은 막대 뒤까지 이어지므로 아래 여백에 `LocalTabBarInset`(막대 높이 63 + 12)을 더합니다. 탭 루트에서 내용을 아래로 스크롤하면 막대가 아래로 내려가 숨고 위로 스크롤하면 다시 나옵니다(시안 ①-s: iOS는 작은 캡슐로 줄고 Android는 숨는다). `BottomAppBarDefaults.exitAlwaysScrollBehavior`의 스크롤 상태를 막대의 `translationY`로 옮깁니다. 탭을 바꾸면 막대를 다시 냅니다. 한계: 스크롤이 없는 화면에서는 막대가 숨지 않습니다. 줄어든 막대의 고른 탭은 "탭 막대 펼치기" 단추이고(누르면 이동하지 않고 펼친다) 보이지 않는 탭은 화면 읽기에서 뺍니다. 탭의 이름은 아이콘의 `contentDescription`이고 라벨 글자는 화면 읽기에서 뺍니다.
- 화면 전환은 모두 0.3초 안입니다. 탭 전환은 Material 3 fade through(`DearbyMotion`: 나감 90ms, 들어옴 210ms + 지연 90ms). 시스템이 하는 전환(예측형 뒤로 가기 등)은 그대로 둡니다. 새 애니메이션도 300ms를 넘기지 않습니다.
- 탭 이동은 탭마다 상태를 저장하고 복원합니다(`saveState` · `restoreState`).

### 딥 링크

매니페스트가 scheme `dearby`와 디스코드 로그인 콜백 scheme(`discord-<Client ID>`)의 `VIEW`를 `MainActivity`로 받습니다(`singleTask`라 로그인 브라우저가 돌려보내도 새 화면을 쌓지 않고 열려 있는 화면의 `onNewIntent`로 들어옵니다). `app/navigation/DeepLink.kt`가 주소를 해석하고(iOS의 `DeepLink`와 같은 모양), 로그인 콜백은 `MainActivity`가 바로 로그인 쪽(`SignInController`)으로, 나머지는 `DearbyApp`이 처리합니다. 이동 그래프의 딥 링크(`navDeepLink`)에는 묶지 않았습니다. 로그인 시트가 받는 `dearby://auth/apple?code=…`나 로그인을 거쳐 이어지는 명함 저장 링크는 이동 그래프만으로 못 다루기 때문입니다.

- 지금 받는 것: 탭 루트 `dearby://home` · `discover` · `cards`(QR 탭, 바로가기와 옛 링크) · `qr` · `contacts` · `profile`(경로 · 쿼리 없음), 애플 웹 로그인 끝 `dearby://auth/apple?code=<UUID>` 또는 `?error=cancelled|failed`(둘 중 하나만), 디스코드 로그인 끝 `discord-<Client ID>:/authorize/callback?code=…&state=…`(또는 `error=…&state=…`, `iss`가 있으면 `https://discord.com`), GitHub 인가 끝 `dearby://social-links/github?code=…&state=…`(또는 `error=…&state=…`, 아래 "프로젝트"). 모르는 쿼리 이름이 있거나 같은 이름이 두 번 오거나 모양 · 길이가 틀리면 `Unrecognized`입니다.
- 받아 둔 명함 옮기기: `dearby://claim` + 문자열 extra `claim_code`(웹의 `intent://`), 또는 `dearby://claim#<코드>`. 코드는 43자 base64url만 받습니다.
- 받는 화면이 아직 없어 무시하는 것(`Unrecognized`): `dearby://cards/{id}…`(옛 명함 링크). 받는 이슈가 `DeepLink`의 case로 올립니다.
- 어느 앱이든 아무 값이나 실어 보낼 수 있으니 경로와 쿼리는 믿을 수 없는 입력입니다. case를 더할 때 모양과 길이를 엄격히 확인하고, `code` 같은 1회용 값이 든 주소는 로그에 남기지 않습니다.
- 회전이나 프로세스 재생성 뒤에는 처음 intent의 링크를 다시 처리하지 않습니다(`savedInstanceState == null`일 때만). 로그인 콜백과 GitHub 콜백은 예외입니다(아래 "로그인" · "프로젝트").

## 테마

- **면과 그림자**(2026-11-17 사용자 결정: 모양은 NT7 시안 그대로, 같은 날의 "평평하게" · "회색 바탕" · "옅은 카드 면 #F4F6F6" 결정은 폐기): 라이트는 흰 바탕에 흰 면 카드와 부드러운 그림자(시안 `0 2px 14px rgba(20,32,31,.08)` + `0 0 0 .5px rgba(0,0,0,.03)`)입니다. `Modifier.dearbyShadow(shape, DearbyElevation)`이 카드 · 줄 묶음 · 타일 · 버튼 · 칩에 겁니다(`Card` 8dp, 유리 `Float` 10dp, 청록 단추 `Teal` 10dp). Android의 고도 그림자(`Modifier.shadow`)로 CSS의 번짐 그림자를 근사한 것이라 시안보다 윤곽이 조금 선명합니다. 다크는 그림자가 보이지 않아 밝기로 높이를 나타냅니다: 바탕 `#0F1112` → 카드 · 조작 면 · 떠 있는 면 `#202427`(`cardFill()` · `controlFill()`) + 0.5dp 흰색 6% 선(시안 `.dk`), 진행 막대의 빈 칸 · 분할 전환 트랙 `trackFill()`(`#F1F1F4` · `#1A1D1F`). 민트 면 `#142B2C`와 청록 채움 `#007F80`은 그대로입니다. 누름은 Material 3 리플입니다.
- **유리**(2026-11-17): 떠 있는 탭 막대 · 앱 막대의 단추 알약 · 대기열 화면의 닫기 · 카운터 · ⋯은 시안 `.glass`(`rgba(255,255,255,.74)` + `blur(18px)` + 0.5dp 선 + 그림자, 다크 `rgba(36,40,43,.72)`)입니다. `DearbyBackdropHost`가 뒤 화면 내용을 `GraphicsLayer`로 한 번 더 녹화하고, `DearbyGlass`가 자기 자리의 조각을 `BlurEffect`(Android 12 이상)로 흐려 깐 뒤 반투명 색을 올립니다. 시안의 `saturate(1.6)`은 따르지 않습니다. Android 12 미만이거나 뒤 화면을 모를 때(대기열 같은 전체 화면)는 같은 색을 더 진하게 올린 반투명 면으로 근사합니다. 시트 · 대화상자 · 입력칸 · 메뉴(다크)는 `dearbyHairline()` 선을 씁니다. 전환은 Navigation Compose 기본 enter/exit(페이드), `ModalBottomSheet`, 예측형 뒤로 가기(`enableOnBackInvokedCallback`)를 그대로 쓰고, 기기의 "동작 줄이기"면 화면 전환을 없앱니다.

기본은 시스템 설정을 따라 라이트 · 다크를 고르고, 설정 › 화면 모드에서 라이트 · 다크로 고정할 수 있습니다(`ThemeModeStore`, 이 기기 SharedPreferences. `DearbyTheme(mode)`가 정하고 `isDearbyDark()`로 내려 보내므로 화면은 `isSystemInDarkTheme()`를 직접 부르지 않습니다. 상태 표시줄 · 내비게이션 막대 아이콘 밝기는 `SystemBarsEffect`가 다시 정하고, 리소스 한정자 `-night`는 시스템만 따르므로 쓰지 않습니다. 앱이 뜨기 전 창 배경(`themes.xml`)만 아직 시스템을 따라 시스템과 다른 모드로 고정했다면 첫 프레임 전 한순간 어긋날 수 있습니다). 브랜드 청록을 쓰므로 동적 색(Material You)은 쓰지 않습니다. 겉모양 값의 원천은 웹 디자인 시스템입니다(`dearby-design-system`의 `src/styles.css` 토큰과 `src/components`, 2026-11-16 사용자 결정: 웹 · iOS · Android의 겉모양을 같게 맞춘다). 탭 막대 · 화면 이동 · 애니메이션과 시스템 동작(리플, 예측형 뒤로 가기, edge to edge, 시트 · 대화상자 · 메뉴의 동작)은 Android 관례 그대로이고, Material 3 컴포넌트에 색 · 모서리만 입힙니다.

- 색: `DearbyColors.kt`의 `lightColorScheme` · `darkColorScheme`. 면 칸은 모두 바탕색이고 회색으로 풀리는 칸이 없습니다. 시안의 옅은 트랙색(`--fill`)은 `trackFill()` 하나입니다.
  버튼은 시안대로 캡슐입니다. Material 3 기본 shape가 이 표와 다른 컴포넌트는 공용 부품이 `shape`를 넘깁니다: `DropdownMenu`(기본 6)는 `DearbyDropdownMenu`가 12를, `OutlinedTextField`(기본 6)는 `DearbyTextField`가 12를 줍니다.
| 웹 토큰 | 라이트 | 다크 | Material 3 칸 · 상수 |
| --- | --- | --- | --- |
| background · card · popover · muted · input | #FFFFFF | #0F1112 | background · surface · surfaceVariant · surfaceDim · surfaceBright · surfaceContainerLowest~Highest(시트 · 대화상자 · 메뉴 · 탭 막대 · 카드가 모두 이 값) · surfaceTint(높이에 따른 청록 덧칠을 끈다) · tertiaryContainer |
| foreground | #111113 | #F2F4F5 | onBackground · onSurface · inverseSurface |
| muted-foreground | #6E6E73 | #9AA3A8 | onSurfaceVariant(보조 글자 · 안 고른 탭 · 꺾쇠 · 꺼진 스위치의 테두리) |
| border | #D8D8DC | 흰색 8% | outline · outlineVariant(구분선 · 줄 묶음 · 입력 칸 · 분할 전환 · 소셜 링크 버튼의 테두리) |
| accent-foreground(바탕 · 카드 위 청록 글자) | #007172 | #2FB3B4 | primary · secondary(글자 · 아이콘 · 초점 선 · 진행 표시) |
| primary(청록 채움 면) + primary-foreground | #007F80 + #FFFFFF | 같음 | 상수 `TealFill` · `OnTealFill`(`DearbyButton` · D-day 배지 · 켜진 스위치 · 체크 칸 · 고른 날짜). colorScheme 칸이 아니다 |
| accent · secondary · segment-thumb(민트 면) | #E2F1F0 | 청록 16% | primaryContainer · secondaryContainer(배지 · 칩 · 탭 알약 · 분할 전환의 고른 칸 · 자리 표시 · 진행 트랙의 남은 칸) |
| mint(민트 채움 컨트롤) | #E2F1F0 | #142B2C(불투명) | `mintFill()`(담은 상태의 "내 활동에 추가" 타일) |
| mint-foreground(민트 위 청록 글자) | #007172 | #2FB3B4 | onPrimaryContainer · onSecondaryContainer |
| destructive | #C5221F | #FF6B5F | error · onErrorContainer. errorContainer는 빨강 10%(웹 Badge destructive) |
| amber(상태 캡션 글자만) | #9A5B00 | #F0B44C | tertiary · onTertiaryContainer |
| shadow-control의 선 | 검정 3% | 흰색 6% | `dearbyHairline()`(카드 · 떠 있는 컨트롤의 0.5dp 선). 다크의 메뉴 · 대화상자 · 시트도 같은 흰색 6% |
| toast · toast-action | 검정 85% · #5FD4D2 | #0F1112 + 흰색 15% 선 | `DearbySnackbarHost` 안의 상수 |

  - **글자 청록 · 빨강은 웹보다 조금 진합니다**(2026-11-18 인터페이스 점검): 웹 `accent-foreground` #007F80은 회색 묶음 면(`#F1F1F4`) 위 4.40:1, 웹 `destructive` #D93025는 4.23:1이라 4.5:1에 모자랍니다. Android 라이트의 `primary` · `secondary`는 #007172(흰 5.83 · 회색 면 5.17 · 민트 면 5.01)로, `error` · `onErrorContainer`는 #C5221F(흰 5.80 · 회색 면 5.14 · 민트 면 4.99 · 빨강 10% 배지 위 4.90)로 둡니다. 채움 면(`TealFill`)은 그대로 #007F80입니다. 다크 값은 그대로입니다.
  - **경계선 3:1**(`fieldBorder()`: 라이트 #86868B · 다크 #6F777C): 입력 칸(`DearbyTextField`)의 쉬는 상태 테두리와 분할 전환의 고른 칸 테두리. 트랙색 면만으로는 흰 바탕 1.13:1(다크 고른 칸은 카드색과 트랙색 1.08:1)이라 칸이 안 보였습니다.
  - **글자 크기 상한 1.3배**(`CapTextScale`): 칸 크기가 정해진 탭 막대 라벨 · LIVE 알약 · 일정 달력 칸(날짜 · 막대 제목 · "+n", 칸 높이도 같은 배율로 커짐)만 기기의 글자 크기를 1.3배까지만 키웁니다. 그 밖의 글자는 200%까지 그대로 키우고, 고정 폭 틀은 최소 크기 + 늘어남(LIVE 알약 · 지금/다음 칩 · 왼쪽 열) · 두 줄(상태 라벨 · 대기열 단추 · 이유 칩) · "+n"(대기열 태그)로 잘리지 않게 합니다. 시간표 격자 칸은 칸 높이에 들어가는 줄 수만큼만 그립니다.
  - `primary`는 청록 "글자" 칸입니다. 웹 `primary`(#007F80)는 두 모드 모두 채움 면의 색이고 다크 바탕에서 글자로 쓰면 대비가 3.92:1이라, 채움 면은 `TealFill`을 직접 넘기는 공용 부품(`DearbyButton` · `dearbySwitchColors()` · `dearbyCheckboxColors()`)으로만 그립니다. Material 3 기본 채움이 남아 있는 곳(다크의 primary 면)은 `onPrimary`가 바탕색이라 읽히기는 합니다. 라디오 버튼은 채움이 아니라 고리라 기본 색(primary)을 그대로 씁니다.
  - 토큰에 없어 쓰지 않는 값: 웹 `success`(#34C759) · `switch-off`(웹의 iOS식 스위치용. 아래 "스위치"), 호박 채움 면(전에 임의로 정했던 값을 뺐다).
- 글자: `DearbyTypography.kt`. Pretendard만, 웹의 아홉 계층(크기 · 줄 높이 배율 · 굵기)을 Material 3 열다섯 칸에 겹쳐 놓았고 새 크기를 만들지 않습니다: 화면 제목 26/700 = headlineLarge, 섹션 22/700 = headlineMedium, 소제목 · 고정 CTA 17/600 = titleLarge, 행 안 제목 · 기본 버튼 15/600 = titleMedium, 입력 · 목록 행 17/400 = bodyLarge(TextField 입력 글자와 ListItem 제목의 Material 3 기본 칸), 본문 15/400 = bodyMedium, 보조 13/400 = bodySmall, 컨트롤 13/600 = labelLarge, 배지 12/700 = labelMedium, 마이크로 11/400 = labelSmall(대응표는 파일의 KDoc). ListItem의 보조 글 기본 칸(bodyMedium)은 본문 15라 보조 글에는 bodySmall을 직접 줍니다. 배너 큰 이름 34/800은 쓰는 화면이 없어 두지 않았습니다. 한국어는 단어 중간에서 줄을 바꾸지 않도록 `LineBreak.WordBreak.Phrase`를 모든 칸에 줍니다(한 곳 `KoreanLineBreak`). 이 설정은 Android 13(API 33) 이상에서만 효과가 있고, 한국어에서 어절 단위 줄바꿈이 되는지는 실기기에서 아직 확인하지 못했습니다.
- 모서리: `DearbyShapes.kt`와 그 값을 쓰는 곳.

| 값 | Material 3 칸 | 쓰는 곳 |
| --- | --- | --- |
| 6 | extraSmall | 작은 마크 · 작은 로고 상자 · 맞춤 대기열 카드의 커버 썸네일 |
| 12 | small | 썸네일 · 기본 버튼(`DearbyButtonSize.Default`) · 메뉴 · 줄 묶음(`DearbyGroup`) · 입력 칸(`DearbyTextField`) |
| 14 | (칸 없음) | 큰 버튼(`DearbyButtonSize.Large`, 높이 52의 고정 CTA · 시트의 저장)과 그 옆 정사각 아이콘 버튼 |
| 16 | medium | 섹션 카드(`DearbyCard`) · "내 활동에 추가" 타일 |
| 20 | large | 커버 · 배너 · 맞춤 대기열 카드 |
| 24 | extraLarge | 바텀 시트 위쪽 · 대화상자 |
| 캡슐 | CircleShape | 배지 · 칩 · 작은 버튼 · 아이콘 버튼 · 로그인 제공자 버튼 · 검색 칸 · 토스트 |

  버튼은 캡슐이 아닙니다(웹과 같다). Material 3 기본 shape가 이 표와 다른 컴포넌트는 공용 부품이 `shape`를 넘깁니다: `DropdownMenu`(기본 6)는 `DearbyDropdownMenu`가 12를, `OutlinedTextField`(기본 6)는 `DearbyTextField`가 12를, `Button`(기본 캡슐)은 `DearbyButton` · `DearbyOutlineButton`이 12 · 14를 줍니다.
- 여백: `DearbySpacing`. 화면 좌우 여백 `gutter` 24, 섹션 카드 안쪽 `cardInset` 20, 줄 묶음 안 줄 `rowInset` 16. 목록 행은 누르는 영역(리플)이 화면 · 카드 폭 전체가 되도록 행이 스스로 좌우 여백을 가지며(`horizontalPadding`), 탭 루트의 TopAppBar 제목은 `titleInset`만큼 밀어 24에 맞춥니다. 뒤로 가기 · 동작 아이콘의 자리는 Material 3 TopAppBar 그대로입니다(아이콘 그림이 가장자리에서 16).
- 카드와 떠 있는 컨트롤: `DearbyCard` · 타일 · 대기열 카드는 라이트 흰 면 + `dearbyShadow`, 다크 `cardFill()` + 0.5dp 선입니다(청록 덧칠 없음). 줄 묶음 `DearbyGroup`(설정 · 프로필 수정 · 연락처, 시안 `.igrp`)은 그림자 없이 옅은 트랙색(`trackFill()`: 라이트 `#F1F1F4`, 다크 `#1A1D1F`) 면입니다. 메뉴는 라이트에서 그림자가 큰 흰 면, 다크에서 0.5dp 선이고 대화상자 · 바텀 시트는 `dearbyDialogOutline()` · `dearbySheetOutline()` 선을 둘러 스크림 위에서 윤곽을 줍니다.
- 버튼: 채움 버튼은 `DearbyButton`(두 모드 모두 #007F80 + 흰 글자, 라이트에서만 청록빛 그림자 `0 8px 22px rgba(0,127,128,.3)`, 꺼지면 흐리게), 덜 강조하는 버튼은 `DearbyOutlineButton`(흰 조작 면 + 그림자, 본문색 글자), 채움 옆의 가벼운 동작(더 받기)은 `DearbySoftButton`(민트 면 + 청록 글자)입니다. 모두 캡슐이고 기본 크기는 글자 15/600, 큰 것은 높이 52 · 글자 17/600입니다. 기본 높이는 시안이 아니라 누르는 영역 하한인 48입니다. 글자만 있는 버튼(TextButton)과 대화상자 버튼은 Material 3 그대로입니다. 로그인 제공자 버튼도 캡슐입니다(아래 "로그인").
- 입력 칸: `DearbyTextField`(Material 3 `OutlinedTextField`: 옅은 트랙색 면, 모서리 12, 쉬는 상태의 테두리 없음, 글자 17/400, 초점은 청록 2dp 선)이 시트 · 검색의 입력 칸입니다(시안 `.search`). 줄 묶음 안의 입력 칸은 면도 밑줄도 없는 `TextField`(`dearbyInlineTextFieldColors()`)입니다. 쉬는 상태 테두리가 없어 칸은 면과 라벨 · 자리 글자, 초점 선으로 알아봅니다.
- 스위치: Material 3 스위치 모양을 그대로 둡니다(웹의 iOS식 초록 스위치는 플랫폼 표현이라 따르지 않는다). 켜짐은 청록 채움 트랙에 흰 손잡이, 꺼짐은 바탕색 트랙에 보조색 테두리와 손잡이입니다(`dearbySwitchColors()`).
- 분할 전환: `DearbySegmented`(시안 `.seg`): 옅은 트랙(`trackFill()`) 캡슐 안에서 고른 칸의 흰 알약이 미끄러집니다. 설정 등 일부 화면의 Material 3 `SegmentedButton`은 `dearbySegmentedButtonColors()`로 색만 맞춥니다.
- 탭 막대: 떠 있는 유리 알약 `DearbyTabBar`(좌우 18 · 높이 64 · 모서리 32, 탭 라벨 12sp/600). 고른 탭은 청록 글자와 아이콘에 `rgba(0,127,128,.10)` 알약, 안 고른 탭은 라이트 `#3A3A3C` · 다크 보조색입니다. 앱 막대는 `DearbyFloatingTopBar`(시안 `.nav`): 막대 면 없이 목록이 위 가장자리에서 바탕색으로 바래고 가운데 제목 17/600, 오른쪽에 유리 알약 단추 묶음입니다(홈의 설정 · 알림). 커버 머리가 있는 안쪽 화면(활동 상세 · 프로그램 · 조직)은 `DearbyCoverScaffold`: 막대 면 없이 왼쪽 유리 원 뒤로 가기와 오른쪽 유리 원 공유(활동 상세에도 공유가 생겼습니다)만 뜨고 내용이 그 아래로 지나갑니다. 다른 화면의 앱 막대는 묶음별 PR에서 차례로 바꿉니다.

| 항목 | iOS 측정 | Android 값 |
| --- | --- | --- |
| 막대 크기 | 높이 63pt, 폭 360pt(좌우 각 약 21pt), 모서리는 높이의 절반(캡슐) | 높이 63dp, 좌우 21dp, 캡슐 |
| 아래 여백 | 화면 아래 끝에서 약 21pt | 21dp(내비게이션 막대가 더 높으면 그 위) |
| 탭 칸 | 다섯 아이콘 가운데 간격 68.3pt(막대 안쪽 좌우 여백 약 9pt) | 안쪽 9dp, 다섯 칸 같은 폭 |
| 고른 탭 알약 | 폭 76.7pt × 높이 52pt(칸보다 약 8pt 넓음, 위 · 아래 막대와 5.5pt 띄움), 윤곽선 없음 | 칸 + 8dp × 52dp, 캡슐 |
| 아이콘(그림 크기) | 집 27×24, 돋보기 22×22, QR 21×21, 사람 둘 30×20, 사람 원 23×23pt, 위 끝이 막대 위에서 12.7pt | 그림마다 크기를 따로 줌(집 33dp · QR 26dp · 사람 둘 33dp · 나머지 28dp 상자) |
| 라벨 | 10pt, 아이콘 아래 | 10sp/12sp 줄 높이, 500 |
| 라이트 면 | 흰 바탕 위 `#FDFDFD`(위쪽 `#F9F9F9`), 위 · 아래 윤곽선 약 0.33pt `#E3E3E3`~`#E7E7E7`, 옆 가장자리 `#AFAFAF` | 흰색 74% + 흐림, 0.5dp 검정 14% 선 |
| 라이트 그림자 | 막대 아래 약 10pt 안에서 `#FCFCFC`→흰색(거의 없음) | `DearbyElevation.Tab` 6dp · 8% |
| 다크 면 | 바탕 `#0F1112` 위 `#2E3132`(흰색 약 14%), 위 · 아래 가장자리 약 2pt가 `#65686A`→`#353739`로 밝은 선 | 흰색 14% + 흐림, 0.75dp 흰색 25% 선 |
| 고른 탭 알약 색 | 라이트 `#EBEBEB`(검정 약 7%), 다크 `#15191A`(검정 약 54%) | 검정 7% · 54% |
| 안 고른 아이콘 · 글자 | 라이트 `#0F0F0F`, 다크 `#FDFEFF` | 같음 |
| 고른 아이콘 · 글자 | 라이트 `#006B6C`, 다크 `#40C5C6` | 같음 |
| 스크롤 | 줄어듦(`tabBarMinimizeBehavior(.onScrollDown)`), 숨지 않음 | 줄어듦(96dp 스크롤에 걸쳐 64×52 캡슐로) |

- 알림: `DearbySnackbarHost`. Material 3 Snackbar의 동작은 그대로이고 겉모양만 웹 토스트(캡슐, 흰 13/600 글자, 라이트 검정 85%, 다크 바탕색 + 흰색 15% 선)입니다. 폭은 Material 3대로 화면을 채웁니다(웹은 글자 폭).
- 빈 상태: `DearbyEmptyState`는 웹 Empty대로 56dp 민트 원 안 청록 아이콘 → 제목 17/600 → 본문색 설명 → 버튼입니다. 자리 표시(불러오는 중)는 민트 면입니다(웹 Skeleton).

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
- 버튼은 같은 폭 · 높이 56의 캡슐입니다(iOS와 같다). Google은 지침의 Neutral 테마(#F2F2F2 바탕 · #1F1F1F 글자 · 테두리 없음, 라이트와 다크 같다)에 공식 "G"(`res/drawable-nodpi/google_g_neutral.png`, 공식 묶음 `signin-assets.zip`의 Neutral · 글자 없음 · 필 · Android+Web 4x)를 높이 40 기준 규격(G 20, 앞 12 · 뒤 10, 글자 뒤 12)의 1.4배 비율로 놓습니다. Apple은 라이트 검정 · 다크 흰 버튼에 글자만이라 HIG 규격에 못 미칩니다(Apple Design Resources의 Sign in with Apple 로고가 필요하다). 디스코드는 블러플(#5865F2) 바탕에 흰 공식 심볼(`res/drawable/discord_symbol.xml`)이고 공식 로그인 버튼 규격은 없습니다. 순서는 Android 관례로 Google · Apple · 디스코드입니다. 글자는 앱 글꼴(Pretendard 15/600)이라 Google 지침의 Google Sans Medium 14와 다릅니다(한글이 없어 Pretendard를 쓴다).
- Google "G"는 Google이 공개한 signin-assets.zip(https://developers.google.com/static/identity/images/signin-assets.zip)의 `Android + Web/PNG @4x/Neutral`, 글자 없음 · 필 파일을 그대로 쓴 것입니다(SHA-256 앞 8자리 `c8325817…`). 원 안에 #F2F2F2 바탕이 들어 있어 버튼 바탕을 바꾸지 않고, 비활성일 때는 그림만이 아니라 버튼 전체를 흐리게 합니다. 디스코드 심볼은 디자인 시스템 `icons.ts`의 `discord` 경로(디스코드 브랜드 페이지 공식 심볼)를 그대로 옮겼습니다.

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

## 프로젝트

서버 [프로젝트 API](https://github.com/fixabley/dearby-server/blob/main/docs/api/project.md)와 [프로필 API](https://github.com/fixabley/dearby-server/blob/main/docs/api/profile.md)의 "GitHub 연결" · "GitHub 저장소 목록·가져오기" · "GitHub 기여 수"를 씁니다. 구성은 iOS와 같고(iOS `entities/project` · `features/edit-project`), 배치는 시안 ㉙-u0 · ㉙-u7 · ㉙-u · ㉙-u2 · ㉙-u8 · ㉙-u9, 표현은 Material 3입니다. 동작 · 문구는 iOS와 웹을 따릅니다.

| 화면 | 동작 | API |
| --- | --- | --- |
| 내 프로필 탭의 프로젝트 줄(`views/profile`) | 줄(`ProjectRow`: 이름 · 기간, 오른쪽에 관련 앱 아이콘 3개까지와 저장소 수)을 누르면 상세 | `GET /v1/projects/me` |
| 프로젝트 상세(`views/projectdetail`, 라우트 `ProjectDetailRoute(projectId)`) | 읽기 전용. 이름 · 기간 → 관련 앱(아이콘 · 이름 · `iOS · App Store`, `출시` · `직접 입력` 캡슐) → GitHub 저장소(`소유자 · 확인됨`, `내 커밋 · PR · 이슈`와 센 날). 앱 · 저장소 줄을 누르면 바깥 링크로 엽니다. 목록 응답에 이미 있어 따로 부르지 않습니다 | 없음 |
| 프로필 수정의 프로젝트 묶음(`views/profileedit/ProjectEditGroup`) | 프로젝트 줄 + `프로젝트 추가`(20개에서 숨김). 줄을 누르면 고치기 시트. 불러오는 중 · 다시 불러오기 줄 | `GET /v1/projects/me` |
| 프로젝트 시트(`features/editproject/ProjectSheet`) | 이름 → 작업 기간 → 관련 앱 → GitHub 저장소. 만들기는 `추가`, 고치기는 `저장` + 휴지통 단추(확인 대화상자 "지운 프로젝트는 되돌릴 수 없어요"). 폼 통째로 보냅니다 | `POST /v1/projects`, `PUT /v1/projects/{id}`, `DELETE /v1/projects/{id}` |
| 링크로 앱 추가(`AppAddSheet`) | 링크를 넣고 0.4초 멈추면 미리 보기. 찾지 못한 앱은 이름 칸. 같은 앱 막기(App Store는 앱 번호로 견줌) | `GET /v1/related-apps/preview?url=` |
| 저장소 추가(`RepositoryAddSheet`) | `SingleChoiceSegmentedButtonRow`: `GitHub에서 고르기`(검색 + 여러 개 체크) / `직접 입력`(`소유자/저장소`). 비공개 · 조직 저장소는 `더 가져오기` | 아래 "GitHub" |

- 시트는 `ModalBottomSheet`(`EntrySheetFrame`, 프로필 항목 시트와 같은 틀을 `shared/ui`로 올림)이고 앱 추가 · 저장소 추가는 프로젝트 시트 위에 겹칩니다. 입력이 있으면 스와이프 · 바깥 · 뒤로 가기 · 취소가 한 번 묻습니다. 프로젝트 시트의 본문은 스크롤하고 저장 · 지우기 · 취소는 아래에 고정됩니다. 초안은 JSON 문자열로 `rememberSaveable`에 남겨 회전해도 이어지고, 연 때의 프로젝트 id와 기준 초안도 함께 남깁니다. 열린 안쪽 시트도 이름으로 남고, 안쪽 시트의 미리 보기 · 공개 목록은 다시 받습니다. 기여 수 결과는 사라져 `기여 수 세기`로 다시 셉니다(서버가 센 숫자는 7일 남아 저장하면 붙습니다).
- 작업 기간: 시작 줄 · `진행 중` 스위치 · 끝 줄(진행 중을 끄면 끝은 시작과 이번 달 가운데 늦은 달). 줄을 누르면 연 · 월 고르기 대화상자(`MonthPickerDialog`)가 열립니다. Material 3에는 월만 고르는 부품이 없어(`DatePicker`는 날짜까지) 연 이동 단추 + 4x3 월 단추 격자를 가장 단순한 조립으로 짰고, 월을 누르면 바로 고른 것입니다. 연 범위는 2000부터 올해(저장된 값이 밖이면 넓힘). 끝이 시작보다 앞서면 저장할 수 없고 빨간 글이 나옵니다(같은 달은 됩니다). 서버가 `YearMonth`로 읽으므로 `2025-03` 모양(연 네 자리 · 월 두 자리)으로 보냅니다.
- 저장은 `MyProjectsStore.save`가 한 번에 하나만 보냅니다(가는 중이면 `ProjectUpdateBusyException`, 화면은 `updating` 동안 줄 · 단추를 막습니다). 보낸 뒤 시트가 사라져(회전) 취소돼도 응답은 반영하고(`NonCancellable`), 세대 번호가 같을 때만 반영해 로그아웃 뒤 늦게 온 응답이나 먼저 시작한 `GET`의 옛 응답이 새 목록을 덮지 못하게 합니다. 목록을 아직 못 받은 채 저장하면 저장 뒤 다시 받고, 지우기에서 이미 없으면(404) 지운 것으로 봅니다. 저장 중 404 · 403(다른 곳에서 지움, 옛 계정의 목록)이면 목록을 다시 받고 시트를 닫습니다.
- 본문(`ProjectBody`): `name`(앞뒤 공백 뺌, 100자) · `from` · `to`(진행 중이면 키를 보내지 않음) · `relatedApps [{url, name}]` · `gitHubRepositories [{fullName}]`. 고치기에서도 저장된 앱 이름을 늘 보냅니다(Google Play · 웹과 App Store에서 찾지 못한 앱은 이름이 필수. 서버가 이름을 주지 못했으면 스킴을 뗀 주소). 역할 · 확인됨 · 기여 수 · 출처는 서버가 정하므로 보내지 않습니다. 아이콘 직접 올리기(`iconUploadId`)는 만들지 않았고 본문에 칸 자체가 없습니다(null을 보내면 아이콘이 지워집니다).
- 입력 규칙: 이름 100자 · 앱 링크 1000자 · 앱 이름 200자(유니코드 문자), 관련 앱 · 저장소 각각 10개, 프로젝트 20개. 한 줄 칸은 줄바꿈을 공백으로, 다른 제어 문자는 뺍니다. 저장소 이름은 서버 `FULL_NAME_PATTERN`과 같은 규칙으로 먼저 보고 대소문자를 무시해 한 번만 넣습니다.
- 저장 실패 문구(`ProjectSaveFailure`): 네트워크 "인터넷 연결을 확인하고 다시 시도해 주세요", 400 서버 `detail`(없으면 "입력한 내용을 확인해 주세요"), 401 "로그인이 만료됐어요", 409 `PROJECT_LIMIT_REACHED` "프로젝트는 20개까지 만들 수 있어요", 429 "요청이 너무 많아요", 502 "App Store에서 앱 정보를 가져오지 못했어요", 나머지 "저장하지 못했어요". 시트 안은 빨간 글(화면 읽기 낭독)입니다. 프로필 쪽 `ProfileSaveFailure`와 같은 모양이지만 같은 계층(entities)끼리는 참조하지 않아 따로 두었습니다.
- 접근성: 줄은 하나의 버튼이고 화면 읽기가 `모아 가계부, iOS · App Store, 출시, 직접 입력`, `doyun/moa-ios, 소유자 · 확인됨, 내 커밋 128 · PR 12`처럼 한 덩이로 읽습니다. 앱 아이콘은 꾸밈이라 건너뜁니다. 시트 줄의 빼기 단추는 `<이름> 빼기`, 연 · 월 줄은 버튼 + 값, 월 단추는 `2025년 3월` + 선택됨, 저장소 고르기 줄은 체크박스 역할입니다. 오류 · 상태 글은 라이브 영역입니다. 다크 모드는 색 역할(`primaryContainer` · `outlineVariant` · `TealFill`)을 그대로 따릅니다. 직접 넣은 전환 애니메이션은 없습니다(시스템 시트 · 대화상자 기본).

### 원격 앱 아이콘(Coil 3)

`RelatedAppIcon`이 `SubcomposeAsyncImage`로 그립니다. 서버 값이라도 `https`가 아니면 불러오지 않습니다. 받는 동안 · 받지 못했을 때 · 아이콘이 없을 때는 이름 첫 글자를 청록(`TealFill`) 모서리 둥근 사각에 담습니다(시안 ㉙-u0). Coil은 `coil-network-okhttp`가 자기 `OkHttpClient`로 받습니다: 세션의 클라이언트는 `Authorization`을 붙이므로(호스트를 견주긴 하지만) 이미지에는 쓰지 않습니다.

### GitHub

| 단계 | 동작 | 앱 설정 값 |
| --- | --- | --- |
| 공개 저장소 목록 | GitHub가 연결돼 있으면(프로필 소셜 링크에 github) `GET /v1/social-links/github/repositories?page=`: 최근 push 순, 쪽마다 100개. 검색하는 동안 남은 쪽을 5쪽까지 이어 받고 그 뒤는 `저장소 더 보기` | 없음 |
| GitHub 연결 | 연결 안 돼 있으면 `GitHub 연결하고 가져오기`: Custom Tab, PKCE(S256), 무작위 state, scope 없음, `prompt=select_account`, 리디렉션 `dearby://social-links/github` → `POST /v1/social-links/github {code, codeVerifier, redirectUri}` 뒤 프로필을 다시 받는다 | `DEARBY_GITHUB_CLIENT_ID` |
| 비공개 · 조직 저장소 | 연결된 상태에서 `비공개 · 조직 저장소 더 가져오기`: 같은 PKCE 흐름(GitHub App의 Client ID, 계정 고르기 없음) → `POST /v1/social-links/github/repositories`. 결과는 목록 맨 위에 합치고(같은 이름은 한 번) 프로젝트 시트가 닫히면 비웁니다. 가져온 뒤에는(비어 있어도) 안내 글과 `GitHub에서 저장소 고르기`(설치 화면을 브라우저로 열기)가 나오고, 돌아와서 `다시 가져오기`를 누릅니다 | `DEARBY_GITHUB_APP_CLIENT_ID`, 설치 화면 열기는 `DEARBY_GITHUB_APP_NAME`도 |
| 기여 수 | 저장소를 넣으면(GitHub 연결 시) `POST /v1/social-links/github/contributions`로 셉니다. 부르는 중에 더 넣은 것은 큐에 두었다가 끝나면 이어서(10개씩), 실패하면 큐를 버리고 자동으로 다시 부르지 않습니다(서버 제한이 사용자마다 10분에 5번). 줄에 `내 커밋 N · PR N · 이슈 N`, 세는 중 · 세지 못함, 볼 수 없으면(`importRequired`) 가져오기 안내, 얻지 못한 칸이 있으면 `기여 수 세기`. 서버가 센 숫자를 7일 기록했다가 저장할 때 붙이므로 저장 전에 세는 중인 요청을 최대 8초 기다립니다(실패해도 저장은 막지 않음). 새로 센 숫자가 있으면 고치기에서 바뀐 것으로 칩니다 | 없음 |

- 설정 값 세 개는 gradle 속성으로 받고(`-P` · 환경 변수 · `local.properties`, 위 서버 주소와 같은 우선순위) 기본값은 빈 값입니다. `BuildConfig.GITHUB_CLIENT_ID` · `GITHUB_APP_CLIENT_ID` · `GITHUB_APP_NAME`으로 들어가고 모양이 틀리면 빌드가 실패합니다(Client ID는 영문 · 숫자 · 점 · 밑줄 · 하이픈, 이름은 영문 · 숫자 · 하이픈). 비어 있으면 해당 진입을 숨깁니다: GitHub가 연결돼 있지 않고 `DEARBY_GITHUB_CLIENT_ID`도 없으면 저장소 추가는 `직접 입력`만 보입니다(구분 단추도 없음). 연결돼 있으면 공개 목록은 설정 없이 나오고, `DEARBY_GITHUB_APP_CLIENT_ID`가 없으면 비공개 · 조직 버튼만 숨깁니다. 연결 · 가져오기를 서버가 꺼 두었다고 답하면(503 `PROVIDER_DISABLED`) 앱이 떠 있는 동안 그 버튼을 숨깁니다(공개 목록을 꺼 두었다고 답하면 목록 자리에 안내 글과 다시 시도가 나옵니다). 설정 값이 비어도 앱은 빌드되고 직접 입력은 됩니다.
- 리디렉션 `dearby://social-links/github`는 iOS와 같은 글자이고 서버 문서의 앱 예시값입니다. 아래 네 곳이 글자 그대로 같아야 하고 하나라도 다르면 서버가 400으로 거절합니다. GitHub가 앱 scheme 콜백 주소를 등록받는지는 서버 문서도 확인 전이라 실제 인가로 확인해야 하며, 이 앱은 실제 GitHub로 확인하지 못했습니다.

| 위치 | 값 |
| --- | --- |
| GitHub OAuth 앱의 Authorization callback URL | `dearby://social-links/github` |
| GitHub App의 Callback URL | `dearby://social-links/github` |
| 서버 `GITHUB_REDIRECT_URIS` · `GITHUB_APP_REDIRECT_URIS` | `dearby://social-links/github` |
| 앱 (`GitHubAuthorization.REDIRECT_URI`) | `dearby://social-links/github` |

- 콜백(`GitHubController`, 앱 범위 객체): 떠나기 전 verifier · state · userId · 목적을 `SecureStore`의 `pendingGitHub`에 둡니다(로그인의 `pendingSignIn`과 다른 키). 돌아오면 `MainActivity`가 화면을 그리기 전에 바로 넘기고, **intent 주소를 늘 비우며 링크 대기열(`pendingLink`)에는 담지 않습니다**. `DeepLink.GitHub`의 `GitHubCallback`은 `toString`에 code를 싣지 않습니다. 대기 중인 인가가 있고 state가 같고(상수 시간 비교) 나간 때와 같은 계정일 때만 받으며, 콜백 하나에 한 번 서버를 부르기 전에 꺼내 지웁니다. 모르는 쿼리(GitHub App 설치 뒤 콜백의 `installation_id` · `setup_action` 포함)나 모양이 틀린 쿼리, 대기 중인 인가가 없는 콜백은 무시합니다. `error=access_denied`는 취소로 보고 조용히 버튼을 풀며 다른 `error`는 "GitHub 확인을 받지 못했어요"입니다. 브라우저를 닫고 돌아오면(`onResume`) 버튼을 풉니다. 로그아웃하면 가져온 목록과 대기 인가를 비웁니다.
- 연결(`POST /v1/social-links/github`)의 401은 인가 code를 서버가 받지 않았다는 뜻입니다(profile.md). 가져오기는 같은 상황이 400 `GITHUB_CODE_INVALID`입니다. 그래서 연결의 401은 "GitHub 연결을 확인하지 못했어요. 처음부터 다시 연결해 주세요"로, 다른 곳의 401은 "로그인이 만료됐어요"로 보입니다. 세션의 401 refresh가 같은 요청을 한 번 다시 보내는데, access token이 1분이라 브라우저에 오래 있다 온 첫 401은 진짜 만료이고 서버가 GitHub를 부르기 전에 거절하므로 code는 아직 쓰이지 않습니다.
- 앱이 하지 않는 것: 웹의 "GitHub App 설치 직후 GitHub가 돌려준 code를 PKCE 없이 바로 서버에 보내기"(서버 `codeVerifier` 선택 칸). 설치를 마친 뒤 어디로 돌아오는지는 GitHub App 설정의 첫 번째 Callback URL이 정하고(앱이 정할 수 없음), 설치 주소에 실은 `state`가 설치 뒤 콜백에 그대로 오는지도 서버 문서에 미확인으로 남아 있어서입니다. 첫 Callback URL이 `dearby://social-links/github`이면 설치를 마친 브라우저가 앱을 띄우는데, 그 콜백은 위 규칙대로 무시되어 앱은 시트로 돌아올 뿐 아무것도 가져오지 않습니다(사용자가 `다시 가져오기`를 눌러 PKCE 인가를 거칩니다). 웹 콜백이 첫 번째 주소면 설치 뒤에는 브라우저의 웹 페이지에 남고 앱으로는 손으로 돌아옵니다. 이 두 경우의 안내 화면은 만들지 않았습니다.
- 인증 브라우저는 Custom Tab이라 GitHub에 이미 로그인돼 있으면 화면 없이 바로 돌아올 수 있습니다(가져오기). 연결은 `prompt=select_account`로 계정을 고르게 합니다.
- 인가 주소에는 서버 문서(profile.md 흐름 2번)대로 `response_type`을 넣지 않았습니다(iOS는 넣음. GitHub는 `code` 흐름이 기본이라 보지만 확인 전).

### 만들지 않은 것

App Store Connect · Play Console에서 앱 불러오기(웹 전용), 작업 기간 제안(웹은 가져온 저장소의 만든 날 · App Store 첫 출시일로 제안하지만 시안에 없음), 아이콘 직접 올리기, 프로젝트 순서 바꾸기(서버 API 없음), 다른 사람 프로필에 프로젝트 보이기(서버가 명함 도메인 뒤로 미룸), GitHub 연결 끊기, 줄을 밀어 지우기(시트의 닫기 단추로 뺍니다. 되돌리기 알림 없이 지워지고 TalkBack으로 찾기 어렵습니다).

## 홈과 활동 상세

홈 탭은 로그인 없이 공개 활동 목록 둘을 보입니다(서버 activity.md "GET /v1/activities"). 요청에는 Bearer를 붙이지 않습니다(`authenticated = false`: 서버는 만료된 Bearer가 있으면 조회도 401로 막습니다).

- 묶음: "지원할 수 있는 활동"(`recruitmentStatus=OPEN`, 마감순, 보조 줄 "마감이 가까운 순")과 "모집 예정인 활동"(`UPCOMING`, 시작순, "시작이 가까운 순"). 두 요청은 병렬이고 쪽은 0부터 20개씩입니다. 서버 순서를 그대로 두고 날짜 소제목(열린 활동은 마감 날짜, 모집 예정은 시작 날짜, 서울 날짜)으로 앱이 묶습니다. 모집 예정에서 이미 지원할 수 있는 활동은 뺍니다(두 목록을 따로 받는 사이 시작 분이 지나면 양쪽에 들 수 있습니다). 한쪽이 비면 그 묶음을 그리지 않고, 둘 다 비면 글 하나, 한쪽만 실패하면 그 묶음 자리에 다시 시도, 둘 다 실패하면 전체 오류입니다.
- 스토어(`entities/activity/ActivityFeedStore`, `AppGraph`에 열린 활동 · 모집 예정 하나씩): 새로 고침 세대 번호(새 새로 고침이 시작되면 늦게 오는 옛 답과 이어 받기를 버립니다), 보이던 목록은 새로 고침이 실패해도 유지, id 중복 거르기(쪽을 넘기는 사이 분이 바뀌면 활동이 다른 묶음으로 옮겨 겹칠 수 있다는 서버 문서), 더 있는지는 `totalCount`가 아니라 받은 쪽이 꽉 찼는지로 정함, 새 행 없이 쪽을 넘기면 최대 3쪽 자동 이어 받기, 이어 받기 실패는 자동 재시도 없이 줄을 눌러 다시, 5분이 지나면 화면이 다시 나타날 때 새로 받음. 요청은 스토어의 `CoroutineScope`에서 돌아 화면이 떠나거나 당겨서 새로 고치던 코루틴이 취소돼도 끝까지 가고 반영됩니다. 로그인과 관계없는 공개 데이터라 로그아웃해도 비우지 않습니다.
- 행(`widgets/activitylist/ActivityRow`): 종류 라벨 + 64dp 로고(Coil, `https`만, 없거나 실패하면 브랜드 색 바탕의 조직 첫 글자) → 조직 · 프로그램 → 활동 이름 → 모집 줄(`17:00 마감`, 시각 없는 마감은 23:59, 시각 없는 시작은 00:00) → 장소 줄 → 구분 줄. 장소를 덮어쓰는 구분 항목이 있으면 장소 줄은 `캠퍼스별로 달라요`(묶음이 여럿이면 `캠퍼스·트랙별로 달라요`)입니다. 줄 전체가 버튼이고 TalkBack은 제목 → 모집 → 장소 → 구분 → 조직 → 종류 순으로 한 덩어리를 읽습니다.
- 당겨서 새로 고침은 Material 3 `PullToRefreshBox`입니다. 보이던 목록이 있었는데 실패하면 Snackbar로 알립니다.
- 활동 상세(`GET /v1/activities/{id}`): 머리(커버 · 종류 · 조직 · 이름 · 남은 시간 캡슐 · 모집 상태 · 모집 · 활동 · 장소) → 일정 → 자격 → 장소 → 주최 → 구분 → 참여비 · 혜택 → 고정 버튼(모집 중이면 `신청하러 가기`, 신청 링크가 없으면 공식 안내, 아니면 `공식 안내 보기`). 서버에 칸이 없는 소개 글은 그리지 않습니다. 목록에서 열었으면 홈 스토어의 요약으로 머리를 먼저 그리고 응답이 오면 채웁니다. 없는 활동(404)과 id 모양이 틀린 주소(UUID가 아니면 요청도 보내지 않음)는 `찾을 수 없는 활동이에요` 하나입니다.
- 구분(캠퍼스 · 트랙)은 서버 "표시 규칙"대로 이름만 나열하고, 항목이 덮어쓰는 칸(장소 · 자격 · 참여비 · 혜택 · 활동 기간 · 대신당하는 기본 일정)은 값 대신 `〈묶음〉을 선택하면 볼 수 있어요`를 보입니다(`ActivityChoices`, iOS · 웹과 같은 판정과 문구). 누를 수 있는 것은 아니라서 링크처럼 꾸미지 않았습니다. 고르기 · 해석 · 캘린더 · 지도는 다음 이슈입니다.
- 남은 시간 캡슐: 기준 분은 열린 활동이 마감(시각이 없으면 23:59), 모집 예정이 시작(00:00)입니다. 24시간 이하는 `4시간 19분 후`, 넘으면 서울 달력의 일수 차 `D-6`, 같은 분은 `곧 마감`입니다(서버가 마감 분을 포함해 모집 중으로 보므로). 화면 시계는 30초마다 갱신하고 TalkBack은 `마감까지 6일`로 읽습니다.
- 서울 날짜: 서버의 날짜 · 시각은 서울의 달력 날짜와 벽시계 시각이라 `SeoulDate`가 기기 시간대와 상관없이 서울로 셉니다. 모양이 틀린 날짜(`2026-02-30`, 네 자리가 아닌 연도, `24:00`)는 읽지 않고 실패로 봅니다.
- 목록 → 상세 전환은 공유 요소 전환입니다(`SharedTransitionLayout`을 이동 그래프에 두고 행의 썸네일이 커버로, 제목이 제목으로 이어집니다. 길이 300ms). 실기기가 없어 화면 확인은 하지 못했습니다.
- **선발 과정 · 일정 카드**(서버 타임라인 `GET /v1/activities/{id}/timeline?trackIds=`, 웹 docs/flows/activity.md · iOS와 같은 구성과 문구): 지금의 "일정" 묶음 자리에 고른 트랙 줄(일정이 갈리는 활동에서 고른 것이 있을 때, `내 트랙` · `바꾸기 ›`) → 선발 과정 → 일정을 놓습니다. 선발 과정은 방문자 · 다른 트랙을 둘러보는 지원자에게 날짜 목록(모집 → 단계마다 진행 일시 · 발표, 남은 날 배지), 지원자에게는 접힌 모습(가로 진행 막대: 지난 단계 청록 · 지금 단계 민트에 청록 빗금과 굵은 이름 · 남은 단계 선 색 · 탈락 빨강과 줄 그음, 상태 한 줄, 다음 날짜와 `D-3`)이고 `날짜 보기`로 펼칩니다. 확정된 참가자에게는 없습니다. 일정 카드는 `활동` 아래 개강 → 활동 일정(반복은 `매주 월·화·수 10:00 ~ 18:00`, 하나뿐이면 `정규 일정`) → 수료, 선발 중이면 "합격하면 일정이 내 캘린더에 자동으로 들어가요", 온라인 링크 줄. 트랙을 골라야 날짜가 보이면(`datesHidden`) 단계 이름만과 "트랙을 고르면 일정을 볼 수 있어요" · `트랙 고르기`(시트: 구분마다 라디오 묶음, 모두 골라야 `일정 보기`). 고른 트랙은 SharedPreferences `timeline_tracks`에 활동 id 열쇠로 기억합니다(`RememberedTracks`). 받는 트랙: 이 화면에서 고른 것 → 로그인했으면 내 기록의 구분(쿼리 없이), 담지 않은 활동이면 기억한 트랙으로 다시 → 로그아웃이면 기억한 트랙. 받지 못하면(404 · 네트워크) 지금의 일정 묶음으로 되돌아갑니다. 머리의 구분 메뉴(장소 · 자격 등 해석)와는 따로입니다(웹 · iOS와 같음).
- **선발 결과 본인 기록**(`StageRecordCard`, 계약 02 "본인 기록", participation.md "단계 기록", iOS와 같은 문구): 지원함에 담은 외부(수집한) 활동(`joinMode` `EXTERNAL`, 앱 참여 신청이 아님)이면 일정 카드 아래 "선발 결과" 카드에 합격 · 불합격 선택지가 있는 선발 일정마다 `합격` · `불합격` 단추를 둡니다(선택지는 종류 `PASSED` · `FAILED`로 찾는다). 누르면 `PUT /v1/stage-records/{scheduleId}`, 고른 단추를 다시 누르면 `DELETE`로 대기로 되돌립니다. 남긴 단계에는 `본인이 기록함` 배지(다른 선택지면 `예비 합격 · 본인이 기록함`), 아래에 "본인이 남기는 기록이에요. Dearby가 확인하지 않고, 언제든 고치거나 지울 수 있어요." 서버가 돌려준 내 활동으로 상태를 바꾸고 타임라인을 다시 받습니다. 실패 문구는 연결 · `NOT_APPLIED` · `STAGE_NOT_IN_MY_SCHEDULES` · 404 · 그 밖으로 나눕니다.
- **수료**(participation.md "수료", iOS와 같은 문구): 내 활동 응답의 `completion`이 있으면 홈 · 참여 이력 · 내 프로필의 활동 행에 `수료 11월 17일 (화)` 줄(본인 기록 `SELF`면 ` · 본인이 기록함`), 활동 상세의 선발 결과 다음에 `수료` 카드(날짜 · `본인이 기록함` 또는 `주최 측이 표시함`). 수집한 활동(`EXTERNAL`)을 지원함에 담은 참가자(`selectionStatus: DONE`)이고 이벤트(`program.mode == EVENT`)가 아니면 `수료로 기록`(`PUT /v1/my-activities/{id}/completion`)과 `수료 기록 지우기`(`DELETE`). 실패 문구는 `NOT_PARTICIPANT` · `NOT_PROGRAM` · `APP_JOIN_ACTIVITY`로 나눈다. 선발 결과 알림(`SELECTION_RESULT`)은 기본 규칙대로 활동 상세를 연다(채널은 `그 밖의 알림`).
- **챕터와 과제**(서버 assignment.md, 계약 02 "챕터와 과제", 시안 Curriculum · Assignment, iOS와 같은 구성 · 문구, 호스트 편집은 앱에 없음): 활동 상세의 일정 다음 `일정과 과제` 카드. 맨 위 `지금 할 일`(지금 챕터의 과제 몇 개 중 몇 개를 냈는지와 가장 가까운 마감의 남은 날) → 챕터마다 펼치는 줄(지금 챕터만 처음에 펼침, `지금` 배지, 지난 챕터는 `과제 n개 냈어요`) → 펼치면 속한 일정(지났으면 `끝났어요`)과 마감이 같은 과제 덩어리(`과제 n개 마감`, 마감 · 몇 개 냈는지 · `D-n`) 아래 과제 줄(상태 `아직 안 냄` · `냈어요` · `늦게 냈어요` · `내지 않았어요`). 챕터에 들지 않은 과제는 `그 밖의 과제`. 챕터는 누구나(`GET …/chapters`), 과제는 확정된 참가자만(`GET …/assignments`, 409면 챕터만). 과제 시트: 마감 · 기간 · 할 일 · 내는 방법 · 내가 낸 것 → 링크 3개(https) + 메모 500자로 `내기` · `다시 내기`(`PUT /v1/assignment-submissions/{id}`), `낸 것 거두기`(확인 뒤 `DELETE`). 낼 수 없으면 "아직 낼 수 있는 때가 아니에요" · "마감이 지나 낼 수 없어요". 과제 알림(`ASSIGNMENT_POSTED` · `ASSIGNMENT_DUE`)을 누르면 활동 상세를 열고 `data.assignmentId`의 과제 시트를 띄운다(`ActivityDetailRoute.assignmentId`). 가짜 데이터는 `--es notify assignment`.
- **관련 활동**(서버 activity.md "관련 활동", 계약 02 "관련 활동"): 활동 응답의 `related`(이 활동이 고른 회차, 또는 시리즈와 그 지금 회차 — 위에 `PM 부트캠프 시리즈`, 회차가 없으면 "아직 열린 회차가 없어요")와 `GET /v1/activities/{id}/related-activities`(이 활동 · 이 시리즈를 고른 활동들)를 `관련 활동` 카드에 활동 행으로 둡니다. 고른 활동이 다른 호스트면(`sameHost: false`) `회원이 연 활동`과 "이 활동의 호스트가 운영하지 않아요". 줄을 누르면 그 활동, 회차가 없는 시리즈는 시리즈 화면.
- **내 캘린더와 겹치는지 보기**(계약 02 "내 캘린더와 겹치는지 보기", `features/calendaroverlap` · `entities/calendar/CalendarOverlap`): 활동 상세의 행동 타일 줄(`캘린더 구독` · `파일로 받기`) 바로 아래와 활동의 시간표 화면 위쪽에 `내 캘린더와 겹치는지 보기` 단추가 있습니다(지원 전에도 됨, 웹에는 없음). 누를 때 처음으로 `READ_CALENDAR`를 묻고(그 전에는 묻지 않음), 거절하면(다시 묻지 않음 포함) 시트가 설정 › 앱 › Dearby › 권한 › 캘린더에서 켜는 방법과 `앱 정보 설정 열기`를 보입니다. 허용하면 바텀시트에 `일정 120개 중 3개가 겹쳐요`와 겹치는 날짜별로 겹친 활동 일정 · 겹친 내 일정(제목 · 서울 시각), 없으면 `겹치는 일정이 없어요`를 보입니다. 비교할 회차가 없으면 권한을 묻지 않고 `비교할 일정이 없어요`, 트랙을 고르기 전이라 날짜가 없으면 `트랙을 먼저 골라 주세요`(활동 상세에서는 `트랙 고르기`)를 보입니다. 비교는 기기 안에서만 하고 서버로 보내거나 저장하지 않으며, 겹쳐도 지원 · 담기를 막지 않습니다.
  - 비교할 일정: 일정 카드가 쓰는 타임라인의 일정(공통 일정과 고른 트랙의 일정, 시간표 항목은 비교하지 않음)을 `ScheduleOccurrences`로 펼친 회차. 이벤트(`program.mode == "EVENT"`)는 일정 전체(일정이 없으면 활동 기간), 프로그램은 아직 지나지 않은 회차(끝이 지금 뒤)만. 취소한 회차와 쉬는 날은 빼고, 끝이 없는 반복은 오늘부터 1년까지, 횟수로만 끝나는 반복은 10년까지 펼칩니다. 구간(서울): 시작 · 끝 시각이 모두 있으면 `[시작, 끝)`, 끝이 있는데 한쪽 시각이 없으면 종일 `[시작 날 0시, 끝 날 다음 날 0시)`, 끝이 없으면 시각이 있을 때 `[t, t)`, 없으면 그날 하루, 끝이 시작보다 앞서면 시작과 같게 봅니다.
  - 겹침: 두 구간 `[s1, e1)` · `[s2, e2)`가 `s1 < e2 && s2 < e1`이면 겹칩니다(끝과 시작이 같으면 겹치지 않음, iOS와 같음).
  - 기기 일정: `CalendarContract.Instances`로 반복 일정을 펼쳐 읽고 종일(`ALL_DAY`) · 거절(`SELF_ATTENDEE_STATUS` = declined) · 한가함(`AVAILABILITY` = free) · 취소된 항목은 세지 않습니다. Dearby에서 내보낸 같은 활동의 항목도 뺍니다: 서버 ics의 `UID`(`schedule-{일정 id}@…` · `activity-{활동 id}@…` · `recruitment-end-{활동 id}@…` · `assignment-due-{활동 id}-…`)가 `Events.UID_2445`로, 설명의 `활동 페이지: …/activities/{활동 id}`가 `Events.DESCRIPTION`으로 읽히므로 활동 id나 이 활동의 일정(선발 일정 포함) id를 담은 UID, 또는 `/activities/{활동 id}`(뒤에 id가 더 이어지지 않음)가 있는 설명이면 같은 활동의 항목입니다(`CalendarOverlap.isFromActivity`). 시간이 겹친 것만 이벤트 표를 읽어 가립니다.
- **캘린더 구독 · 파일로 받기**(계약 02 "캘린더로 내보내기", 서버 calendar-feed.md "파일로 받기", 웹 docs/flows/activity.md "행동 타일"): 머리 아래 행동 타일 줄을 웹과 같은 차례로 둡니다: `내 활동에 추가` → `열리면 알림`(모집 예정만) → `캘린더 구독` → `파일로 받기`, 두 칸씩 놓고 남는 하나는 다음 줄을 채웁니다(`SaveActions`의 `trailing` 목록). `캘린더 구독`은 설정 › 캘린더 구독으로(로그아웃이면 로그인 뒤). `파일로 받기`는 `GET /v1/activities/{id}/calendar.ics?trackIds=`(Accept `text/calendar`, 확정되지 않은 방문자는 일정 카드에서 고른 트랙)를 받아 `cache/calendar/<활동 이름>.ics`에 두고 FileProvider(`${applicationId}.files`, `res/xml/file_paths.xml`) 주소로 캘린더 앱을 엽니다(`ACTION_VIEW` `text/calendar`, 열 앱이 없으면 공유 시트, `features/calendarfile`). 409 `NOT_CONFIRMED`(승인이 필요한 활동을 확정 전에)는 "참가가 확정되면 받을 수 있어요", 그 밖의 실패는 "캘린더 파일을 받지 못했어요. 잠시 뒤 다시 시도해 주세요". 가짜 데이터에서 모집 예정(`aaaa…`)은 409, 그 밖은 고정 ics입니다.
- **참가자 목록에서 공유**(서버 contact-share.md, 계약 02 "참가자 목록에서 공유", `views/participants`): 호스트가 연락처 공유를 켠 활동이고 내가 확정된 참가자이며 목록이 닫히지 않았으면(`GET /v1/my-activities/{id}/contact-share`) 활동 상세에 `참가자` 줄. 목록 화면: 맨 위 `목록에 나 보이기` 스위치(켜기 전에 "이미 상대가 받아 간 명함은 거둘 수 있지만 사본이 남을 수 있어요"를 묻는다. 처음 들어와 꺼져 있으면 먼저 묻는다, `PUT` · `DELETE`). 나도 켜야 목록(`GET /v1/activities/{id}/contact-list`)이 보인다. 줄은 사진 · 닉네임 · @핸들(본인 기록이면 `본인이 기록함`), 이미 받은 사람은 누르면 받은 명함, 아니면 프로필. `명함 주기`는 받은 명함 상세와 같은 명함 고르기 시트(`CardPickerSheet`, 먼저 골라 둘 명함 `GET /v1/cards/suggested?activityId=`가 골라져 있음) → `POST /v1/activities/{id}/card-gifts {handle, cardId}`. 건넸으면 `명함 줌`과 메뉴(바꾸기 · 거두기 `DELETE /v1/given-cards/{id}`). 명함이 없으면 명함 만들기로 간다. 줄에는 서버가 함께 주는 공개 프로필 요약(직업 한 줄, 없으면 소개 첫 줄)과 내가 건넨 명함의 이름(`givenCardName`, "업무용 명함을 줬어요")을 보입니다(서버 #265, 줄마다 프로필을 따로 부르지 않음). "처음 들어가면 묻기"는 서버의 `asked`로 정합니다(`enabled && participant && !closed && !shown && !asked`, "나중에"로 닫으면 `PATCH …/contact-share {asked: true}`).
- **앱 참여 신청**(서버 participation.md "앱 참여 신청" · "지원서 질문과 답변", activity.md "트랙 설정", 계약 02 "참가자의 트랙을 정하는 방식" · "신청의 상태", 웹 docs/flows/hosting.md "회차 상세와 참여" · "지원서 질문"과 같은 문구): 앱에서 신청받는 활동(`joinMode` `INSTANT` · `APPROVAL`)은 떠 있는 `신청하러 가기` 대신 참여 막대(`JoinBar`)입니다. 신청 전: 모집 중이면 `참여하기`(바로 참여) · `참여 신청`(개설자 승인, 로그인부터), 아니면 누를 수 없는 `모집 예정` · `모집 마감`. 신청 뒤: `승인 대기 중` · `참여 확정` · `참여하지 못했어요`와 고른 트랙, `신청 취소` · `참여 취소`(확인 뒤 `DELETE /v1/my-activities/{id}`, 낸 답도 지워짐) · `다시 신청`(거절됐고 모집 중인 개설자 승인 활동), 아래 줄에 `지원서`(질문이 있을 때, `GET /v1/my-applications/{id}`, 대기 중이고 모집 중이면 `답 고치기`) · `트랙 바꾸기`(모집 중이고 "지원할 때 고름" 구분이 있을 때). 신청 시트(`ApplicationSheet`): "지원할 때 고름" 구분마다 트랙 라디오(`정원 30명`, 서버의 `full`이거나 409 `TRACK_FULL`로 찬 것을 안 트랙은 "정원이 찼어요"로 막힘) → 지원서 질문(짧은 답 · 긴 답 · 하나 고르기 · 여러 개 고르기 · 링크, 필수 · 설명) → `POST /v1/activities/{id}/applications {trackIds, answers}`. 칸 아래 "꼭 답해 주세요" · "https로 시작하는 주소를 넣어 주세요", 409 `FULL` · `TRACK_FULL`(트랙 이름) · `RECRUITMENT_NOT_OPEN`(활동을 다시 받음) · `APPLICATION_REJECTED` · `APPLICATION_DECIDED` · `TRACK_CHANGE_CLOSED` · `TEAM_APPLICATION` · `TEAM_ONLY` · `IN_TEAM` · 400 `ANSWER_REQUIRED`는 문장으로. 앱 참여 신청의 트랙은 머리의 구분 메뉴로 저장하지 않고(신청 시트만), 확정된 참가자에게 "다른 트랙의 일정 가리기"가 켜진 구분은 머리의 구분 메뉴에서 내 트랙 밖을 고를 수 없습니다(서버도 다른 트랙을 주지 않음). 팀으로 지원하기는 이 시트에 이어 붙입니다. 가짜 데이터: `https://dearby.wid.io.kr/activities/eeee0000-0000-4000-8000-000000000001`(부산을 고르면 409 `TRACK_FULL`, 웹 과정은 `full`). 이 활동을 관리하는 사람(`GET /v1/activities/{id}/my-permissions`에 `activity.edit`, 웹 · iOS와 같은 판정, 로그인했을 때만 묻고 못 받으면 관리자가 아닌 것으로)에게는 참여 막대 대신 `내가 관리하는 활동이에요. 신청자 관리는 웹에서 해요` 한 줄입니다(가짜 데이터 `--es scenario host`). **개설자가 자기 활동에 신청한 경우**(참여 막대가 호스트 안내 한 줄뿐이라 취소할 곳이 없던 틈, 웹 #292와 같게): 신청으로 담긴 기록이라 잠겨 있던 `지원했어요` 타일이 눌리고, 메뉴에 신청 상태(`승인 대기 중` · `참여 확정` · 거절됐으면 `참여하지 못했어요`)와 빨간 `신청 취소`(참여 확정이면 `참여 취소`, 확인 대화상자 `신청을 취소할까요?` 뒤 `DELETE /v1/my-activities/{id}`)만 둡니다(`SaveActions`의 `onCancelApplication`). 가짜 데이터는 `--es scenario hostapplied`.
- **팀**(서버 team.md #274~#277, 계약 02 "## 팀", iOS `TeamSection` · `TeamView`와 같은 구성 · 문구, 호스트 화면은 웹): 팀을 받거나(`applyMode` `TEAM` · `EITHER`) 활동 안 팀 꾸리기를 켰거나 내가 팀에 들었거나 초대를 받았으면 상세에 `팀` 카드(`features/team/TeamSection`). 지원 방식 줄(`팀으로 지원할 수 있어요 · 2~4명` · `팀으로만 지원해요` · `활동 안에서 팀을 꾸려요 · 11월 30일 (월)까지`) → 받은 초대 · 내 팀에 온 합류 요청(`답하기` → 수락 · 거절과 답 300자, 메시지가 있으면 `메시지 신고하기` → 프로필 신고와 같은 신고 시트로 `POST /v1/reports/team-invitations {invitationId, reason, detail?}`, 되면 아직 차단하지 않은 보낸 사람이면 차단도 묻는다. 409 `REPORT_ALREADY_PENDING` "이미 신고한 메시지예요…", 404 "초대를 찾을 수 없어요…") → 내 팀 줄(누르면 팀 화면) 또는 `팀 만들기`(이름 30자 · 소개 300자) · `팀 찾기` → `초대 받지 않기`. 팀 화면(`views/team/TeamScreen`, `TeamRoute`): 이름 · 소개 · 상태 · 꾸린 쪽 → 팀원(누르면 받은 명함(`receivedCardId`), 없으면 공개 프로필, 팀장의 ⋯ `팀장 넘기기` · `내보내기`. 지원 전 팀은 나를 뺀 팀원 줄 아래에 그 팀원의 연락처(`contacts`, 공개 연락처와 내게 건넨 명함의 연락처, 서버 #279: 로고 아이콘 줄과 이메일 · 전화 줄)와, 아직 명함을 건네지 않았으면 "아직 ○○님의 명함을 받지 않았어요…" · `명함 주고받기`(QR 탭). 활동 안 · 호스트 팀은 연락처 안내 아래 `명함 주고받기`) → 기다리는 초대(`거두기`) → `팀원 초대하기`(지원 전 팀은 받은 명함의 사람이나 핸들, 활동 안 팀은 팀이 없는 참가자) · `이름 · 소개 고치기` · `팀으로 지원`(인원이 맞을 때, 신청 시트를 팀으로) · `팀 지원 취소` · `팀에서 나가기`(팀장은 넘길 팀원을 골라 나가고 혼자면 `팀 해체`). 팀 찾기(`TeamFindScreen`): 팀이 없는 참가자(팀장이면 `초대`)와 팀(`합류 요청`). 참여 막대: 팀으로만 받는데 팀이 없으면 `팀 만들기`, 팀장이면 `팀으로 지원`, 지원 전 팀의 팀원이면 누를 수 없는 `팀장이 지원해요`. 개인 또는 팀을 받는 활동에서 팀장이면 신청 시트에 `지원 방식`(`혼자 지원` · `○○ 팀으로 지원`). 팀으로 낸 신청(`teamId`)의 트랙 · 답은 팀장만 바꾼다. 실패 문장은 `teamFailureText`(웹 messages.ts · iOS와 같은 글). 앱 범위 `TeamStore`(활동 id 열쇠, 로그아웃하면 비움). 알림 `TEAM_*`은 기본 규칙대로 활동 상세를 열고 초대는 그 상세의 `팀` 카드에 보인다. 수집한 활동의 팀(서버 #283, `selfRecorded`): 바깥에서 지원하는 활동(`joinMode` `EXTERNAL`)은 팀 설정 없이 `팀` 카드("바깥 사이트에서 지원하는 활동이에요…")와 `팀 만들기`(모집 마감 전). 팀 화면은 상태 대신 `수집한 활동의 팀` 배지와 안내, 팀으로 지원하기 대신 팀장의 `팀 기록 남기기` 시트(`features/team/TeamRecordSheet`, 팀장 자신의 내 활동을 받아 연다): `팀 모두 지원함으로 담기`(`PUT /v1/teams/{id}/record {trackIds}`, 팀장의 구분) → 결과를 묻는 선발 단계마다 `합격` · `불합격`(`PUT …/stage-records {scheduleId, statusOptionId}`, 고른 것을 다시 누르면 `DELETE …/stage-records?scheduleId=`). 결과는 시트 안 한 줄("팀원 n명의 …"), `skippedUserIds`가 있으면 "○○님은 건너뛰었어요" 대화상자(내 활동에서 뺐거나 · 지원함이 아니거나 · 그 단계가 구분에 없는 팀원). 오류 `NOT_APPLIED` · `STAGE_NOT_IN_MY_SCHEDULES` · `APP_JOIN_ACTIVITY` · `NOT_APP_JOIN`은 `teamFailureText`. 활동 상세의 내 기록은 화면에 돌아오면 다시 받는다. 가짜 데이터: 부트캠프 3기(eeee…)에 베타 팀 초대, `팀 만들기` → 알파 팀, `--es scenario formation`이면 활동 안 팀 꾸리기 기간의 확정된 참가자, `--es scenario collected`면 테크 컨퍼런스(86d0…, 바깥 신청)에 내가 팀장인 수집한 활동의 팀(단계 결과는 이서준을 건너뛴다).
- **장소 지도**(계약 02 "장소와 온라인", 웹 `PlaceMapCard`와 같은 자리): 좌표(`lat` · `lng`)가 있는 장소는 활동 상세의 `장소` 카드와 시간표 항목 시트에 핀 하나 지도(`shared/ui/PlaceMap.kt`의 `PlaceMapBlock`)와 `지도 앱에서 열기`를 보입니다. 좌표가 없으면 지도 없이 주소 글만입니다. 지도는 Google Maps SDK(API 키 필요) 대신 키가 필요 없는 osmdroid 6.1.20(OSM 타일, AAR 약 0.8MB. MapLibre는 같은 일에 약 18MB)이고 사용자 에이전트는 `<패키지>/<버전>`, 타일 캐시는 앱 캐시 폴더(저장소 권한 없음), 출처 `© OpenStreetMap 기여자`를 오른쪽 아래에 늘 그립니다. 끌기 · 확대는 없고 지도나 단추를 누르면 `geo:위도,경도?q=위도,경도(이름)` Intent를 `Intent.createChooser`로 띄워 깔린 지도 앱 가운데 고릅니다(`shared/lib/MapApps.kt`, 매니페스트 `<queries>`에 geo 스킴). 받을 앱이 없으면 카카오맵 웹 주소를 엽니다. 지도 그림은 접근성에서 숨기고 `지도 앱에서 열기` 단추가 `○○ 지도 앱에서 열기`로 이름을 가집니다. 다크에서는 밝은 OSM 타일을 살짝 어둡게 합니다. 일정 상세 화면은 앱에 따로 없어 넣지 않았습니다.
- **일정마다 다른 장소**(계약 02 "장소와 온라인", `entities/activity/SchedulePlaces`): 회차 장소 = `회차 장소 ?: 일정 장소 ?: (접속 링크가 없을 때만) 활동 장소`(서버가 물려주지 않아 화면이 한다, 서버 `CalendarEntries.kt`와 같은 규칙). 실제 장소(온라인만인 일정 제외)가 이름 + 주소(공백 다듬어)로 둘 이상이면 "일정마다 장소가 다른 활동"이고, 그때만 일정 카드의 목록 줄 · 달력 날짜 목록 줄에 장소 이름(이름 → 짧은 꼴 → 주소, 한 줄 말줄임)을 보입니다(모두 같은 장소면 지금처럼). 줄(고친 회차 줄 포함)을 누르면 일정 상세 시트(`views/activity/SchedulePlaceSheets.kt`의 `ScheduleDetailSheet`: 제목 · 날짜 · 장소 · 지도 · `지도 앱에서 열기`, 온라인이면 `온라인`과 일정 카드가 이미 보여 주는 링크). 활동 상세의 `장소` 카드는 활동 장소 아래에 `일정마다 장소가 달라요`와 장소 목록(이름 · `일정 3개`, 일정 수 많은 순)을 보이고, 장소를 누르면 `PlaceDetailSheet`(장소 · 지도 · 그 장소에서 열리는 일정). 내 시간표의 칸은 서버가 채운 장소 이름 줄을 누르면 같은 일정 상세 시트가 열리고(칸 자체는 그 활동의 시간표로 가는 동작 그대로), 시간표 항목 줄의 장소는 이름 → 짧은 꼴 → 주소 순입니다. 달력의 주간 보기는 앱에 없습니다.
- 뒤 이슈가 쓸 것: `entities/activity`(응답 모델 · `ActivityApi.page(status, page, size, programId)` · 한 건)와 `entities/program`(`Program` · `ProgramApi.get`, 조직 요약 · 상위 조직 사슬 · 활동 개수 포함)에 응답 모델과 공개 조회가 있습니다.
- 만들지 않은 것: 내 활동 묶음과 행의 내 상태(서버 #104), 넓은 화면 두 칸, "발견에서 모두 보기", 소개 글(서버에 칸이 없음), 날짜 소제목 고정(sticky).

## 발견

발견 탭(`views/discover`)과 홈의 "지원할 수 있는 활동"은 서버의 발견 API([discover.md](https://github.com/fixabley/dearby-server/blob/main/docs/api/discover.md))를 씁니다. 규칙은 계약(dearby-contracts `product/02-states-policies.md` "발견" · "홈의 오늘과 내 활동")입니다. 아래 "홈과 활동 상세"의 목록 설명 가운데 공개 목록(`GET /v1/activities`) 두 개를 받던 부분은 이 절로 바뀌었습니다.

- **한 줄**: 시리즈(서버의 프로그램) 하나와 그 대표 회차입니다(`GET /v1/discover/activities`). 날짜 소제목이 없는 발견 · 검색 결과의 줄은 웹 `discoverRow`와 같은 규칙으로 남은 날을 씁니다(서울 시각 기준): 모집 중은 `모집 마감 D-8`(마감이 없으면 `모집 중`), 모집 예정은 `모집 시작 12월 1일 (화) D-15`(시작을 모르면 `모집 예정`), 24시간 이하로 남으면 `4시간 19분 후`. 홈 · 전체 목록 · 프로그램 화면은 웹 홈처럼 날짜 소제목 아래 줄에 시각만 씁니다(`모집 23:59 마감`).
- **홈**: "지원할 수 있는 활동"은 모집 중(`recruitmentStatus=OPEN`)의 처음 다섯 줄과 `모두 보기`(전체 목록 화면 `views/openactivities`, 같은 목록을 이어 받음)입니다. "모집 예정인 활동" 묶음은 발견의 "곧 모집해요"와 겹쳐 뺐습니다. 맞춤 대기열 카드(서버 대기열)는 로그아웃 상태이거나 오늘 · 지원 중 · 참가 중이 모두 비었을 때만 홈에 보입니다.
- **홈의 내 활동(NT7 시안 ①, 시안 23의 카드를 폐기)**: 위에서부터 빠른 단추 `오늘 시간표` 하나, Live 카드(아래 "홈의 오늘", Live가 켜진 활동만), `내 활동 ›`(참여 이력으로), 그 아래 지원할 수 있는 활동입니다. 내 활동은 활동마다 간결 행(`MyActivityRow`, 시안 `.row.cz`)이고 서버가 정한 상태 순 그대로입니다(지원 중 · 참가 중 소제목은 없다). Live 카드에 나온 활동도 내 활동 행에 그대로 남습니다(2026-11-23 사용자 결정). 행: 왼쪽 64 열(종류 → 64 썸네일 → 상태 → 오늘 일정이 있으면 LIVE 알약 토글 `DearbyLivePill` 56×28), 글 열(조직 줄 → 제목 17/600 → 달력 줄 `종료 D-123` → 과제 줄(참가 중이고 과제가 있으면 `과제 3주차 4개 중 1개를 냈어요`, 계약 02의 참가 중 줄) → 장소 줄 → 진행 막대 `ProgressTrackView`). 행 끝 chevron은 시안에 없어 두지 않습니다. 맞춤 대기열 카드는 `.qc`(135도 민트 그라데이션 + 그림자, 겹친 커버 셋)이며 오늘 · 내 활동이 모두 비었을 때만 홈에 나옵니다. 홈은 내 활동을 20건까지 받고(`MyActivityApi.PAGE_SIZE`) 참가 중 활동 여섯까지 과제를 따로 받습니다(`MyActivitiesStore.tasks`, 실패해도 과제 줄만 빠짐). 가짜 데이터: 선발 3단계 · 승인 대기 · 과제가 있는 활동 · 오늘 카드와 같은 활동(`--es scenario emptymine`이면 비어 있음).
- **일정 달력**(계약 02 "활동의 시간표"의 프로그램 달력, 2026-11-17 결정 "점 대신 구글 캘린더 월 보기처럼", `views/activity/ScheduleMonthCalendar`): 활동 상세의 일정 카드 제목 줄 오른쪽에 `달력` · `목록` 보기 전환 아이콘 단추(프로그램이고 날짜 있는 일정이 있을 때만, 달력이 기본, 목록은 지금의 타임라인 줄, 아래 "보기 전환")가 생겼습니다. 달력은 칸 구분선 격자(일요일 시작), 날짜 숫자는 칸 위(오늘은 청록 원, 고른 날은 민트 칸), 칸 안에 일정 막대(둥근 4dp · 높이 18dp · 제목 12sp 한 줄 말줄임)입니다. 색: 일정 청록 채움 + 흰 글자 · 바뀜 · 보강 호박 · 취소 빨강 + 취소선 · 과제 마감 짙은 색(본문색), 쉬는 날은 칸 바탕을 옅게. 여러 날 일정은 이어지는 막대(주를 넘으면 다음 주 줄에서 이어짐), 칸마다 막대 셋까지 두고 넘치면 `+n`, 칸이 좁아도 막대는 늘 보이고 제목만 말줄임입니다. 날짜를 누르면 아래에 그날의 목록(쉬는 날 · 일정 시각 · 제목 · 장소 · 취소 · 보강 · 바뀜 배지 · 과제 마감)이 나오고, 달은 ‹ ›로 넘깁니다(처음 달은 진행 중이면 이번 달, 시작 전이면 첫 날짜의 달, 끝났으면 마지막 달). 범례는 색 막대 견본입니다. 반복은 화면이 펼칩니다(`entities/activity/ScheduleOccurrences`, 웹 `occurrences.ts`와 같은 규칙: 시작 날짜가 첫 회차 · 일요일 주 · 없는 날 건너뜀 · `count`는 건너뛰기 전 · 쉬는 날에는 회차 없음). 재료는 타임라인 일정 · 쉬는 날(`GET …/holidays`) · 과제 마감(`GET …/assignments`). 주간 격자는 이 PR에 없습니다. 가짜 데이터: 알고리즘 스터디(`dddd…`)의 일정 달력에 취소 · 바뀜 · 보강 · 여러 날 · 넘침 회차가 있습니다.
- **내 활동 · 시간표(NT7 시안 ⑧ · ⑩ · ⑪ · ⑫)**: 참여 이력(`views/myactivity`)은 간결 행 + 고정 날짜 머리글 `2026년 11월 8일 (일) ⌄`(22/700, 누르면 Material 3 날짜 고르기)이고, 시간표 두 화면은 흰 면 + 그림자 카드(`DearbyCard` · 격자 칸 `dearbyShadow`)와 `DearbySegmented`입니다. 안쪽 화면의 앱 막대는 Android 보드(`㉗-gA`)대로 뒤로 가기 화살표 + 왼쪽 22/600 제목(`DearbyScreenTitle`)입니다. 시안의 `내 활동 | 팔로우` 전환 · 팔로우 카드 · 지도(⑩) · `캘린더 연동` 단추는 계약 "팔로우"가 목록을 설정 › 팔로우한 곳에 두고(팔로우 알림 단계 · 지역 · 분야 팔로우도 서버에 없음), 지도는 지오코딩이 막혀(서버 #235) 그리지 않았습니다. 시간표는 시안의 시트가 아니라 지금의 전체 화면(내 일정 · 전체, 격자 · 목록)을 유지합니다. 가짜 데이터: 참여 이력은 홈의 내 활동과 같은 목록입니다(`--es scenario emptymine`이면 비어 있음). 참여 이력 오른쪽 아래에 `캘린더 구독` 알약(청록 캡슐)이 떠 있고 누르면 설정 › 캘린더 구독 화면으로 갑니다(iOS와 같은 자리).
- **발견 탭**: 맨 위 한 줄 플로팅 앱 막대(시안 ⑬-A, `DiscoverSearchBar` + 설정 · 알림 유리 알약 `DearbyTopBarActions`)에 검색 칸이 남는 폭을 채우고, 검색을 시작하면 알약이 사라지며 칸이 한 줄 전체로 커지고 돋보기가 뒤로 가기 화살표가 됩니다(⑬-A2). 시안의 프로그램 | 이벤트 전환 · 필터 시트(⑭)는 계약 "발견"에 없고 서버 값도 없어 그리지 않았습니다. 위에서 아래로 검색 → 맞춤 대기열 카드(로그인한 회원만, 서버 대기열) → 분야로 찾기(`GET /v1/fields?recruiting=true`, 가로로 넘기는 칩 `DearbyChip`) → 곧 모집해요(`recruitmentStatus=UPCOMING`, 처음 다섯 줄과 `모두 보기`로 그 자리에서 펴기) → 조직(`GET /v1/discover/organizations`, 줄마다 `활동 n개`). 보여 줄 것이 없는 묶음은 그리지 않고, 하나도 없으면 "아직 모집 중이거나 모집 예정인 활동이 없어요" 한 줄입니다. 분야를 고르면 "곧 모집해요" 자리에 "{분야} 활동"(모집 중 먼저, 이어서 모집 예정, `?fieldId=`)이 오고 조직도 그 분야 것만 남습니다. 고른 칩을 다시 누르면 풉니다.
- **검색**: 입력이 0.3초 멈추면 활동(`GET /v1/activities?q=`) · 시리즈(`/v1/programs?q=`) · 조직(`/v1/organizations?q=`)을 함께 찾아 묶음 대신 보여 줍니다. 모집이 끝난 활동은 지난 활동의 상태 줄로 그립니다. 없으면 "‘검색어’에 맞는 활동이나 조직이 없어요"입니다.
- **열리면 알림**(`features/recruitmentalert`): "곧 모집해요"의 줄 아래에는 작은 단추로, 모집 예정인 활동의 상세에는 행동 줄의 타일로 있습니다(담기 타일 `내 활동에 추가` 뒤에 같은 부품 `DearbyTile`로 나란히, 폭을 똑같이 나눔). 걸지 않았으면 바탕색 면의 `열리면 알림`, 걸었으면 민트 면의 `알림 받는 중`이고(담은 상태의 타일과 같은 표현) 다시 누르면 풉니다(`PUT` · `DELETE /v1/recruitment-alerts/{id}`). 로그아웃 상태면 로그인 시트를 먼저 올리고 로그인하면 이어서 겁니다. 목록은 줄의 `recruitmentAlert`로, 상세는 `GET /v1/recruitment-alerts/{id}`로 처음 상태를 압니다.

## 푸시와 알림

서버의 [notification.md](https://github.com/fixabley/dearby-server/blob/main/docs/api/notification.md)를 따릅니다. 푸시는 FCM이고 서버는 Android에 **data 메시지만** 보내 앱이 시스템 알림을 그립니다.

- **빌드 연결**: `secrets/google-services.json`을 `app/`에 복사해 두면(`.gitignore`가 뺍니다) `app/build.gradle.kts`가 Google 서비스 플러그인(`com.google.gms.google-services`)을 붙이고, 없으면(CI · 새로 받은 저장소) 붙이지 않습니다. 그때 앱은 Firebase가 초기화되지 않아 토큰 올리기를 건너뜁니다(`PushRegistrar.available`). 의존성은 Firebase BOM + `firebase-messaging`입니다.
- **토큰**(`features/push/PushRegistrar`): 로그인해 있고 시스템 알림이 허용돼 있으면 `POST /v1/push-tokens {token, platform: "ANDROID"}`로 올리고 돌려받은 `id`만 저장합니다(토큰 값은 저장 · 로그 안 함). 올리는 때: 앱 시작 · 로그인 · FCM 새 토큰(`onNewToken`) · 권한이 바뀌고 앱으로 돌아왔을 때. 알림 권한이 꺼져 있으면 올려 둔 토큰을 지웁니다(`DELETE /v1/push-tokens/{id}`). 로그아웃(`AppGraph.signOut`) · 탈퇴(`AppGraph.deleteAccount`)는 세션이 끝나기 전에 먼저 지웁니다(3초 안에 안 끝나면 그냥 로그아웃). 서버 푸시가 꺼져 있으면(503 `PROVIDER_DISABLED`) 조용히 넘어갑니다.
- **권한**(Android 13+ `POST_NOTIFICATIONS`): 시작할 때 묻지 않고 알림이 필요한 동작 바로 뒤에 한 번 묻습니다: "열리면 알림"을 걸었을 때(`RecruitmentAlertController.alertSet` → `app/NotificationPermission`), 또는 알림 설정의 `알림 켜기`. 한 번 물은 뒤로는 시스템의 이 앱 알림 설정을 엽니다.
- **시스템 알림**(`app/DearbyMessagingService` → `features/push/PushNotifications`): `data.title` · `data.body`로 그립니다. 채널은 `모집 알림`(열리면 알림 · 새 모집 · 마감) · `명함` · `그 밖의 알림`(시험 알림 `TEST` 포함)입니다. 작은 아이콘은 앱 캐릭터를 단색으로 줄인 `ic_stat_dearby`입니다. 누르면 MainActivity가 data를 받아 `PATCH /v1/notifications/{notificationId} {read: true}` 뒤 열 곳으로 갑니다.
- **누르면 열 곳**(`entities/notification/notificationTarget`, 목록 줄과 시스템 알림이 같은 규칙): `CARD_EXCHANGED`는 `data.receivedCardId`가 있으면 받은 명함(연락처 탭 위, `GIVEN`과 옛 교환 알림은 늘 있음), `RECEIVED`인데 아직 받은 명함이 없으면 상대의 프로필(`data.handle`, iOS와 같음), 가입하지 않은 사람(`guest`)이나 핸들도 없으면 QR 탭. 그 밖(`RECRUITMENT_OPENED` · 모르는 종류)은 `activityId`의 활동 상세, 없으면 읽음만 합니다. id는 UUID 모양만 받습니다.
- **알림 목록**(`views/notifications`, 홈 머리 오른쪽 종 아이콘. 로그인했을 때만): 종에는 안 읽은 수 배지(Material `BadgedBox`, 100부터 `99+`, `GET /v1/notifications/me/unread-count`)가 붙고 홈에 올 때 · 푸시가 올 때 새로 받습니다. 목록은 `GET /v1/notifications/me` 20개씩(끝에서 이어 받기, id로 겹침 거르기), 보낸 날(서울)의 날짜 소제목 아래 줄마다 왼쪽 원형 그림(`iconUrl`, 없으면 `subject` 첫 글자) · `message`(앞의 `subject` 길이만큼 굵게) · 보낸 시각, 안 읽었으면 왼쪽 청록 점(화면 읽기는 "읽지 않음"을 먼저), 오른쪽 썸네일(있을 때만)입니다. 누른 줄만 읽음으로 하고(목록을 연다고 모두 읽지 않음) 앱 막대의 `모두 읽음`이 `PATCH /v1/notifications/me`입니다. 비면 "아직 알림이 없어요"(웹과 같음).
- **가짜 데이터**: `notifications.json` · `unread-count.json` · `notification-settings.json`(PATCH는 보낸 칸을 덮어 돌려줌) · `push-token.json`. 시스템 알림은 `adb -s <에뮬레이터> shell am start -n io.wid.dearby/.app.FakeModeActivity --es notify activity|card|qr|guest`로 서버 푸시와 같은 data의 알림을 띄웁니다.
- **선발 결과 묻기**(`STAGE_QUESTION`): 시스템 알림에 `통과` · `탈락` 행동을 붙입니다(`app/StageAnswerReceiver`, exported=false). 누르면 내 기록(`GET /v1/my-activities/{activityId}`)에서 `data.scheduleId` 일정의 같은 종류 선택지를 찾아 `PUT /v1/stage-records/{scheduleId}`로 남기고 읽음으로 한 뒤 알림을 걷습니다. 가짜 데이터는 `--es notify stage`. 앱 안에서는 홈 · 참여 이력의 `내 활동` 행 바로 아래(`MyActivityRow`의 `onAnswer`, 시안 ㉖-b · ㉖-e2)와 활동 상세의 일정 카드 위 첫 카드(`StageQuestionCard`, ㉖-b3)에 같은 질문이 있습니다: 선발 중이고 승인 대기가 아닌 활동의 지금 선발 단계가 발표 시각(날짜만 있으면 그날 18:00)을 지났고 내 결과가 없고 `PASSED` · `FAILED` 선택지가 모두 있을 때 `○○ 결과를 남겨 주세요` + `통과`(청록 채움) · `탈락`(흰 면) · `아직 몰라요`(글자, 이 화면을 보는 동안만 접음)입니다(`MyActivityLabels.stageQuestion`). 남기면 `PUT /v1/stage-records/{scheduleId}` 뒤 목록을 다시 받습니다. 시안의 "다음 단계 시작 때 앞 단계 묻기"(㉖-c)와 탈락 뒤 `되돌리기` 토스트는 서버 값 · 계약이 없어 그리지 않았습니다.
- 만들지 않은 것: 목록 줄 안의 통과 · 탈락 · 아직 몰라요 버튼(서버에 보내는 곳이 아직 없음, #112), 푸시의 그림, 시험 알림 단추.

## 지난 활동 추가

계약 05 "지난 활동 추가"(2026-11-17), 서버 participation.md "지난 활동 추가" · "등록 요청과 개인 기록", discover.md "검색"(`includeEnded=true`), card-exchange.md. Dearby를 쓰기 전에 참여한 활동도 활동 기록에 넣습니다. 새 자동 테스트는 만들지 않았습니다.

- **깨는 변경 대응**(서버 #294): 내 활동 · 프로필 활동 기록 · 명함 활동 기록에서 개인 기록은 `activityId` · `activity`가 null이고 `kind: PERSONAL` + `personal{id, name, organization, organizationName, kind, from, to, url, completed, requestStatus, reason}`로 옵니다. 내 활동 목록은 `kind`를 보고 갈라 읽습니다(`MyActivityItem`: 활동 `MyActivity` · 개인 기록 `PersonalActivity`, `MyActivityItemSerializer`가 `kind`로 고르고 모르는 값은 활동으로 읽음). 홈의 내 활동 묶음은 활동만 그리고(`MyActivityPage.activities`, 개인 기록은 뺌), 참여 이력 · 프로필 활동 탭은 개인 기록 행(`widgets/activitylist/PersonalActivityRow`)을 섞어 그립니다: 왼쪽 열은 종류 라벨 → 조직 첫 글자 타일 → 기간으로 정한 상태(`참여 중` · `대기 중` · `끝남`), 글 열은 조직 → 이름 → `기간`(`2024년 3월 ~ 4월`, 끝이 없으면 `~ 진행 중`) → `수료`(수료했다면) 또는 `기록` 줄의 `본인이 기록함` → 반려됐으면 `반려` 줄(까닭). 줄을 누르면 고치기 시트입니다. 명함의 활동 기록(`CardActivityEntry.activity`가 null일 수 있음)은 받은 사람이 고칠 수 없어 눌러도 열 곳이 없는 줄(이름 · 조직 · 종류 · 기간 · 수료 · 본인이 기록함)입니다.
- **들어가는 곳**: 참여 이력(`내 활동`) 앱 막대 오른쪽의 `지난 활동 추가`(목록이 비어 있어도 빈 상태의 단추), 내 프로필 활동 탭 맨 아래의 `지난 활동 추가` 줄. 라우트 `PastActivityAddRoute`.
- **지난 활동 추가 화면**(`views/pastrecord`): ① 검색 칸 → `GET /v1/activities?q=&includeEnded=true`(끝난 활동 · 지난 기수 · 시리즈 이름 포함, 300ms 뒤 한 쪽 20개) → 줄은 활동 목록의 지난 활동 행이고 누르면 활동 상세 ② 줄 아래 `참여했어요`(민트 단추) → `수료했나요?` 시트(`수료했어요` · `수료하지는 않았어요`, 행사(`program.mode == EVENT`)는 수료를 묻지 않고 바로) → `PUT /v1/my-activities/{id}/attendance {completed}`. 수집한 활동이면 `수료로 기록했어요 · 본인이 기록함` / `참여로 기록했어요`와 `거두기`(`DELETE …/attendance`), 호스트가 연 활동이면 참여 확인 요청이라 `확인 기다리는 중`(+ `호스트가 확인하면 참여 기록이 돼요`, `요청 취소` = 내 활동에서 빼기), 호스트가 거절했으면 `호스트가 확인을 거절했어요`. 이미 남긴 기록은 내 활동 이력(`MyActivityApi.history`)에서 읽어 줄에 미리 보입니다. 409 `USE_APPLICATION`(모집 중) · `APPLICATION_EXISTS` · `APPLICATION_REJECTED` · `NOT_PROGRAM`은 스낵바로 알립니다 ③ 아래 `목록에 없는 활동 추가` → 폼 시트(검색어가 이름으로 들어감) ④ `내가 추가한 활동`: `GET /v1/past-activity-requests/me`의 줄마다 상태(`운영자 확인 기다리는 중` · `○○에 이어졌어요`(누르면 그 활동 상세) · `반려됐어요 · 까닭`(빨강)). 대기 · 반려 줄은 누르면 고치기 시트입니다.
- **폼 시트**(`features/pastrecord/PastRecordSheet`, `EntrySheetFrame`): 활동 이름(100자) · 조직(이름을 치면 `GET /v1/organizations?q=` 후보 다섯, 고르면 `organizationId`와 이름을 보내고, 고르지 않으면 적은 글을 `organizationName`으로) · 종류(칩 열 가지) · 기간(시작 · 끝 달은 프로젝트와 같은 `MonthPickerDialog`, `진행 중`이면 끝 없음, 시작은 이번 달까지, 끝이 시작보다 앞서면 막음) · 링크(선택, https 500자) · `수료했어요`(이벤트 종류는 숨기고 보내지 않음). 만들기 `POST /v1/past-activity-requests`, 고치기 `PUT …/{id}`(같은 본문), 지우기는 휴지통 단추 `DELETE …/{id}`. 이어진 요청은 409 `PAST_ACTIVITY_LINKED`라 고칠 수 없다고 알립니다. 반려된 기록은 시트 위에 까닭과 "이 기록은 내 활동에 그대로 남아요"를 보입니다. 저장 · 지우기가 끝나면 부른 화면이 목록을 다시 받습니다.
- **상태 줄**: 호스트에게 낸 참여 확인 요청은 서버가 내 활동 `status`를 `AWAITING_CONFIRMATION`(서버 #296, `MyActivityStatus.AwaitingConfirmation`)으로 줍니다. 홈의 `status=PARTICIPATING,WAITING,SELECTING` 묶음에는 들지 않고(서버가 가름), 참여 이력 · 프로필에는 나옵니다. 행의 상태 줄은 `확인 중`(64dp 열에서 잘리지 않게 줄임, 글리프와 색은 선발 중과 같음, 지난 활동 추가 화면에서는 `확인 기다리는 중`)이고 선발 진행 막대 · 선발 결과 질문은 없습니다. 거절되면 `ENDED`로 오고 `confirmationRequest`로 알아 `확인 거절됨`입니다. 지난 활동 추가 화면의 줄 상태도 이 `status`로 가릅니다.
- **알림**(서버 #295): `CONFIRMATION_REQUESTED`(호스트용, 앱에 호스트 화면이 없어 활동 상세) · `CONFIRMATION_RESULT`(확인 · 거절, 활동 상세) · `PAST_ACTIVITY_REQUEST_RESULT`(`data.result`가 `LINKED`면 이은 활동의 상세, `REJECTED`면 지난 활동 추가 화면의 내 요청 목록 `NotificationTarget.PastActivityAdd`). 목록 줄 · 시스템 알림이 같은 규칙입니다(`notificationTarget`). 알림 목록의 그림은 종류와 관계없이 `iconUrl` · 첫 글자라 따로 그리지 않습니다.
- **가짜 데이터**: `my-activities-home.json`(개인 기록 둘: 대기 · 반려, 호스트 확인을 기다리는 요청 하나), `profile-activities.json`, `received-card.json`(명함의 개인 기록), `search-activities.json`(호스트가 연 지난 기수 둘 · 행사 하나 더), `past-requests.json`(대기 · 반려 · 이어짐), `my-activity-personal.json`, `notifications.json`(새 알림 셋). `PUT …/attendance`는 `eeee…` 활동이면 확인 요청, 그 밖은 본인 기록 참가 확정(`"completed":true`면 본인 수료)으로 답하고 `DELETE`는 처음 기록을 돌려줍니다.
- 아직 없는 것: 검색 결과 더 보기(첫 쪽 20개만), 호스트 쪽 참여 확인 요청 화면(웹에서 한다).

## 시간표

서버 [timetable.md](https://github.com/fixabley/dearby-server/blob/main/docs/api/timetable.md), 계약 02 "일정과 시간표" · "홈의 오늘과 내 활동", 구성은 시안 Grid · Mine · Event · MyApps입니다. 모양은 이 앱의 부품(`DearbyCard` · `DearbySegmented` · `DearbyChip` · `DearbyBadge` · 그림자 면)을 쓰고 새 시각 표현은 격자 하나입니다.

- **활동 상세의 시간표 카드**(`TimetableSummaryCard`): 첫 날의 앞 세 줄과 `시간표 전체 보기`, 확정된 참가자에게 골라 담을 항목이 있으면 `세션 고르기`. 활동 페이지의 요약이라 골라 담는 항목은 제목 없이 "세션 n개가 나란히 열려요"로 묶습니다.
- **시간표 화면**(`views/timetable/TimetableScreen`, `TimetableRoute(activityId, mode)`): 확정된 참가자(`participant`)에게만 `내 일정 | 전체`가 있고, 처음에는 담은 항목이 있으면(`pickedCount > 0`) 내 일정, 아니면 전체입니다. 전체에서는 앱 막대 오른쪽의 `격자` · `목록` 보기 전환 아이콘 단추(처음은 호스트가 고른 `view`, 격자를 그릴 트랙이 없으면 단추 없이 목록만, 아래 "보기 전환")와 날짜 칩(전체 시간 · 날이 여럿일 때)입니다.
  - **격자**(`TimetableGrid`): 일간 타임라인. 왼쪽 시간 열과 위 트랙 머리는 고정하고 칸은 가로(트랙) · 세로(시간)로 밉니다(머리와 칸이 같은 가로 스크롤 상태를 나눕니다). 열은 활동 응답의 `trackGroups`에서 항목이 붙은 트랙만, 칸은 항목의 `trackIds`로 찾고 공통 항목 · 쉬는 시간은 모든 열에 걸칩니다(이웃한 열에 함께 붙은 항목은 한 칸으로 잇는다). 세로 길이는 분에 비례하고 글자 크기를 키우면 함께 늘어납니다. 담은 칸은 민트 면과 `담음`.
  - **목록**: 시작 순서의 줄, 골라 담는 항목에 `담기` · `담음` 단추(참가자만).
  - **항목 시트**: 시각 · 트랙 · 장소 · 태그 · 추천 대상 · 소개 · 발표자 · 파트 · 온라인 · 원문 링크와 `내 일정에 담기` · `빼기`(`PUT` · `DELETE /v1/timetable-picks/{itemId}`, 바로 바꾸고 실패하면 되돌림). 같은 시간대에서는 하나만 담습니다(라디오 단추처럼): 담으면 같은 전체 시간에서 시간이 겹치는(일부라도) 내가 담은 골라 담기 항목은 바로 꺼지고(서버가 한 번에 빼며 `replacedItemIds`로 알려 줍니다) 알림이 "○○ 대신 담았어요"(여럿이면 "○○ 외 n개 대신 담았어요") + `되돌리기`(긴 알림, `DELETE …/{새 항목}?restore=`로 새 항목을 빼고 빠진 항목을 다시 담음)를 보입니다. 되돌리기가 끝나면 "되돌렸어요", 실패하면 "되돌리지 못했어요. 다시 시도해 주세요"를 알립니다. 응답의 `overlapItemIds`(공통 · 내 트랙 항목과 겹침, 빼지 않음)가 있으면 "담았어요. 내 다른 일정과 시간이 겹쳐요"이고 대신 담았을 때는 뒤에 ". 내 다른 일정과도 시간이 겹쳐요"가 붙습니다.
  - **내 일정**(`GET …/timetable/mine`): 공통 · 내 구분 · 담은 항목과 고를 시간대. `CHOICE`는 제목 없이 "아직 고르지 않았어요 · 고를 항목 n개"와 `고르기`이고, 누르면 전체의 그 날 · 그 시각으로 갑니다(계약 "고르는 화면이 아닌 곳에서는 고를 항목의 제목을 보이지 않는다"). 다른 항목과 겹치면 `겹쳐요`.
- **홈의 오늘 · Live 카드**(`views/home/LiveCard`, 계약 02 "앱의 Live 카드" 2026-11-23, `GET /v1/timetables/me/today`): 오늘 카드 목록(`오늘` 소제목 · 카드 둘 · `오늘 일정 더 보기`)은 앱에서 없앴습니다(같은 활동이 내 활동 줄에 또 나오던 중복). 오늘 걸친 칸이 있으면 맨 위에 빠른 단추 `오늘 시간표`(진행 중이면 빨간 점)만 두고, 그 아래에 **Live가 켜진 활동의 카드**(`LiveCard`)를 둡니다(켜진 것이 없으면 자리 없음). 켜진 활동은 진행 중 알림이 지금 띄우고 있는 것(`LiveEventState.view`, 30분 전 규칙으로 저절로 뜬 것과 알약으로 띄운 것 모두)이고 알림과 같은 `LiveEventView`(`planLiveEvent`) · 글(`LiveEventText.entryTitle` · `entryPlace`)을 씁니다. 모양은 iOS 잠금 화면 카드(`TodayLockScreenView`, 시안 ㉕)와 같습니다: 어두운 면(`#161A24`, 라이트에서도, 글자 흰색 고정, 카드 안에서만 쓰는 상수 · 공통 토큰은 늘리지 않음, 모서리 `shapes.large`, 안쪽 16) → 머리 줄(초록 점 `#30D158` + `LIVE` 12/700 · 오른쪽 남은 시간 13/600 숫자 고정폭) → 지금 항목 제목 17/700 → 활동 이름 · 장소(흰 70%) → 다음 항목과 `→ 10:50 시작 · 장소`(흰 65%) → 청록(`#5FD4D2`) 진행 막대. 항목 사이 빈 시간은 청록 `○○로 이동`(지난 항목 끝부터 다음 시작까지 막대), 시작 전은 `시작 전` · 첫 항목 · 시작까지 남은 시간, 끝난 뒤 잠시는 `오늘 일정이 모두 끝났어요`입니다. 시간표 없는 칸은 활동 이름과 끝 시각 · 장소입니다. 고를 항목은 제목 대신 `고를 항목 n개`와 `고르기`. 카드를 누르면 그 활동의 오늘 내 일정입니다. 머리 줄의 `LIVE`(초록 점 + 글자를 흰 선 캡슐로 감싼 것, 48dp 이상, 화면 읽기 `그만 띄우기` · selected)를 누르면 끄고, 카드가 사라지고 내 활동 줄의 알약도 같이 꺼진 모양이 됩니다(줄은 처음부터 그대로, 카드는 기본 `animateItem`, 동작 줄이기면 바로). 남은 시간 · 막대는 카드 안에서 1초마다 다시 세고(`rememberNow(1_000)`), 항목 경계(시작 전이면 시작, 진행 중이면 지금 항목의 끝, 끝난 뒤 10분)를 지나면 `LiveEventNotifier.render()`를 불러 알림과 같은 계산으로 넘어갑니다(경계 알람이 늦어도 앱이 앞에 있으면 바로). 알림은 한 번에 활동 하나라 카드도 하나입니다. 홈에 올 때마다 새로 받고 로그아웃하면 비웁니다(`TodayStore`).
- **내 시간표**(`MyTimetableScreen`, `MyTimetableRoute`): 이번 주(월~일) `GET /v1/timetables/me?from=&to=`를 날마다 묶은 목록, 앞뒤 주 넘기기. 칸마다 활동 이름 · 일정, 시각 · 장소, `겹쳐요`, 그날의 내 일정 줄.
- **가짜 데이터**: 테크 컨퍼런스(`cccc…`, 트랙 셋, 확정된 참가자)의 시간표 · 내 일정 · 오늘 카드 · 이번 주. 담기는 늘 3번째 항목(`…0003`)을 대신 뺐다고 답합니다(`replacedItemIds`). 알고리즘 스터디(`dddd…`)는 반복 일정에 바뀐 회차(오늘 · 이틀 뒤) · 취소한 회차(나흘 뒤) · 보강(닷새 뒤)과 쉬는 날(사흘 뒤 하루, 9~11일 뒤)이 있고 내 시간표 · 오늘 카드 · 알림 목록에도 나옵니다(`--es notify cancelled|skipped`로 시스템 알림).
- **바뀐 일정 · 취소 · 보강 · 쉬는 날**(계약 02 "반복 일정" · "쉬는 날과 보강", 서버 activity.md "쉬는 날과 회차 예외"): 일정 응답의 `exceptions`(회차 예외) · `occurrences[].changed` · `makeup`과 `GET /v1/activities/{id}/holidays`(토큰 없이)를 읽어 `entities/activity/ScheduleChanges`가 판정과 글을 정합니다. 활동 상세 일정 카드는 반복 일정 아래에 오늘부터의 회차 셋까지 `바뀐 일정`(선 배지, 바꾼 시각 · 제목 · 장소) · `취소`(빨강 배지, 줄 그은 날짜)를, 보강 일정 제목 옆에 `보강`을, 수료 앞에 아직 지나지 않은 `쉬는 날` 줄(반복 일정이 있는 활동만)을 둡니다. 시간표 화면은 그 쪽 일정의 바뀜을 머리에 둡니다(시간표는 묶음에 한 번 적으므로). 내 시간표 · 홈의 오늘은 칸(`blocks`)의 회차 예외(서버 #267, timetable.md "회차 예외")를 그대로 그립니다: `changed`면 `바뀐 일정`(바꾼 제목 · 시각 · 장소는 서버가 칸에 넣어 준다), `makeup`이면 `보강`, `holiday`면 `쉬는 날 · 이름`, 내 시간표의 `cancelled` 칸은 줄 그은 카드와 `취소`(오늘 카드에는 취소한 회차가 오지 않는다). 반복 회차가 쉬는 날이라 생기지 않은 날은 칸이 없어 내 시간표에 따로 그리지 않습니다.
- **알림**: `OCCURRENCE_CANCELLED`(회차 취소) · `OCCURRENCE_SKIPPED`(쉬는 날이 생김)는 목록 줄 · 시스템 알림 모두 그 활동 상세를 엽니다(`notificationTarget`의 기본 규칙). `CLUB_REQUEST_RESULT`는 승인이면 그 동아리의 조직 화면, 거절이면 설정 › 소속(내 요청 상태)을 엽니다. 선발 결과 묻기(`STAGE_QUESTION`)의 통과 · 탈락 버튼은 알림 data의 `passedStatusOptionId` · `failedStatusOptionId`를 남기고(옛 알림은 내 기록에서 같은 종류를 찾는다), 탈락 선택지가 없는 일정이면 탈락 버튼을 두지 않습니다.
- 만들지 않은 것: 태그로 걸러 보기, 여러 날을 잇는 주간 격자(지금은 날마다 목록), 반복 일정의 회차별 날짜(첫 회차 기준 `startAt`), 시간표 알림.

## 행사 진행 중 알림

- **NT7 시안과의 관계(㉕-d · ㉖-e)**: 진행 중 알림은 시스템이 그리는 Android 16 Live Updates(`ProgressStyle`)이고 이전 버전은 일반 진행 중 알림이라, 시안의 `● LIVE · 8분 남음` 배치는 시스템 글꼴 · 칩 · 진행 막대로 같은 계층(활동 이름 → 지금 → 다음 → 막대 → `그만 띄우기`)만 맞춥니다. 홈 화면 위젯(㉓)은 앱에 위젯 모듈(Glance)이 없어 만들지 않았습니다(Gradle 의존성 추가가 필요한 별도 일). Galaxy Watch(㉔-c~f) · 접는 기기(⑮ 계열)도 하지 않았습니다.

- **UI/UX 평가 반영(2026-11-17)에서 남은 것**: D-n은 늘 `D-n · 무엇`이고 오늘이면 `오늘 · 무엇`, 14일을 넘게 남으면 `12월 24일 (목) · 무엇`입니다(`ddayWithWhat`, 위 "공용 코어" 표). 홈 Live 카드는 카드 전체가 내 일정으로 가는 버튼이고 `고르기` · `LIVE` 토글은 따로 눌립니다. 판단에 쓰는 라벨은 12sp 이상(`Micro`), 세그먼트 · 월 선택 칸은 48dp, 시간표 담기는 북마크 아이콘, 맞춤 대기열 끝 화면에 "이번 묶음에서 관심 표시한 활동" 목록이 있습니다. (같은 날의 "옅은 카드 면 `#F4F6F6`" · "회색 바탕"은 NT7 시안 결정으로 폐기: 라이트는 흰 바탕 + 그림자 카드.)
- **진행 중 알림의 창**: 자동으로는 그날 첫 일정 시작 30분 전부터이고, 한 번에 8시간 이하만 띄웁니다(30분 이상 빈 시간에서 끝내고 다음 일정 30분 전에 다시, 빈 시간이 없으면 8시간 안의 마지막 줄에서). 알림에 `그만 띄우기` 동작이 있고 알림을 지워도 같은 뜻이라 그 활동은 그날 다시 띄우지 않습니다(`LiveEventReceiver`).

계약 02 "잠금 화면의 진행 중 표시"(2026-11-17 결정, iOS 라이브 액티비티에 해당). 홈의 "오늘" 카드와 같은 데이터(`GET /v1/timetables/me/today`)로 잠금 화면 · 알림 창에 진행 중 알림 하나를 띄웁니다(`features/liveevent`).

- **내용**(`LiveEventText`): 제목은 활동 이름(일정 이름이 있으면 ` · 일정 이름`), 본문은 지금 항목과 장소(`지금 검색 품질을 숫자로 관리하기 · 2홀`, 시작 전에는 `15:05 오프닝 키노트 · 1홀`), 둘째 줄은 다음 항목과 시각(`다음 15:55 …`). 머리에는 `바뀐 일정` · `보강`(칸의 `changed` · `makeup`)과 크로노미터(`setUsesChronometer` · `setChronometerCountDown`)가 무엇까지인지(`시작까지` · `다음까지` · `끝까지`)를 붙입니다. 고를 시간대는 제목 대신 `고를 항목 n개`(계약 규칙). 시간표가 없는 칸은 시각과 장소만. 끝나면 `끝났어요`.
- **모양**: Android 16(API 36)+는 `NotificationCompat.ProgressStyle`(내 일정 줄마다 칸, 일정 사이는 옅은 칸, 줄의 시작에 점, 지나간 마지막 경계까지 채움)과 Live Updates 승격 요청(`setRequestPromotedOngoing`, 매니페스트 `POST_PROMOTED_NOTIFICATIONS`)이라 상태 표시줄에 남은 시간 칩이 붙습니다. 그 아래는 같은 글의 일반 진행 중 알림(`BigTextStyle`). 채널은 `행사 진행 중`(기본 중요도: 낮음은 잠금 화면에서 숨으므로, 소리 · 진동 없음, 잠금 화면 공개).
- **때**(`planLiveEvent`, 순수 함수): 그날 첫 일정 시작 30분 전부터 마지막 일정이 끝날 때까지, 끝난 뒤 10분 동안 `끝났어요`(시스템 시간 제한 `setTimeoutAfter`로 사라짐). 서버의 `state` · `current` · `next`는 받은 순간의 값이라 쓰지 않고 칸의 `entries`(그날의 내 일정, `startAt` · `endAt`)와 `from` · `to`(서울 시각)로 지금을 다시 셉니다. 대상이 여럿이면 진행 중인 것, 가장 먼저 시작하는 것, 방금 끝난 것 순으로 하나. 취소한 회차와 시각을 모르는 칸은 뺍니다. 날짜가 바뀌면 띄우지 않습니다.
- **고치는 때**: 앱이 앞에 올 때(`MainActivity.onResume` → `AppGraph.refreshToday`)와 홈에 올 때 오늘 카드를 받으면(`TodayStore`의 `onLoaded`) 기기(`SharedPreferences` `live_event`)에 두고 그립니다. 다음 경계(시작 30분 전 · 항목의 시작 · 끝 · 끝난 뒤 10분)에 `AlarmManager`로 깨어나 둔 카드로 다시 그립니다(`app/LiveEventReceiver`, exported=false, 서버를 부르지 않음). 정확한 알람 권한(`SCHEDULE_EXACT_ALARM`, 앱이 묻지 않음)이 있으면 `setExactAndAllowWhileIdle`, 없으면 `setWindow`(Android 14+는 창이 10분까지 늘어남. 크로노미터는 알람과 상관없이 흐름). 서버 푸시로 고치지 않습니다: 시간표가 바뀌거나 회차가 취소되면 앱이 다음에 열릴 때 고칩니다(계약).
- **홈의 오늘의 변경**(`views/home/TodayChangesSection`, 계약 02 "Live 카드" 2026-11-23, 웹 `TodaySection`과 같다): Live 카드 아래, 내 활동 줄 위에 오늘 걸친 쉬는 날 줄(`쉬는 날` 배지 · 활동 이름 굵게 · 날짜 또는 기간 · 이름, 눌리지 않음, 화면 읽기는 한 덩어리)과 오늘 취소된 회차 카드(줄 그은 `활동 이름 · 일정 제목`, `이 날 일정이 취소됐어요`, 오른쪽 `취소` 배지, 누르면 활동 상세, 화면 읽기 `취소, 활동 이름, 일정 제목, 이 날 일정이 취소됐어요` + 단추)를 모두 쌓습니다. 둘 다 없거나 받는 중 · 실패면 자리가 없고 Live 카드가 없어도 보입니다. 재료는 `TodayChangesStore`: 쉬는 날은 확정 참가 중이고 반복 일정이 있는 내 활동마다 `GET /v1/activities/{id}/holidays`, 취소는 `GET /v1/timetables/me`의 오늘 칸 가운데 `cancelled`입니다. `쉬는 날` 배지는 시간표의 쉬는 날 표시와 같은 선 배지(`DearbyBadgeKind.Outline`)입니다(웹의 옅은 회색 면은 회색 채움을 쓰지 않는 앱 규칙 때문에 따르지 않음). 에뮬레이터 · 실기기에서는 보지 못했습니다(빌드만 확인).
- **내 활동 줄의 `LIVE` 알약 토글**(계약 02, 2026-11-23, `views/home/LiveCard`의 `LivePillToggle`): 오늘 일정이 남은 활동(끝난 칸 · 취소된 칸 제외)의 내 활동 줄에서 로고(썸네일) 아래의 `LIVE` 알약(`shared/ui/DearbyLivePill(on)`) 자체가 단추입니다(`MyActivityRow`의 `liveSlot`). 알약 크기는 그대로(최소 56×28)이고 누르는 영역만 48dp 이상입니다. 줄 전체는 활동 상세로 가고 알약은 안쪽 `clickable`이 먼저 받아 따로 눌립니다. 화면 읽기는 줄을 한 덩어리로 읽고 알약을 따로 읽습니다(줄의 글 · 그림만 의미를 지움). Live가 켜진 활동의 줄(Live 카드가 떠 있는 활동)도 줄에 그대로 남고 알약이 켜진 모양입니다. 꺼진 활동의 알약은 꺼진 모양(면 없이 선 + 보조 글자색)이고, 누르면 30분 전 규칙과 상관없이 그 활동의 알림(Live Updates 포함)을 바로 띄워 맨 위에 Live 카드가 생깁니다(줄은 그대로). 켜진 활동은 오늘 일정이 없어도 알약이 보입니다. 켜진 모양(청록으로 채운 알약)은 `DearbyLivePill`의 기본값이고 두 모양 사이는 색이 바뀌는 기본 애니메이션입니다(동작 줄이기면 바로, `rememberReduceMotion`). 화면 읽기 이름은 `잠금 화면에 띄우기` · `그만 띄우기`(`home_today_pin` · `home_today_unpin`)이고 켜짐은 `selected`로 알립니다. 기기에 그날 한정으로 기억합니다(`LivePins`: 띄운 활동 · 내린 활동, 날짜가 바뀌면 잊음): 내린 활동은 그날 저절로 다시 띄우지 않고, 띄운 활동이 있으면 여럿 중 그것을 먼저 고릅니다(`planLiveEvent`). 시스템 알림이 꺼져 있거나 알림 설정의 `행사 진행 중 표시`가 꺼져 있으면 누를 때 대화상자 `잠금 화면 표시가 꺼져 있어요`에 무엇을 켜야 하는지와 `설정 열기`(시스템 알림 설정 · 앱의 알림 설정) · `닫기`가 뜹니다(화면 읽기 상태 `설정에서 꺼져 있음`). 앱이 앞에 올 때마다 상태를 다시 읽습니다. 내 활동 응답에 없는 활동(예: 호스트 활동)은 줄이 없어 알약도 없습니다. 가짜 데이터는 `--es live far`(3시간 뒤 시작이라 저절로는 안 뜨고 토글로만 뜸) · `before|live|soon|ended`(카드가 바로 뜸)입니다. 에뮬레이터 · 실기기에서는 아직 보지 못했습니다(빌드만 확인).
- **끄는 곳**: 설정 › 알림의 `행사 당일 › 행사 진행 중 표시`(서버 `notification-settings`의 `eventInProgress`, 서버는 저장만 하고 기기마다 같게 둔다). 로그인할 때와 설정 화면에서 받거나 바꿀 때 기기에 두고, 꺼져 있거나 시스템 알림이 꺼져 있으면 띄우지 않습니다. 로그아웃하면 둔 카드와 알림 · 알람을 지웁니다.
- **누르면**: 그 활동의 시간표 "내 일정"(`DeepLink.MySchedule` → `TimetableRoute(id, "MINE")`, 홈의 오늘 카드와 같음). 알림 intent의 extra로 오고 id는 UUID 모양만 받습니다.
- **가짜 데이터**: `adb -s <에뮬레이터> shell am start -n io.wid.dearby/.app.FakeModeActivity --es live before|live|soon|ended|off`가 지금 시각에 맞춘 테크 컨퍼런스의 오늘(키노트 → 세션 → 고를 시간대 → 점심 → 세션)을 넣습니다(`soon`은 1분 뒤 다음 줄로 넘어가 경계 알람을 확인). 넣은 동안은 가짜 서버의 오늘 카드도 같은 것을 줍니다.
- 만들지 않은 것: 서버 푸시로 고치기, 기기를 다시 켰을 때 알람 되살리기(앱을 열면 다시 예약), 정확한 알람 권한 묻기.

## 프로그램과 조직 화면

활동 상세의 주최 줄과 서로를 잇는 안쪽 화면 둘입니다(시안 ⑤ ⑥ ⑦, 웹 [docs/flows/program.md](https://github.com/fixabley/dearby-web/blob/main/docs/flows/program.md)와 같은 흐름). 라우트는 `ProgramRoute(programId)` · `OrganizationRoute(organizationId)`로 탭 막대가 숨고, id가 UUID 모양이 아니면 요청 없이 "찾을 수 없는 …"입니다. 모두 로그인 없이 부르고 Bearer를 붙이지 않습니다. 화면 하나마다 ViewModel(`ProgramViewModel` · `OrganizationViewModel`)이 `StateFlow<UiState>`를 주고, 이어 받는 목록은 `shared/lib/PagedFeed`가 맡습니다.

- 들어오는 길: 프로그램 화면은 활동 상세의 주최 줄(활동 상세 담당이 `ProgramRoute`로 잇는다)과 조직 화면의 프로그램 행에서, 조직 화면은 프로그램 화면의 조직 줄 · 드롭다운과 조직 화면의 경로 줄 · 하위 조직 행에서 옵니다. 프로그램 화면의 활동 행은 활동 상세로 갑니다. 오른쪽 위 공유는 `DEARBY_WEB_ORIGIN`의 `/programs/{id}` · `/organizations/{id}`를 시스템 공유 시트로 보냅니다.
- 프로그램 화면(`GET /v1/programs/{id}`, `GET /v1/activities?programId=&size=100`): 배너(커버, 없으면 프로그램 · 조직 브랜드 색 면)와 걸친 로고 → 이름 → 조직 줄 → 종류 → 태그 → 팔로워 수 → 개수 줄(`activityCounts`) → 모집 중 · 모집 예정 · 지난 활동 카드 → 공식 사이트. 조직 줄은 상위 조직이 없으면 오른쪽 꺾쇠로 바로 조직 화면, 있으면 아래 꺾쇠이고 `DropdownMenu`에 이 조직("조직")부터 위로 상위 조직("상위 조직")이 나옵니다(서버가 단계를 막지 않아 자르지 않는다. 시안의 "최대 5단계"는 쓰지 않는다). 사용자가 직접 연 프로그램은 열 조직 화면이 없어 이름만 보입니다.
- 활동은 서버가 모집 중 → 모집 예정 → 지난 활동 순으로 이어 주므로 순서를 그대로 두고 `recruitmentStatus`로 나눕니다(모르는 상태는 지난 활동). 날짜 소제목은 모집 중은 마감일, 모집 예정은 시작일, 지난 활동은 서버의 기준일(`PastActivityLabels.basis`: 활동 기간 끝, 시작, 모집 마감, 모집 시작 순)입니다. 지난 활동 행은 상태 줄만 두고, 활동 기간의 끝이 오늘 전이면 `활동 종료`, 아니면(진행 중이거나 앞둔 기수) 모집 마감을 알 때 `모집 마감`입니다. 100개를 넘으면 `활동 더 보기`로 잇습니다. 빈 묶음은 그리지 않습니다.
- 조직 화면(`GET /v1/organizations/{id}`, `/programs`, `/children`): 배너(브랜드 색)와 걸친 로고 → 이름 → 경로 줄(`삼성 › 삼성전자`, 상위 조직은 청록 글자로 눌러 이동, 현재는 굵게) → 지역(`region`, 같은 이름의 조직을 가르는 한 줄) → 팔로워 수 → 개수 줄(`프로그램 목록의 totalCount · activityCounts.open · closed`) → 프로그램 카드(최근 활동 순, 모집 중 활동이 있으면 `모집 중 n` 캡슐, `최근 활동 2026년 10월`. 날짜가 오늘 뒤면 `활동 예정`) → 하위 조직 카드(이름 아래 지역). 두 목록은 20개씩 `… 더 보기`로 잇습니다. 하위 조직의 프로그램은 세지 않습니다(서버 규칙). 빈 카드는 그리지 않고 시안의 "하위 조직이 없어요" 줄도 CTA가 없는 설명이라 그리지 않습니다.
- **이 조직에 등록된 활동**(계약 02 "활동 등록" · "조직 페이지", 서버 affiliation.md, `GET /v1/organizations/{id}/registered-programs`): 조직 화면의 프로그램 묶음 다음에 소속 회원이 그 조직과 하위 조직에 등록한 공개 프로그램(등록 순)과 "소속 회원이 연 활동이에요. 기관이 공식으로 주최한 것은 아니에요." 받는 동안 · 비었으면 그리지 않습니다.
- 썸네일(`entities/organization/OrganizationLogo`, 서버 organization.md "썸네일"): 프로그램 로고(프로그램에만) → 보여 줄 로고(`logoUrl`) → 자동 아이콘(`autoIconUrl`) → `kind`가 `COMPANY`이고 도메인이 있을 때만 Brandfetch 로고(`https://cdn.brandfetch.io/{domain}/fallback/404/icon?c={id}`) → 첫 글자. 이미지 하나가 실패하면 다음 후보로 넘어갑니다(`shared/ui/LogoTile`). 종류 아이콘 단계는 디자인 시스템에 아직 없어(fixabley/dearby-design-system#98) 건너뜁니다. Brandfetch는 `DEARBY_BRANDFETCH_CLIENT_ID`(`-P` · 환경 변수 · `local.properties`, 영문 · 숫자 · 밑줄 · 하이픈)가 있을 때만 부르고, 없으면 그 단계를 건너뜁니다. 약관상 내려받아 저장하지 않고 이미지로 바로 띄우기만 합니다(이 주소만 Coil 디스크 캐시를 끄고 메모리 캐시는 실행 중에만 남습니다. 상업 이용 조건은 상업 전환 때 다시 봅니다). 실기기에서 이미지가 오는지는 확인하지 못했습니다(Referer를 보내지 않는 클라이언트가 안내 문서로 넘어가는지 포함).
- 상태: 머리를 받는 동안 진행 표시, 없는 id(404 · 400)는 `찾을 수 없는 …이에요`, 연결 실패 · 5xx는 `다시 시도`입니다. 목록은 묶음 자리에서 자리 표시 행 → 실패하면 `다시 시도` → 이어 받기가 실패하면 줄을 눌러 `다시 불러오기`입니다. 받은 것이 있으면 아래로 당겨 새로 받다 실패해도 그대로 둡니다.
- 만들지 않은 것: 지역 · 분야 화면(서버 #106), 후기(서버 #141), 프로그램 소개 글(서버 `description`은 있으나 시안 ⑤ ⑥에 칸이 없다. 웹 · iOS도 그리지 않는다). 대기열 카드의 ⓘ는 이 화면이 아니라 대기열 전용 시트(`QueueProgramSheet`)입니다.
- **팔로우**(서버 follow.md, 계약 02 "팔로우"): 조직 화면과 프로그램(시리즈) 화면 머리의 로고 줄 오른쪽에 `+ 팔로우`(민트 면, 시안 ⑦) · `✓ 팔로잉`(바탕색 면) 단추(`features/follow/FollowButton`, 면 색 · 아이콘 · 글이 함께 바뀐다), 이름 줄 아래에 `팔로워 n명`(`followerCount`, 누가 팔로우했는지는 어디에도 없다). `GET /v1/organizations/{id}` · `/v1/programs/{id}`는 로그인했으면 Bearer를 붙여 `following`(비로그인은 null)을 받는다. 누르면 바로 바꾸고(`PUT /v1/organization-follows/{id}` · `/v1/program-follows/{id}`의 `followerCount`로 맞추고, 취소는 `DELETE` 204에 수를 하나 줄인다) 실패하면 되돌리고 "팔로우하지 못했어요. 잠시 뒤 다시 시도해 주세요(취소는 팔로우를 취소하지 못했어요. 잠시 뒤 다시 시도해 주세요)"를 Snackbar로 알립니다(`features/follow/toggleFollow`). 로그아웃이면(`following`이 null) 로그인 시트부터 올리고, 로그인하면 머리를 다시 받아 이미 팔로우 중이 아닐 때만 팔로우합니다(로그인이 팔로우를 취소하지 않게). 보내는 동안은 단추를 누를 수 없습니다. 설정 › 계정 묶음 › `팔로우한 곳`(`FollowsRoute`, `views/settings/FollowsScreen`, `GET /v1/follows/me`): `조직` · `시리즈` 두 묶음(각각 최근 순), 줄을 누르면 그 조직 · 시리즈 화면, 줄 끝 `취소`는 묻지 않고 바로 목록에서 빼고 `DELETE`(실패하면 되돌리고 알림). 앱 범위 `FollowStore`(로그아웃하면 비움). 새 모집 알림 `NEW_RECRUITMENT`(`data.followed` `PROGRAM` · `ORGANIZATION`)는 `activityId`가 있어 목록 줄 · 시스템 알림 모두 `notificationTarget`의 기본 규칙으로 그 활동 상세를 엽니다(푸시 채널은 모집). 끄는 것은 알림 설정의 `newRecruitment` 하나입니다. 맞춤 대기열의 하트는 팔로우가 아닙니다. 가짜 데이터: 컴퓨터공학과(조직) · PM 부트캠프(시리즈)를 처음부터 팔로우 중이고 팔로우 · 취소를 이 실행 동안 기억하며(`/v1/programs/{id}`는 `search-programs` 항목), `--es scenario followfail`이면 팔로우 · 취소가 500으로 실패하고, 알림은 `--es notify follow`입니다.
- 확인: ktlint · 디버그 빌드만 돌렸습니다. 실기기 화면 확인(공유 요소 전환, 드롭다운, 공유 시트 포함)은 하지 못했습니다(미실행).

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

## 맞춤 대기열(서버, 서버 recommendation.md · 계약 02 "맞춤 대기열의 추천" · "맞춤 대기열 화면")

- 데이터: `GET /v1/discover/queue`(오늘 묶음, 로그인)와 `POST /v1/discover/queue/refill`(다음 묶음, 몇 번이든). 앱 범위 `MatchQueueStore`(`entities/matchqueue`)가 묶음을 쥐고 로그아웃하면 비웁니다. 홈 · 발견의 진입 카드(`MatchQueueCard`)와 대기열 화면(`views/matchqueue`)이 같은 상태를 봅니다. 카드는 받는 중 · 실패(누르면 다시 받기) · 오늘 고른 활동 없음을 보조 줄로 말하고, 비로그인에는 발견에 카드가 없고 홈은 로그인 안내 카드입니다.
- 이어 보기: 항목의 `seen`이 `false`인 첫 카드부터 열고, 하나도 반응하지 않았고 이번에 처음이면 진입 화면입니다. "3 / 7"은 지금 카드 자리 / 전체입니다. 끝 화면은 마지막 카드 아래 한 장이고, "더 받기"는 늘 누를 수 있어(받는 동안만 막음) 응답을 받으면 `seen: false`인 첫 카드로 갑니다. 응답이 `seen == totalCount`일 때만 "오늘 더 고를 활동이 없어요"이고 받지 못하면 "다시 받기"입니다.
- 화면: 카드는 세로 9:16(폭은 자리 폭과 (자리 높이 − 이유 칩 줄 36dp) × 9/16 가운데 작은 쪽)이고 세로 페이저(`VerticalPager`)로 한 장씩 위아래로 넘깁니다. 자동으로 넘어가지 않고, 새 단추 줄은 없이 기존 행동 줄(관심 없음 · 건너뛰기 · 찜)을 씁니다. 찜(북마크, `bookmarked`)은 팔로우가 아니라 추천에 반영되는 반응입니다(다시 누르면 찜 취소). ⋯ 메뉴: 관심 없어요 · 지원 자격이 안 돼요 · "{분야} 분야 덜 보기"(그 카드의 `fields`마다) · 이 프로그램 숨기기(같은 시리즈 카드도 함께 빠짐). 빼는 반응은 카드가 위로 날아간 뒤(동작 줄이기면 바로) 빠집니다.
- 신호: 찜(`PUT /v1/bookmarks/{id}`, 신호 API로 보내지 않음) · 관심 없어요 `DISMISS` · 분야 덜 보기 `LESS_FIELD`(+`tagId`) · 시리즈 숨기기 `HIDE_PROGRAM` · 자격 `INELIGIBLE`, 화면이 저절로 남기는 끝까지 봄 `COMPLETE` · 3초 안에 넘김 `SKIP_EARLY`(앞 카드 뒤로 넘길 때만, 다른 반응으로 떠난 카드는 더 남기지 않음) · 자세히 봄 `OPEN_DETAIL`. 화면은 응답을 기다리지 않고 받아 둔 묶음을 바로 고치며, 관심 있어요가 실패하면 하트를 되돌리고 카드 빼기가 실패하면 묶음을 다시 받습니다.
- 가짜 데이터(Debug): 후보 열두 개에서 여섯 개를 주고 신호를 이 실행 동안 기억하며 다음 묶음은 새 후보를 먼저, 떨어지면 본 활동을 `seen: false`로 다시 붙입니다(`FakeQueue`, 받은 신호는 logcat 태그 `FakeQueue`). `--es scenario queueempty`(오늘 고른 활동 없음) · `queuefail`(대기열 500) · `queueend`(다음 묶음이 비어 끝 화면이 "더 고를 활동이 없어요").
- **찜**(2026-11-17 사용자 결정 "북마크로 바꾸자": 찜과 관심 있어요는 하나, 서버 participation.md "찜"): 맞춤 대기열의 행동 줄(과 카드의 TalkBack 사용자 지정 동작)과 활동 상세의 찜은 같은 북마크 "찜"입니다. 카드를 두 번 눌러 찜하기는 없앴습니다(2026-11-23 결정, iOS와 같게): 카드는 한 번 누르면 기다림 없이 바로 상세가 열립니다. `PUT` · `DELETE /v1/bookmarks/{activityId}`(204, 지원함이면 PUT이 409 `ALREADY_APPLIED`)로 찜하고 취소하며(대기열 항목은 `bookmarked`를 읽음), 옛 `LIKE` 신호 길은 쓰지 않습니다. 내 프로필의 `찜한 활동` 줄(내 명함 위)이 `BookmarkedActivitiesRoute`를 엽니다: `GET /v1/bookmarks/me?size=&cursor=`(찜한 때의 최근 순, 커서)를 발견 목록과 같은 쪽 모양(`DiscoverPage`)으로 받아 `ActivityFeedStore` · `activityFeedItems`(날짜 소제목 없이 서버 순서)를 그대로 쓰고, 줄을 왼쪽으로 밀면 찜 취소(`SwipeToDismissBox`, 줄 보조 동작 `찜 취소`로도 있음, 실패하면 제자리에 되돌리고 스낵바)입니다. 묶음 끝 화면은 `이번 묶음에서 찜한 활동`, 시간표의 담기는 북마크가 아닌 체크 모양입니다. 이유 칩은 근거형 문구(`찜한 ○○와 비슷해요` 등)가 길어도 한 줄을 넘으면 그 칩의 글을 말줄임으로 줄입니다. 화면 전환 페이드는 300ms(`DearbyMotion.NAV_FADE_MILLIS`)입니다.
