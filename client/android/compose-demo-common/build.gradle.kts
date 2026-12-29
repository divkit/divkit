plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    jvmToolchain(libs.versions.jvm.toolchain.get().toInt())

    android {
        namespace = "com.yandex.div.compose.demo"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        // Packs the Compose resources of this module into the host application.
        androidResources.enable = true
        withHostTest {}
    }
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        // The Xcode project in ../compose-demo-ios links this framework.
        target.binaries.framework {
            baseName = "DivKitComposeDemo"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":compose"))
            implementation(project(":network-ktor"))
            implementation(project(":parser-json"))

            implementation(libs.compose.components.resources)
            implementation(libs.compose.foundation)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.compose.material3)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}

// The regression scenarios, their index and their cards, are bundled from the shared test data and
// are not copied into the module, so the resources of the module are merged with them into one directory.
val demoResources = tasks.register<Sync>("syncDemoResources") {
    from("src/commonMain/composeResources")
    from("../../../test_data/regression_test_data") {
        include("**/*.json")
        into("files/regression")
    }
    into(layout.buildDirectory.dir("generated/demoResources"))
}

compose.resources {
    packageOfResClass = "com.yandex.div.compose.demo.resources"
    customDirectory(
        sourceSetName = "commonMain",
        directoryProvider = demoResources.map { layout.buildDirectory.dir("generated/demoResources").get() },
    )
}
