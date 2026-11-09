import org.jlleitschuh.gradle.ktlint.tasks.BaseKtLintCheckTask

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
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
    }

    // 바이트코드는 Android가 지원하는 Java 17로 낸다. 내장 Kotlin의 jvmTarget도 이 값을 따른다
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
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
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
}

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
