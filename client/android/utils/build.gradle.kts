plugins {
    alias(libs.plugins.android.library)
    id("divkit.convention.abi-validation")
}

apply(from = "../div-library.gradle")
apply(from = "../publish-android.gradle")

android {
    namespace = "com.yandex.div.util"
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(project(":assertion"))
    implementation(project(":core"))
    implementation(project(":div-core"))

    implementation(libs.androidx.collection)
    implementation(libs.androidx.core)
    implementation(libs.javax)
}
