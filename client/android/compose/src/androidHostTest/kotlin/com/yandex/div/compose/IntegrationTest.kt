package com.yandex.div.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import com.yandex.div.compose.video.DivVideoPlayerFactory
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.parser.json.DivKitJsonParser
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.runtime.variable.name
import com.yandex.div.test.crossplatform.IntegrationTestCase
import com.yandex.div.test.crossplatform.IntegrationTestCaseParser
import com.yandex.div.test.crossplatform.IntegrationTestLogger
import com.yandex.div.test.crossplatform.ParsingResult
import com.yandex.div.test.crossplatform.ParsingUtils
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import kotlin.test.Test

@RunWith(ParameterizedRobolectricTestRunner::class)
class IntegrationTest(testCaseParsingResult: ParsingResult<IntegrationTestCase>) {

    private val testCase = testCaseParsingResult.getOrThrow()

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun run() {
        val parser = DivKitJsonParser.Builder().logger(testCase.logger::logError).build()
        val divData = testCase.parseDivData { templates, card ->
            templates?.let { parser.retainTemplates(it) }
            parser.deserializeData(card)
        } ?: return

        val variableController = DivVariableController()
        val divContext = DivContext(
            baseContext = getApplicationContext(),
            configuration = divConfiguration {
                reporter = Reporter(testCase.logger)
                playerFactory = DivVideoPlayerFactory { IntegrationVideoPlayer() }
                this.variableController = variableController
            }
        )

        testCase.declareResultVariables(divData.variables.orEmpty().map { it.name }) { type, name ->
            variableController.declare(createVariable(type, name))
        }

        rule.setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                DivView(data = divData)
            }
        }

        testCase.actions.forEach {
            divContext.debugFeatures.performAction(data = divData, action = parser.deserializeAction(it))
        }
        // State changes trigger local actions during recomposition; wait for them before checking results.
        rule.waitForIdle()

        val source = checkNotNull(divContext.debugFeatures.getVariableSource(divData))
        testCase.checkResult(
            getValue = { source.getMutableVariable(it)?.getValue() },
            checkView = ::checkView
        )
    }

    private fun checkView(view: IntegrationTestCase.ExpectedResult.View) {
        val idMatcher = hasTestTag(view.id)
        val scopeMatcher = view.scopeId?.let { hasAnyAncestor(hasTestTag(it)) }
        val textMatcher = view.text?.let { hasTextExactly(it) }
        val element = when {
            scopeMatcher != null && textMatcher != null -> idMatcher and textMatcher and scopeMatcher
            scopeMatcher != null -> idMatcher and scopeMatcher
            textMatcher != null -> idMatcher and textMatcher
            else -> idMatcher
        }
        rule.onNode(element).checkVisibility(view.isShown)
    }

    private fun SemanticsNodeInteraction.checkVisibility(isShown: Boolean) =
        if (isShown) assertIsDisplayed() else assertDoesNotExist()

    companion object {
        // Store parsed test cases to prevent multiple parsing by
        // ParameterizedRobolectricTestRunner
        private val cases: List<ParsingResult<IntegrationTestCase>> = run {
            val parser = IntegrationTestCaseParser()
            ParsingUtils.parseJsonFiles("integration_test_data") { file, json ->
                if (ignoredFiles.contains(file.name)) {
                    emptyList()
                } else {
                    parser.parseCases(file.name, json)
                }
            }
        }

        @JvmStatic
        @Suppress("unused")
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun cases() = cases
    }
}

private class Reporter(private val logger: IntegrationTestLogger) : DivReporter() {
    override fun reportError(message: String) {
        logger.logError(Exception(message))
    }

    override fun reportError(e: Exception) {
        logger.logError(e)
    }
}

private val ignoredFiles = listOf(
    "action_before_bind.json",
    "action_same_id_in_states.json",
    "layout-provider-shared-variable.json",
    "local-triggers-tabs.json",
    "no_scope_duplicate_instance_errors.json",
    "no_scope_missing_instance_errors.json",
    "scope_missing_unique_instance_error_and_fallback.json",
    "set_stored_value_scope.json",
    "submit_scope.json",
    "tooltip_scope.json",
    "wrap_content_constraints_warning.json",
)

private fun createVariable(type: String, name: String): Variable {
    return when (type) {
        "array" -> Variable.ArrayVariable(name, JsonArray {})
        "boolean" -> Variable.BooleanVariable(name, false)
        "color" -> Variable.ColorVariable(name, Color.create(0))
        "dict" -> Variable.DictVariable(name, JsonObject {})
        "integer" -> Variable.IntegerVariable(name, 0)
        "number" -> Variable.DoubleVariable(name, 0.0)
        "string" -> Variable.StringVariable(name, "")
        "url" -> Variable.UrlVariable(name, Url.absolute("empty://"))
        else -> throw IllegalAccessException("Unknown variable type: $type")
    }
}
