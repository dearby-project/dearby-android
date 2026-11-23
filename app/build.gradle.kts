import org.jlleitschuh.gradle.ktlint.tasks.BaseKtLintCheckTask
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktlint)
}

// 푸시(FCM): Firebase 설정 파일(secrets/google-services.json을 app/으로 옮긴 것, 커밋하지 않음)이 있을 때만 Google 서비스 플러그인을
// 붙인다. 없으면(CI · 새로 받은 저장소) 빌드는 그대로 되고 앱은 푸시 등록을 건너뛴다(README "푸시")
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// 서버 주소(README "서버 주소"). 우선순위: -P 속성 > 환경 변수 > local.properties > 빌드 종류별 기본값.
// Debug 기본값은 에뮬레이터에서 호스트의 로컬 서버(10.0.2.2)라 운영 서버가 아니다. 운영으로 쓰려면 주소를 직접 넘긴다
val productionApiOrigin = "https://api.dearby.wid.io.kr"
val productionWebOrigin = "https://dearby.wid.io.kr"
val localProperties =
    Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }

fun setting(name: String): String? = (
    providers.gradleProperty(name).orNull
        ?: providers.environmentVariable(name).orNull
        ?: localProperties.getProperty(name)
    )?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }

val debugApiOrigin = setting("DEARBY_API_ORIGIN") ?: "http://10.0.2.2:8080"
val debugWebOrigin = setting("DEARBY_WEB_ORIGIN") ?: "http://10.0.2.2:3000"
val releaseApiOrigin = setting("DEARBY_API_ORIGIN") ?: productionApiOrigin
val releaseWebOrigin = setting("DEARBY_WEB_ORIGIN") ?: productionWebOrigin
val debugUsesDefaultOrigin =
    setting("DEARBY_API_ORIGIN") == null || setting("DEARBY_WEB_ORIGIN") == null

// 로그인 제공자의 공개 client id(README "로그인"). 비밀 값이 아니지만 코드에 적지 않고 같은 방법으로 넣는다.
// 없으면 그 버튼을 숨긴다. 애플은 서버가 인가 주소를 만들어 앱에 넣을 값이 없다
val googleServerClientId = setting("DEARBY_GOOGLE_SERVER_CLIENT_ID").orEmpty()
val discordClientId = setting("DEARBY_DISCORD_CLIENT_ID").orEmpty()
if (googleServerClientId.isNotEmpty() &&
    !Regex("""[\w.-]+\.apps\.googleusercontent\.com""").matches(googleServerClientId)
) {
    throw GradleException(
        "DEARBY_GOOGLE_SERVER_CLIENT_ID는 웹 OAuth 클라이언트 id(….apps.googleusercontent.com)여야 합니다.",
    )
}
if (discordClientId.isNotEmpty() && !discordClientId.all(Char::isDigit)) {
    throw GradleException("DEARBY_DISCORD_CLIENT_ID는 디스코드 앱의 숫자 Client ID여야 합니다.")
}

// 회사 로고(Brandfetch Logo API)의 공개 client id(README "프로그램 · 조직"). 비어 있으면 그 단계를 건너뛰고 첫 글자를 보인다
val brandfetchClientId = setting("DEARBY_BRANDFETCH_CLIENT_ID").orEmpty()
if (brandfetchClientId.isNotEmpty() && !Regex("""[A-Za-z0-9_-]+""").matches(brandfetchClientId)) {
    throw GradleException(
        "DEARBY_BRANDFETCH_CLIENT_ID는 영문 · 숫자 · 밑줄 · 하이픈으로 된 Brandfetch client id여야 합니다.",
    )
}

