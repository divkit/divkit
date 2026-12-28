import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import com.yandex.div.gradle.convertPngToWebP
import dev.detekt.gradle.Detekt
import io.github.takahirom.roborazzi.RoborazziPlugin.RoborazziTask
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.TestExecutable
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

plugins {
    id("divkit.convention.library-kmp-ios")
    id("divkit.convention.publishing-module-kmp")
    id("divkit.convention.stub-aar")
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.metro)
    alias(libs.plugins.roborazzi)
}

metro {
    automaticallyAddRuntimeDependencies.set(false)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.yandex.div.compose"
        androidResources.enable = true
        withHostTest {
            isIncludeAndroidResources = true
        }
    }

    targets.withType<KotlinNativeTarget>().configureEach {
        // Roborazzi compares goldens pixel by pixel, which is too slow without optimizations.
        binaries.withType<TestExecutable>().configureEach {
            optimized = true
            debuggable = false
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":core"))
            api(project(":model"))
            api(project(":runtime"))

            implementation(project(":div-evaluable"))
            implementation(project(":parser-json"))
            implementation(project(":render-common"))
            implementation(project(":storage"))
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.coil.compose.core)
            implementation(libs.coil.core)
            implementation(libs.coil.network.core)
            implementation(libs.kotlinx.coroutines.core)
        }

        androidMain.dependencies {
            implementation(project.dependencies.platform(libs.androidx.compose.bom))

            implementation(project(":coil-core"))

            implementation(libs.androidx.core)
            implementation(libs.coil.network.okhttp)
        }

        iosMain.dependencies {
            implementation(libs.coil.svg)
            implementation(libs.ktor.client.darwin)
        }

        commonTest.dependencies {
            implementation(project(":test-utils"))
            implementation(libs.kotlin.test)
            implementation(libs.compose.ui.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.roborazzi.core)
        }

        getByName("androidHostTest").dependencies {
            implementation(project(":fonts"))

            implementation(libs.androidx.compose.ui.test.junit4)
            implementation(libs.androidx.compose.ui.test.manifest)
            implementation(libs.androidx.espresso.core)
            implementation(libs.androidx.test.ext.junit)
            implementation(libs.mockito.kotlin)
            implementation(libs.okhttp.mockwebserver)
            implementation(libs.robolectric)
            implementation(libs.roborazzi)
            implementation(libs.roborazzi.compose)
            implementation(libs.roborazzi.junit.rule)
            implementation(libs.webp.imageio)

            // SVG is optional for Compose consumers; enable it here to test SVG rendering.
            implementation(libs.coil.svg)
        }

        iosTest.dependencies {
            implementation(libs.ktor.client.mock)
            implementation(libs.roborazzi.compose.ios)
        }
    }
}

tasks.register("checkJvmApi") {
    group = "verification"
    description = "Fails if common code uses JVM-only APIs."
    dependsOn("compileCommonMainKotlinMetadata")
}

extensions.configure<KotlinMultiplatformAndroidComponentsExtension> {
    onVariants { variant ->
        variant.hostTests.values.forEach { test ->
            test.sources.assets?.addStaticSourceDirectory("../test-utils/src/androidMain/res/font")
        }
    }
}

dependencies {
    commonMainImplementation(libs.metro.runtime) {
        // Metro metadata also requests the compiler's stdlib in commonMain.
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
    }

    // Android KMP has one variant: preview tooling must not enter published dependencies.
    add("androidRuntimeClasspath", libs.androidx.compose.ui.tooling)
}

val screenshotRun = providers.gradleProperty("roborazzi-tests").isPresent

tasks.withType<Test>().configureEach {
    inputs.dir(rootProject.file("../../test_data"))
        .withPropertyName("divkitTestData")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootProject.file("../../expression-api"))
        .withPropertyName("divkitExpressionApi")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    maxHeapSize = "4g"
    testLogging {
        events("passed", "skipped", "failed", "standardOut", "standardError")
    }
    systemProperty("robolectric.pixelCopyRenderMode", "hardware")
    useJUnit {
        if (screenshotRun) {
            includeCategories("com.yandex.div.test.ScreenshotTests")
        } else {
            excludeCategories("com.yandex.div.test.ScreenshotTests")
        }
    }
    failOnNoDiscoveredTests = screenshotRun
}

