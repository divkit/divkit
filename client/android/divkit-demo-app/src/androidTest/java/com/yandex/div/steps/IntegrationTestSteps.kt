package com.yandex.div.steps

import android.net.Uri
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.IdlingPolicies
import androidx.test.espresso.ViewInteraction
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import androidx.test.espresso.matcher.ViewMatchers.withTagValue
import androidx.test.espresso.matcher.ViewMatchers.withText
import com.yandex.div.DivDataTag
import com.yandex.div.core.Div2Context
import com.yandex.div.core.DivConfiguration
import com.yandex.div.core.DivErrorsReporter
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.asOrgJsonArray
import com.yandex.div.core.json.asOrgJsonObject
import com.yandex.div.core.view2.Div2View
import com.yandex.div.data.DivParsingEnvironment
import com.yandex.div.data.Variable
import com.yandex.div.glide.GlideDivImageLoader
import com.yandex.div.internal.variables.name
import com.yandex.div.test.crossplatform.IntegrationTestCase
import com.yandex.div.test.crossplatform.IntegrationTestLogger
import com.yandex.div.utils.contentView
import com.yandex.div.video.m3.ExoDivPlayerFactory
import com.yandex.div.view.ViewAssertions.notExistOrDisplayed
import com.yandex.div.view.checkIsDisplayed
import com.yandex.div2.DivAction
import com.yandex.div2.DivData
import com.yandex.test.idling.SimpleIdlingResource
import com.yandex.test.idling.waitForIdlingResource
import com.yandex.test.util.Report.step
import com.yandex.test.util.StepsDsl
import com.yandex.test.util.performOnMain
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.equalTo
import java.util.concurrent.TimeUnit

internal fun integration(
    case: IntegrationTestCase,
    scenario: ActivityScenario<*>,
    block: IntegrationTestSteps.() -> Unit
) = block(IntegrationTestSteps(case, scenario))

@StepsDsl
class IntegrationTestSteps(private val case: IntegrationTestCase, private val scenario: ActivityScenario<*>) {

    private lateinit var divView: Div2View

    private val environment = DivParsingEnvironment({ case.logger.logError(it) })

    init {
        case.parseDivData { templates, card ->
            // Each case needs its own mutable arrays and dictionaries in the View renderer.
            templates?.let { environment.parseTemplates(it.asOrgJsonObject()) }
            DivData(environment, card.asOrgJsonObject())
        }?.let {
            setupTestData(it)
        }
    }

    private fun setupTestData(data: DivData) {
        val actions = case.actions.map { DivAction(environment, it.asOrgJsonObject()) }

        scenario.onActivity {
            val config = DivConfiguration.Builder(GlideDivImageLoader(it))
                .divErrorsReporter(ErrorReporter(case.logger))
                .divPlayerFactory(ExoDivPlayerFactory(it))
                .build()
            val context = Div2Context(it, config)

            case.declareResultVariables(data.variables.orEmpty().map { it.name }) { type, name ->
                context.divVariableController.declare(createVariable(type, name))
            }

            divView = Div2View(context)
            divView.setData(data, DivDataTag("div2"))
            actions.forEach { divView.handleAction(it) }
            (it.contentView as ViewGroup).addView(divView, MATCH_PARENT, MATCH_PARENT)
        }
        Espresso.onIdle()
    }

    fun checkResult(): Unit = step("Check expected result") {
        if (case.hasExpectedVariables) {
            waitForExpectedVariables()
        }
        val resolver = performOnMain { divView.expressionResolver }
        case.checkResult({ resolver.getVariable(it)?.getValue() }, ::checkView)
    }

    private fun waitForExpectedVariables() {
        val previousPolicy = IdlingPolicies.getDynamicIdlingResourceErrorPolicy()
        IdlingPolicies.setIdlingResourceTimeout(VARIABLE_WAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        try {
            waitForIdlingResource(object : SimpleIdlingResource(
                pollingIntervalMillis = VARIABLE_POLLING_INTERVAL_MS,
                description = "Integration test expected variables",
            ) {
                override fun checkIdle() = performOnMain {
                    case.areExpectedVariablesReady { divView.expressionResolver.getVariable(it)?.getValue() }
                }
            })
        } finally {
            IdlingPolicies.setIdlingResourceTimeout(previousPolicy.idleTimeout, previousPolicy.idleTimeoutUnit)
        }
    }

    private fun checkView(view: IntegrationTestCase.ExpectedResult.View) {
        val idMatcher = view.id.toIdMatcher()
        val scopeMatcher = view.scopeId?.let { isDescendantOfA(it.toIdMatcher()) }
        val textMatcher = view.text?.let { withText(it) }
        val element = when {
            scopeMatcher != null && textMatcher != null -> allOf(scopeMatcher, idMatcher, textMatcher)
            scopeMatcher != null -> allOf(scopeMatcher, idMatcher)
            textMatcher != null -> allOf(idMatcher, textMatcher)
            else -> idMatcher
        }
        onView(element).checkVisibility(view.isShown)
    }

    private fun String.toIdMatcher() = withTagValue(equalTo(this))

    private fun ViewInteraction.checkVisibility(isShown: Boolean) =
        if (isShown) checkIsDisplayed() else check(notExistOrDisplayed())

    private class ErrorReporter(private val logger: IntegrationTestLogger) : DivErrorsReporter {

        override fun onRuntimeError(divData: DivData?, divDataTag: DivDataTag, error: Throwable) =
            logger.logErrorDirectly(error)

        override fun onWarning(divData: DivData?, divDataTag: DivDataTag, warning: Throwable) =
            logger.logErrorDirectly(warning)
    }

    private companion object {
        const val VARIABLE_POLLING_INTERVAL_MS = 100L
        const val VARIABLE_WAIT_TIMEOUT_SECONDS = 3L
    }
}

private fun createVariable(type: String, name: String): Variable {
    return when (type) {
        "array" -> Variable.ArrayVariable(name, JsonArray().asOrgJsonArray())
        "boolean" -> Variable.BooleanVariable(name, false)
        "color" -> Variable.ColorVariable(name, 0)
        "dict" -> Variable.DictVariable(name, JsonObject().asOrgJsonObject())
        "integer" -> Variable.IntegerVariable(name, 0)
        "number" -> Variable.DoubleVariable(name, 0.0)
        "string" -> Variable.StringVariable(name, "")
        "url" -> Variable.UrlVariable(name, Uri.EMPTY)
        else -> throw IllegalAccessException("Unknown variable type: $type")
    }
}
