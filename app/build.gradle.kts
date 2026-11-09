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

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
}
