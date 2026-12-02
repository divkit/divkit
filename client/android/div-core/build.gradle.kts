plugins {
    alias(libs.plugins.android.library)
    id("divkit.convention.abi-validation")
}

apply(from = "../div-library.gradle")
apply(from = "../publish-android.gradle")

android {
    namespace = "com.yandex.div.core"
}

kotlin {
    explicitApi()
}

dependencies {
    api(project(":core"))

    implementation(libs.androidx.core)
    implementation(libs.kotlinx.coroutines.core)
}
