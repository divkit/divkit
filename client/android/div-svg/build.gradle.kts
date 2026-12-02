plugins {
    alias(libs.plugins.android.library)
    id("divkit.convention.abi-validation")
}

apply(from = "../div-library.gradle")
apply(from = "../publish-android.gradle")

android {
    namespace = "com.yandex.divkit.svg"
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(project(":div-core"))
    implementation(project(":div-network-okhttp"))

    implementation(libs.androidsvg.aar)
    implementation(libs.androidx.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.okhttp)
}
