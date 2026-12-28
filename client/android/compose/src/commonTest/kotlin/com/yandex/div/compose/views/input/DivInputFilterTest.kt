package com.yandex.div.compose.views.input

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivInputFilter
import com.yandex.div.model.DivInputFilterExpression
import com.yandex.div.model.DivInputFilterRegex
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.input
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivInputFilterTest : ComposeTestBase() {
    private val reporter = TestReporter()
    private val source = Variable.StringVariable("text", "")
    private val variableController = DivVariableController().apply { declare(source) }
    private val configuration = divConfiguration {
        reporter = this@DivInputFilterTest.reporter
        variableController = this@DivInputFilterTest.variableController
    }
    private val ComposeUiTest.field
        get() = onNode(hasSetTextAction())

    @Test
    fun `regex accepts matching value`() = runComposeUiTest {
        setInputContent(regexFilter("[0-9]+"))

        field.performTextInput("12345")

        field.assertTextEquals("12345")
        assertEquals("12345", source.getValue())
    }

    @Test
    fun `regex rejects non-matching value and keeps previous`() = runComposeUiTest {
        setInputContent(regexFilter("[0-9]+"))
        field.performTextInput("123")

        field.performTextInput("abc")

        field.assertTextEquals("123")
        assertEquals("123", source.getValue())
    }

    @Test
    fun `multiple regexes - all must pass`() = runComposeUiTest {
        setInputContent(regexFilter(".*[0-9].*"), regexFilter(".{3,}"))
        field.performTextInput("ab1")
        field.assertTextEquals("ab1")

        field.performTextReplacement("a1")

        field.assertTextEquals("ab1")
    }

    @Test
    fun `expression true accepts`() = runComposeUiTest {
        setInputContent(expressionFilter(true))

        field.performTextInput("anything")

        field.assertTextEquals("anything")
    }

    @Test
    fun `expression false rejects`() = runComposeUiTest {
        setInputContent(expressionFilter(false))

        field.performTextInput("anything")

        field.assertTextEquals("")
    }

    @Test
    fun `initial value rejected by filter is not shown`() = runComposeUiTest {
        source.set("initial")

        setInputContent(expressionFilter(false))

        field.assertTextEquals("")
        assertEquals("initial", source.getValue())
    }

    @Test
    fun `combined regex and expression - both must pass`() = runComposeUiTest {
        setInputContent(regexFilter("[a-z]+"), expressionFilter(true))
        field.performTextInput("hello")
        field.assertTextEquals("hello")

        field.performTextInput("123")

        field.assertTextEquals("hello")
    }

    @Test
    fun `combined - expression false rejects even if regex matches`() = runComposeUiTest {
        setInputContent(regexFilter("[a-z]+"), expressionFilter(false))

        field.performTextInput("hello")

        field.assertTextEquals("")
    }

    @Test
    fun `external source update applied when matches filter`() = runComposeUiTest {
        setInputContent(regexFilter("[0-9]+"))

        source.set("999")

        field.assertTextEquals("999")
    }

    @Test
    fun `external source update ignored when fails filter`() = runComposeUiTest {
        setInputContent(regexFilter("[0-9]+"))
        field.performTextInput("111")

        source.set("abc")

        field.assertTextEquals("111")
    }

    @Test
    fun `invalid regex pattern reports error and is skipped`() = runComposeUiTest {
        reporter.failOnError = false
        setInputContent(regexFilter("[invalid"))

        field.performTextInput("anything")

        field.assertTextEquals("anything")
        assertEquals("Invalid regex pattern '[invalid'", reporter.lastError)
    }

    @Test
    fun `regex filter rebuilds when pattern variable changes`() = runComposeUiTest {
        val pattern = Variable.StringVariable("pattern", "[0-9]+")
        variableController.declare(pattern)
        setInputContent(
            DivInputFilter.Regex(DivInputFilterRegex(pattern = expression("@{pattern}"))),
        )
        source.set("12345")
        field.assertTextEquals("12345")

        pattern.set("[a-z]+")
        waitForIdle()
        field.assertTextEquals("12345")

        source.set("67890")
        field.assertTextEquals("12345")

        source.set("hello")
        field.assertTextEquals("hello")
    }

    @Test
    fun `expression filter reflects condition variable change`() = runComposeUiTest {
        val allow = Variable.BooleanVariable("allow", true)
        variableController.declare(allow)
        setInputContent(
            DivInputFilter.Expression(
                DivInputFilterExpression(condition = booleanExpression("@{allow}"))
            ),
        )
        source.set("first")
        field.assertTextEquals("first")

        allow.set(false)
        source.set("second")
        field.assertTextEquals("first")

        allow.set(true)
        source.set("third")
        field.assertTextEquals("third")
    }

    private fun regexFilter(pattern: String): DivInputFilter =
        DivInputFilter.Regex(DivInputFilterRegex(pattern = constant(pattern)))

    private fun expressionFilter(condition: Boolean): DivInputFilter =
        DivInputFilter.Expression(DivInputFilterExpression(condition = constant(condition)))

    private fun ComposeUiTest.setInputContent(vararg filters: DivInputFilter) {
        setDivContent(
            configuration = configuration,
            content = input(filters = filters.toList(), textVariable = "text"),
        )
    }
}
