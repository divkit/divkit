package com.yandex.div.rule

import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.yandex.div.core.json.JsonObject
import com.yandex.divkit.demo.screenshot.DivDataScreenshotActivity
import org.junit.rules.ExternalResource

class SetDataRule(
    private val testCase: JsonObject,
    private val activityRule: ActivityScenarioRule<out DivDataScreenshotActivity>,
) : ExternalResource() {

    override fun before() {
        activityRule.scenario.onActivity {
            it.prepare()
            it.setDivData(testCase)
        }
    }

    override fun after() {
        activityRule.scenario.onActivity { it.cleanup() }
    }
}
