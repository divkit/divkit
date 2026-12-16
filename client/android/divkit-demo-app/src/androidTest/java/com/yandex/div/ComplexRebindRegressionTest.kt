package com.yandex.div

import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.ViewMatchers.hasChildCount
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withClassName
import androidx.test.espresso.matcher.ViewMatchers.withText
import com.yandex.div.core.experiments.Experiment
import com.yandex.div.view.checkNotExist
import com.yandex.div.view.click
import com.yandex.div.view.waitUntilVisible
import com.yandex.divkit.demo.Container
import com.yandex.divkit.regression.ScenarioActivity
import com.yandex.test.rules.ClosePopupsRule
import com.yandex.test.rules.NoAnimationsRule
import org.hamcrest.Matchers.endsWith
import org.hamcrest.Matchers.startsWith
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class ComplexRebindRegressionTest {

    @get:Rule
    val rule: RuleChain = RuleChain.outerRule(NoAnimationsRule()).around(ClosePopupsRule())

    @Test
    fun gridUpdatesAfterNextUndoAndDo() = runScenario(caseId = 204) {
        assertGridChildCount(expectedCount = 4)
        onView(withText("Next")).click()
        assertGridChildCount(expectedCount = 3)
        onView(withText("UnDo")).click()
        assertGridChildCount(expectedCount = 4)
        onView(withText("Do")).click()
        assertGridChildCount(expectedCount = 3)
    }

    @Test
    fun customContainerUpdatesAndRestoresContentAfterNext() = runScenario(caseId = 200) {
        val firstItem = onView(withText(startsWith(FIRST_ITEM_TEXT)))
        val fourthItem = onView(withText("This is div-text item 4"))

        firstItem.waitUntilVisible(withText(FIRST_ITEM_TEXT))
        fourthItem.checkNotExist()

        onView(withText("Next")).click()
        firstItem.waitUntilVisible(withText("$FIRST_ITEM_TEXT.1"))
        fourthItem.waitUntilVisible(isDisplayed())

        onView(withText("Next")).click()
        firstItem.waitUntilVisible(withText(FIRST_ITEM_TEXT))
        fourthItem.checkNotExist()
    }

    private fun assertGridChildCount(expectedCount: Int) {
        onView(withClassName(endsWith(".DivGridLayout")))
            .waitUntilVisible(hasChildCount(expectedCount))
    }

    private fun runScenario(caseId: Int, test: () -> Unit) {
        val preferences = Container.preferences
        val flags = Container.flagPreferenceProvider
        val complexRebind = Experiment.COMPLEX_REBIND_ENABLED
        val originalComplexRebind = flags.getExperimentFlag(complexRebind)
        val originalComposeRenderer = preferences.useComposeRenderer

        try {
            flags.setExperimentFlag(complexRebind, value = true)
            preferences.useComposeRenderer = false
            val intent = Intent(
                ApplicationProvider.getApplicationContext(),
                ScenarioActivity::class.java,
            ).setData(Uri.parse("playground://test?id=$caseId"))
            ActivityScenario.launch<ScenarioActivity>(intent).use {
                onView(withText("Next"))
                    .waitUntilVisible(isDisplayed(), timeoutMillis = SCENARIO_LOAD_TIMEOUT_MILLIS)
                test()
            }
        } finally {
            preferences.useComposeRenderer = originalComposeRenderer
            flags.setExperimentFlag(complexRebind, originalComplexRebind)
        }
    }

    private companion object {
        const val FIRST_ITEM_TEXT = "This is div-text item 1"
        const val SCENARIO_LOAD_TIMEOUT_MILLIS = 30_000L
    }
}