// Measurement entry point for ai/scripts/code_complexity: the same engine with
// zeroed thresholds, so the checkstyle report lists every function with its cognitive
// complexity and length. The scorer points it at an export of the revision it measures
// and reads the report back, one invocation per side.
val metricsInput = providers.gradleProperty("detektMetricsInput")
    .getOrElse("src/androidMain/kotlin")
val metricsReport = providers.gradleProperty("detektMetricsReport")
    .getOrElse("build/reports/detekt/metrics.xml")

tasks.register<Detekt>("detektMetrics") {
    group = "verification"
    description = "Reports cognitive complexity and length for every function in " +
        "-PdetektMetricsInput (default src/androidMain/kotlin)."
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt-metrics.yml"))
    // A baseline would hide exactly the functions this task exists to measure.
    baseline.set(null as File?)
    ignoreFailures = true
    val inputDir = projectDir.resolve(metricsInput)
    setSource(inputDir)
    // Report the paths relative to the measured root instead of to this module, so the
    // scorer gets back exactly the paths it exported.
    basePath = inputDir.absolutePath
    reports {
        checkstyle.required = true
        checkstyle.outputLocation.set(projectDir.resolve(metricsReport))
        sarif.required = false
        html.required = false
        markdown.required = false
    }
}

roborazzi {
    // The plugin has one directory for all targets. The iOS tests set the paths to their goldens
    // themselves, so the iOS tasks must not modify this directory.
    outputDir = file("src/androidHostTest/screenshots")
}

tasks.named { it == "clearRoborazziIosSimulatorArm64" || it == "finalizeTestRoborazziIosSimulatorArm64" }
    .configureEach { enabled = false }

tasks.withType<Test>().configureEach {
    providers.gradleProperty("divkitTestFilter").orNull?.let { filter ->
        systemProperty("divkit.test.filter", filter)
    }
}

// Without the Roborazzi tasks the screenshot test passes, but compares nothing.
gradle.taskGraph.whenReady {
    val iosScreenshotRun = allTasks.any {
        it is RoborazziTask && it.project == project && it.name.endsWith("IosSimulatorArm64")
    }
    if (!iosScreenshotRun) {
        tasks.withType<KotlinNativeSimulatorTest>().configureEach {
            filter.excludeTestsMatching("*.RoborazziScreenshotTest")
        }
    }
}

tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    val goldens = file("src/iosTest/screenshots")
    val comparisonImages = file("build/outputs/roborazzi/ios")
    val cleanupOldScreenshots = providers.gradleProperty("roborazzi.cleanupOldScreenshots")
    // Files that the tests read. Roborazzi itself tracks only the Android goldens.
    inputs.files(
        goldens,
        "../fonts/src/main/res/font",
        "../test-utils/src/androidMain/assets",
        "../test-utils/src/androidMain/res/font",
        "../../../test_data/snapshot_test_data",
    ).withPropertyName("divkitTestFiles").withPathSensitivity(PathSensitivity.RELATIVE)
    // The simulator passes only the variables with this prefix to the test process.
    environment("SIMCTL_CHILD_DIVKIT_TEST_PROJECT_DIR", projectDir.absolutePath)
    providers.gradleProperty("divkitTestFilter").orNull?.let { filter ->
        environment("SIMCTL_CHILD_DIVKIT_TEST_FILTER", filter)
    }
    doFirst {
        check(cleanupOldScreenshots.orNull != "true") {
            "roborazzi.cleanupOldScreenshots is not supported on iOS: it deletes the Android goldens"
        }
        // Otherwise the images of the previous failures look like the result of this run.
        comparisonImages.deleteRecursively()
    }
    // Roborazzi writes only PNG on iOS. Unlike `doLast`, this also runs when tests fail.
    afterSuite(KotlinClosure2<TestDescriptor, TestResult, Unit>({ suite, _ ->
        if (suite.parent == null) {
            convertPngToWebP(comparisonImages)
            val isRecording = environment["SIMCTL_CHILD_roborazzi.test.record"] == "true"
            if (isRecording) convertPngToWebP(goldens)
        }
    }))
}
