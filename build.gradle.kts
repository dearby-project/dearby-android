plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    // 루트의 빌드 스크립트(*.kts)도 검사한다
    alias(libs.plugins.ktlint)
}

ktlint {
    version = libs.versions.ktlint.get()
    verbose = true
}
