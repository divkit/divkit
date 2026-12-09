plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    jvmToolchain(libs.versions.jvm.toolchain.get().toInt())
}

// Android host of the Compose Multiplatform demo: everything it shows comes from :compose-demo-common.
android {
    namespace = "com.yandex.div.compose.demo.app"

    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.yandex.div.compose.demo"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0.0"
    }
}

dependencies {
    implementation(project(":compose-demo-common"))

    implementation("androidx.activity:activity-compose:${libs.versions.androidx.activity.get()}")
}
