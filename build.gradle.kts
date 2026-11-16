import org.jlleitschuh.gradle.ktlint.tasks.BaseKtLintCheckTask

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.google.services) apply false
    // 루트의 빌드 스크립트(*.kts)도 검사한다
    alias(libs.plugins.ktlint)
}

ktlint {
    version = libs.versions.ktlint.get()
    verbose = true
}

// ktlint 작업은 위반이 있던 파일을 지운 뒤에도 그 지적을 기억하고 UP-TO-DATE로 넘겨 계속 실패한다(플러그인 14.2.0, #5).
// 검사는 몇 초라 늘 새로 돌린다
tasks.withType<BaseKtLintCheckTask>().configureEach { outputs.upToDateWhen { false } }
