package com.yandex.div.gradle

import com.android.build.api.dsl.ApplicationExtension
import com.android.builder.core.BuilderConstants
import com.google.testing.platform.proto.api.core.TestResultProto.TestResult
import com.google.testing.platform.proto.api.core.TestStatusProto.TestStatus
import com.google.testing.platform.proto.api.core.TestSuiteResultProto.TestSuiteResult
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.Directory
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.work.DisableCachingByDefault

@DisableCachingByDefault
abstract class ValidateTestResultsTask : DefaultTask() {

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val testResultsDir: ConfigurableFileCollection

    @get:Internal
    abstract val reportDir: DirectoryProperty

    private val logFile by lazy {
        reportDir.file(LOG_FILENAME).get().asFile.apply {
            parentFile.mkdirs()
            writeText("")
        }
    }

    init {
        group = "verification"
    }

    @TaskAction
    fun perform() {
        val reports = testResultsDir.files.filter { it.name == TEST_SUITE_RESULT_FILENAME }
        if (reports.isEmpty()) throw GradleException("No instrumentation test report found.")

        var total = 0
        var skipped = 0
        for (report in reports) {
            val suite = report.inputStream().use { TestSuiteResult.parseFrom(it) }
            val exitCode = report.resolveSibling(EXIT_CODE_FILENAME).readText().trim()
            val results = suite.testResultList
            for (result in results) {
                val status = result.effectiveStatus
                val name = result.testCase.run { "$testClass $testMethod" }
                when (status) {
                    TestStatus.PASSED -> log("I", "$name - $status")
                    TestStatus.SKIPPED, TestStatus.IGNORED -> {
                        log("W", "$name - $status")
                        skipped++
                    }
                    else -> log("E", "$name - $status: ${result.error.errorMessage}")
                }
            }
            total += results.size
            validateSuite(suite, exitCode)
        }

        if (total == 0) throw GradleException("No tests were run.")
        log("I", "Tests: $total; skipped: $skipped")
    }

    private fun validateSuite(suite: TestSuiteResult, exitCode: String) {
        val issues = suite.issueList.map { it.message } + suite.platformError.errorsList.map { it.toString() }
        if (issues.isNotEmpty()) throw GradleException(issues.joinToString("\n"))

        val results = suite.testResultList
        // AGP 9.4 marks the suite FAILED even when @Ignore is the only non-passing result.
        val failedOnIgnore = suite.testStatus == TestStatus.FAILED && results.any { it.isJUnitIgnored }
        if (exitCode != "0" || results.any { it.effectiveStatus !in successfulStatuses } ||
            (suite.testStatus !in successfulStatuses && !failedOnIgnore)
        ) {
            throw GradleException("Instrumentation tests failed. See $LOG_FILENAME for individual results.")
        }
    }

    private fun log(level: String, message: String) {
        val line = "$level/$TAG: $message"
        println(line)
        logFile.appendText("$line\n")
    }

    companion object {
        private const val TAG = "ValidateTestResultsTask"

        private const val TEST_SUITE_RESULT_FILENAME = "test-result.pb"
        private const val EXIT_CODE_FILENAME = "test-result-exit-code.txt"
        private const val LOG_FILENAME = "test-results-validation.log"
        private val successfulStatuses = setOf(TestStatus.PASSED, TestStatus.SKIPPED, TestStatus.IGNORED)

        private val TestResult.isJUnitIgnored: Boolean
            get() = testStatus == TestStatus.ABORTED &&
                error.errorType == "org.opentest4j.TestAbortedException" && error.errorMessage == "Test ignored"

        private val TestResult.effectiveStatus: TestStatus
            get() = if (isJUnitIgnored) TestStatus.IGNORED else testStatus

        fun register(project: Project): TaskProvider<ValidateTestResultsTask> = project.tasks.register(
            "validateTestResults",
            ValidateTestResultsTask::class.java
        ) {
            // The variant report already merges all devices. Exclude the per-device copies.
            testResultsDir.from(project.androidTestResultsDir.asFileTree.matching {
                for (file in listOf(TEST_SUITE_RESULT_FILENAME, EXIT_CODE_FILENAME)) {
                    include("connected/*/$file", "connected/*/flavors/*/$file")
                }
            })
            reportDir.set(project.layout.buildDirectory.dir("reports"))
        }

        private val Project.androidTestResultsDir: Directory
            get() {
                layout.run {
                    val android = extensions.getByType(ApplicationExtension::class.java)
                    val customDir = android.testOptions.resultsDir?.let {
                        projectDirectory.dir(it)
                    }

                    val defaultDir = buildDirectory.get()
                        .dir("outputs")
                        .dir(BuilderConstants.FD_ANDROID_RESULTS)

                    return customDir ?: defaultDir
                }
            }
    }
}
