plugins {
    id("divkit.convention.library-kmp-ios")
    id("divkit.convention.publishing-module-kmp")
}

kotlin {
    jvm()

    android {
        namespace = "com.yandex.div.runtime"
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":core"))
            api(project(":div-evaluable"))
            api(project(":model"))
            implementation(libs.kotlinx.atomicfu)
            implementation(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            implementation(libs.kotlinx.coroutines.android)
        }
        commonTest.dependencies {
            implementation(project(":test-utils"))
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
