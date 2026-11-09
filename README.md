# dearby-android

Dearby Android 앱입니다. Kotlin과 Jetpack Compose(Material 3)로 만들고, 화면은 [디자인 시안](https://claude.ai/artifact/NT7wjjRMjWdSkQn3D4GzS6)을 따릅니다. 지금은 앱 이름만 보이는 뼈대입니다.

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

## 빌드 설정

- 버전은 `gradle/libs.versions.toml` 한곳에 적습니다. Gradle 버전은 래퍼(`gradle/wrapper/gradle-wrapper.properties`)에 있고, 받은 배포판을 SHA-256으로 확인합니다.
- Kotlin은 AGP 9의 내장 Kotlin으로 컴파일합니다. `org.jetbrains.kotlin.android` 플러그인은 쓰지 않습니다. AGP가 끌어오는 Kotlin Gradle 플러그인은 Compose 컴파일러 플러그인과 같은 버전(카탈로그의 `kotlin`)으로 올라갑니다.
- JDK: Gradle을 돌리고 컴파일하는 JDK는 25(툴체인으로 고정), 내는 바이트코드는 Android가 지원하는 Java 17입니다.
- applicationId와 namespace는 `io.wid.dearby`입니다. Google Play에 올라간 앱의 id를 이어 쓰므로 바꾸지 않습니다. versionCode는 스토어에 올릴 때마다 올립니다.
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
  app/        MainActivity(edge to edge)와 루트 컴포저블 DearbyApp
  shared/     공용(ui: DearbyTheme, 시스템 설정을 따르는 Material 3 라이트 · 다크)
```

- 웹과 같은 계층 이름(app · views · widgets · features · entities · shared)으로 패키지를 나누고 아래로만 참조합니다. 쓰는 계층만 만듭니다.
- 웹은 Next의 pages와 겹치지 않게 FSD의 pages 계층을 views라 부르고, 앱도 같은 이름을 씁니다.