// GitHub 연결 · 저장소 가져오기의 공개 값(README "프로젝트 › GitHub"). 비어 있으면 그 진입을 숨긴다.
// 연결은 OAuth 앱의 Client ID, 비공개 · 조직 저장소 가져오기는 GitHub App의 Client ID와 이름(설치 주소 github.com/apps/<이름>)
val githubClientId = setting("DEARBY_GITHUB_CLIENT_ID").orEmpty()
val githubAppClientId = setting("DEARBY_GITHUB_APP_CLIENT_ID").orEmpty()
val githubAppName = setting("DEARBY_GITHUB_APP_NAME").orEmpty()
listOf(
    "DEARBY_GITHUB_CLIENT_ID" to githubClientId,
    "DEARBY_GITHUB_APP_CLIENT_ID" to githubAppClientId,
)
    .forEach { (name, value) ->
        if (value.isNotEmpty() && !Regex("""[A-Za-z0-9._-]+""").matches(value)) {
            throw GradleException("${name}는 영문 · 숫자 · 점 · 밑줄 · 하이픈으로 된 GitHub Client ID여야 합니다.")
        }
    }
if (githubAppName.isNotEmpty() && !Regex("""[A-Za-z0-9-]+""").matches(githubAppName)) {
    throw GradleException("DEARBY_GITHUB_APP_NAME은 GitHub App 이름(영문 · 숫자 · 하이픈)이어야 합니다.")
}

android {
    namespace = "io.wid.dearby"
    compileSdk = 37

    defaultConfig {
        // Google Play에 올라간 앱과 같은 id를 이어 쓴다
        applicationId = "io.wid.dearby"
        minSdk = 26
        targetSdk = 37
        // 스토어의 옛 앱(0.1.0, 1)보다 높아야 올라간다
        versionCode = 2
        versionName = "0.2.0"

        // 코어의 .so가 있는 ABI만 싣는다. JNA의 aar과 CameraX는 x86 · mips용도 가져오는데, 그 폴더가 APK에 있으면
        // 그 ABI의 기기가 코어 없는 쪽을 골라 첫 호출에서 죽는다(UnsatisfiedLinkError)
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }

        buildConfigField("String", "GOOGLE_SERVER_CLIENT_ID", "\"$googleServerClientId\"")
        buildConfigField("String", "DISCORD_CLIENT_ID", "\"$discordClientId\"")
        buildConfigField("String", "GITHUB_CLIENT_ID", "\"$githubClientId\"")
        buildConfigField("String", "GITHUB_APP_CLIENT_ID", "\"$githubAppClientId\"")
        buildConfigField("String", "GITHUB_APP_NAME", "\"$githubAppName\"")
        buildConfigField("String", "BRANDFETCH_CLIENT_ID", "\"$brandfetchClientId\"")
        // 디스코드 로그인이 돌아오는 주소의 scheme(서버 auth.md: discord-<Client ID>:/authorize/callback).
        // id가 없으면 버튼이 숨고, 매니페스트에는 아무도 보내지 않을 자리 값이 들어간다
        manifestPlaceholders["discordRedirectScheme"] =
            "discord-${discordClientId.ifEmpty { "unset" }}"
    }

    buildTypes {
        debug {
            buildConfigField("String", "DEARBY_API_ORIGIN", "\"$debugApiOrigin\"")
            buildConfigField("String", "DEARBY_WEB_ORIGIN", "\"$debugWebOrigin\"")
        }
        release {
            // 지금은 줄이지 않는다(isMinifyEnabled 기본값 false). 켤 때 코어와 JNA가 지워지지 않게 규칙을 미리 걸어 둔다
            proguardFiles("proguard-rules.pro")
            buildConfigField("String", "DEARBY_API_ORIGIN", "\"$releaseApiOrigin\"")
            buildConfigField("String", "DEARBY_WEB_ORIGIN", "\"$releaseWebOrigin\"")
        }
    }

    // 공용 코어(dearby-core)의 묶음: 생성된 Kotlin 코드와 ABI별 .so. 코어 저장소의 scripts/vendor.sh가 통째로 다시 만든다
    // (README "공용 코어"). 손으로 고치지 않는다
    sourceSets {
        getByName("main") {
            kotlin.srcDir(rootProject.file("vendor/dearby-core/kotlin"))
            jniLibs.srcDir(rootProject.file("vendor/dearby-core/jniLibs"))
        }
    }

    // 바이트코드는 Android가 지원하는 Java 17로 낸다. 내장 Kotlin의 jvmTarget도 이 값을 따른다
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// 컴파일하는 JDK는 Gradle을 돌리는 JDK와 같은 25로 고정한다(로컬은 Android Studio JBR, CI는 Temurin)
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

