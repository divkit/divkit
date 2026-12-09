package divkit.convention

import org.gradle.accessors.dm.LibrariesForLibs
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.targets.jvm.KotlinJvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

plugins {
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.multiplatform")
    id("divkit.convention.abi-validation")
}

val libs = the<LibrariesForLibs>()

// TODO(gulevsky): remove withGroovyBuilder once com.yandex.div.gradle.Version class becomes available
val divkitVersion = rootProject.extra["divkitVersion"] as Any
version = divkitVersion.withGroovyBuilder {
    getProperty("baseVersionName") as String
}

kotlin {
    coreLibrariesVersion = libs.versions.kotlin.core.libraries.get()
    jvmToolchain(libs.versions.jvm.toolchain.get().toInt())

    explicitApi()

    android {
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
    }

    compilerOptions {
        optIn.addAll(
            "com.yandex.div.core.annotations.ExperimentalApi",
            "com.yandex.div.core.annotations.InternalApi",
            "com.yandex.div.data.DivModelInternalApi",
        )
    }

    targets.withType<KotlinJvmTarget>().configureEach {
        compilerOptions.freeCompilerArgs.add("-Xjdk-release=${libs.versions.jvm.target.get()}")
        compilations.configureEach {
            compileJavaTaskProvider?.configure {
                options.release.set(libs.versions.jvm.target.get().toInt())
            }
        }
    }
}

tasks.withType<KotlinJvmCompile>().configureEach {
    compilerOptions.jvmTarget = JvmTarget.fromTarget(libs.versions.jvm.target.get())
}

dependencies {
    add("lintChecks", project(":lint-rules"))
}
