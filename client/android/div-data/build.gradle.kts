plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.apiGenerator)
    id("divkit.convention.abi-validation")
}

apply(from = "../div-library.gradle")
apply(from = "../div-tests.gradle")
apply(from = "../publish-android.gradle")

android {
    namespace = "com.yandex.div.data"
}

metalava {
    // Intentional API changes: extension action variants and the DivKit 34 UrlStoredValue type.
    arguments.add("--baseline:compatibility:released=metalava-compatibility-baseline.txt")
}

dependencies {
    api(project(":storage"))
    implementation(project(":assertion"))
    implementation(project(":div-core"))
    implementation(project(":div-evaluable"))
    implementation(project(":logging"))
    implementation(project(":utils"))

    implementation(libs.androidx.core)

    testImplementation(project(":test-utils"))
    testImplementation(project(":test-utils-legacy"))

    testImplementation(libs.json)
}

schemas {
    create("divModel") {
        schemas.set(file("../../../schema"))
        config.set(file("div2-generator-config.json"))
    }
    create("sharedData") {
        schemas.set(file("../../../shared_data"))
        config.set(file("div2-shared-data-generator-config.json"))
    }
}
