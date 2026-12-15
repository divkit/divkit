plugins {
    id("divkit.convention.library-kmp-ios")
}

kotlin {
    jvm()

    android {
        namespace = "com.yandex.div.test"
        androidResources.enable = true
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":model"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        androidMain.dependencies {
            implementation(project(":div-data"))
            implementation(project(":div-evaluable"))
            implementation(libs.androidx.core)
            implementation(libs.kotlin.test)
        }
    }
}
