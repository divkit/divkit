plugins {
    alias(libs.plugins.android.library)
    id("divkit.convention.abi-validation")
}

apply(from = "../div-library.gradle")
apply(from = "../div-tests.gradle")
apply(from = "../publish-android.gradle")

android {
    namespace = "com.yandex.div.gesture"
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(project(":div"))

    testImplementation(project(":div-data"))
}
