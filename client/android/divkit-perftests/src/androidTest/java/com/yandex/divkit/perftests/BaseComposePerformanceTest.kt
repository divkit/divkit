package com.yandex.divkit.perftests

import androidx.core.os.bundleOf
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Before

abstract class BaseComposePerformanceTest(
    private val fileName: String,
    private val tag: String
) : BasePerformanceTest() {

    @Before
    fun setUp() {
        utils.forceStop()
    }

    protected fun runTest(mode: Mode) {
        utils.run {
            val tagSuffix = mode.tagSuffix
            report(tag = if (tag.isEmpty()) tagSuffix else "${tag}_$tagSuffix") {
                startActivity(
                    activityClass = "$PACKAGE_NAME.DivComposeBenchmarkActivity",
                    extras = bundleOf(
                        "asset_name" to fileName,
                        "warm_render_mode" to mode.name
                    ),
                    waitCondition = Until.findObject(By.textContains("Finished")),
                    timeoutMs = mode.timeoutMs
                )
            }
        }
    }

    protected enum class Mode(val timeoutMs: Long = DEFAULT_ACTIVITY_TIMEOUT_MS) {
        RECOMPOSITION,
        RESET_CONTENT,
        SCROLL(timeoutMs = 60_000L);

        val tagSuffix: String
            get() = name.lowercase()
    }
}
