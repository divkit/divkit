plugins {
    alias(libs.plugins.android.library)
}

apply(from = "../div-library.gradle")

android {
    namespace = "com.yandex.div.test.legacy"
}

dependencies {
    implementation(project(":div-data"))
    implementation(project(":div-evaluable"))
    implementation(project(":test-utils"))
    implementation(libs.androidx.core)
    implementation(libs.kotlin.test.junit)
}