ktlint {
    version = libs.versions.ktlint.get()
    verbose = true
}

// ktlint 작업은 위반이 있던 파일을 지운 뒤에도 그 지적을 기억하고 UP-TO-DATE로 넘겨 계속 실패한다(플러그인 14.2.0, #5).
// 검사는 몇 초라 늘 새로 돌린다
tasks.withType<BaseKtLintCheckTask>().configureEach { outputs.upToDateWhen { false } }

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.androidx.browser)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)
    implementation(libs.lottie.compose)
    // Android에서는 @aar이어야 libjnidispatch.so가 함께 들어간다
    implementation(libs.jna) { artifact { type = "aar" } }
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.auth)
}

// 서버 주소가 잘못 들어가 앱이 엉뚱한 곳으로 나가지 않도록 빌드 전에 확인한다.
// 모양은 http(s)://호스트[:포트]이고, Release는 https만 허용한다
fun checkOrigins(variant: String, api: String, web: String, requireHttps: Boolean) {
    val shape = Regex("""https?://[^/\s"\\]+""")
    listOf("DEARBY_API_ORIGIN" to api, "DEARBY_WEB_ORIGIN" to web).forEach { (name, value) ->
        if (!shape.matches(value)) {
            throw GradleException("$name=\"$value\"은 http(s)://호스트[:포트] 모양이어야 합니다(경로 없이).")
        }
        if (requireHttps && !value.startsWith("https://")) {
            throw GradleException("$variant 빌드의 $name=\"$value\"은 https여야 합니다.")
        }
    }
}

val checkDebugOrigins =
    tasks.register("checkDebugOrigins") {
        description = "Debug 빌드의 서버 주소 모양을 확인하고, 기본값이면 알린다"
        doLast {
            checkOrigins("Debug", debugApiOrigin, debugWebOrigin, false)
            // 실기기에 설치하면서 주소를 빠뜨리면 앱이 서버에 닿지 않는다(2026-10-25 사고). 기본값임을 눈에 띄게 알린다
            if (debugUsesDefaultOrigin) {
                logger.warn(
                    "경고: Debug 서버 주소가 기본값입니다(API $debugApiOrigin, 웹 $debugWebOrigin). " +
                        "에뮬레이터용이라 실기기에서는 닿지 않습니다. " +
                        "실기기는 DEARBY_API_ORIGIN · DEARBY_WEB_ORIGIN을 넘기세요(README \"서버 주소\").",
                )
            }
        }
    }
val checkReleaseOrigins =
    tasks.register("checkReleaseOrigins") {
        description = "Release 빌드의 서버 주소가 https인지 확인한다"
        doLast { checkOrigins("Release", releaseApiOrigin, releaseWebOrigin, true) }
    }

tasks.matching { it.name == "preDebugBuild" }.configureEach { dependsOn(checkDebugOrigins) }
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(checkReleaseOrigins) }

// 커밋 전 검사(.githooks/pre-commit이 ./gradlew ktlintCheck를 돌린다)를 git에 연결한다. 빌드할 때마다 맞춰 두므로 손으로 설정하지 않는다.
// git 저장소가 아닌 곳과 CI(CI 환경 변수)에서는 건너뛴다
val installGitHooks =
    tasks.register<Exec>("installGitHooks") {
        description = "git core.hooksPath를 .githooks로 맞춘다"
        val gitDir = rootProject.layout.projectDirectory.file(".git").asFile // worktree에서는 파일이다
        onlyIf { gitDir.exists() && System.getenv("CI") == null }
        workingDir = rootDir
        commandLine("git", "config", "core.hooksPath", ".githooks")
    }

tasks.named("preBuild") { dependsOn(installGitHooks) }
