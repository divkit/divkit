package com.yandex.div

import androidx.test.rule.ActivityTestRule
import com.yandex.div.rule.uiTestRule
import com.yandex.div.steps.testClicks
import com.yandex.divkit.demo.DummyActivity
import org.junit.Rule
import org.junit.Test

class DivTouchInteractivityTest {
    private val activityTestRule = ActivityTestRule(DummyActivity::class.java)

    @get:Rule
    val rule = uiTestRule { activityTestRule }

    @Test
    fun singleTapIsHandled() {
        testClicks {
            activityTestRule.buildContainer()
            click("Button 1 (tap)")

            assert {
                checkShown("Button 1 tapped")
            }
        }
    }
}
