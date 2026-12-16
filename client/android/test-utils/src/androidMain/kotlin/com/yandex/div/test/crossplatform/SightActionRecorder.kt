package com.yandex.div.test.crossplatform

import com.yandex.div.test.crossplatform.InteractiveScreenshotTestData.Step

/**
 * Records `log_id` of visibility and disappear actions performed since the scenario started
 * and checks them in `verify_log` steps.
 */
public class SightActionRecorder {

    private val actions = mutableListOf<String>()

    public fun record(logId: String) {
        actions += logId
    }

    public fun verify(step: Step.VerifyLog) {
        val actual = actions.count { it == step.id }
        val expected = step.count
        if (expected?.let { actual == it } ?: (actual > 0)) {
            return
        }
        throw AssertionError(
            "verify_log expected ${expected?.let { "exactly $it" } ?: "at least one"} event(s) " +
                "with id=${step.id}; observed $actual; recorded: $actions"
        )
    }
}
