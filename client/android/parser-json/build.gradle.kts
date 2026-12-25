import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

plugins {
    id("divkit.convention.library-kmp-ios")
    id("divkit.convention.publishing-module-kmp")
    alias(libs.plugins.apiGenerator)
}

kotlin {
    jvm()

    android {
        namespace = "com.yandex.div.parser.json"

        withHostTest {
            isIncludeAndroidResources = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":core"))
            api(project(":model"))
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(project(":div-evaluable"))
            implementation(project(":runtime"))
            implementation(libs.kotlinx.coroutines.test)
        }

        jvmTest {
            kotlin.srcDir("src/jvmAndAndroidTest/kotlin")
        }

        getByName("androidHostTest").kotlin.srcDir("src/jvmAndAndroidTest/kotlin")
        getByName("androidHostTest").dependencies {
            implementation(libs.kotlin.test.junit)
        }
    }
}

val testData = layout.projectDirectory.dir("../../../test_data")
val parsingTestData = testData.dir("parsing_test_data")
val templateTestData = testData.dir("template_test_data")
val svgRegressionCard = testData.file("regression_test_data/animated_text_gradient.json")
val testDataEnv = "DIVKIT_TEST_DATA"

tasks.withType<Test>().configureEach {
    inputs.dir(parsingTestData).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(templateTestData).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(svgRegressionCard).withPathSensitivity(PathSensitivity.RELATIVE)
    environment(testDataEnv, testData.asFile.absolutePath)
}

tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    inputs.dir(parsingTestData).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(templateTestData).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(svgRegressionCard).withPathSensitivity(PathSensitivity.RELATIVE)
    environment("SIMCTL_CHILD_" + testDataEnv, testData.asFile.absolutePath)
}

tasks.named {
    it == "lintAnalyzeAndroidHostTest" || it == "generateAndroidHostTestLintModel"
}.configureEach {
    dependsOn("generateModel")
}

tasks.named("metalavaGenerateSignature") {
    dependsOn("scheme_parser")
}

tasks.named("metalavaCheckCompatibility") {
    dependsOn("scheme_parser")
}

schemas {
    create("parser") {
        schemas.set(file("../../../schema"))
        config.set(file("parser-generator-config.json"))
        sourceSet.set("commonMain")
    }
    create("testModel") {
        schemas.set(testData.dir("test_schema"))
        config.set(file("../model/model-generator-config.json"))
        sourceSet.set("commonTest")
    }
    create("testParser") {
        schemas.set(testData.dir("test_schema"))
        config.set(file("test-parser-generator-config.json"))
        sourceSet.set("commonTest")
    }
}
