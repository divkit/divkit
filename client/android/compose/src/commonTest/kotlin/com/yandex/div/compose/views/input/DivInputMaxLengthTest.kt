package com.yandex.div.compose.views.input

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivInputFilter
import com.yandex.div.model.DivInputFilterRegex
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.input
import com.yandex.div.test.model.intExpression
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivInputMaxLengthTest : ComposeTestBase() {
    private val source = Variable.StringVariable("text", "")
    private val variableController = DivVariableController()
    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = this@DivInputMaxLengthTest.variableController
    }
    private val ComposeUiTest.field
        get() = onNode(hasSetTextAction())

    @Test
    fun `text is unrestricted when max length is absent`() = runComposeUiTest {
        setInputContent()

        field.performTextInput("abcdef")

        field.assertTextEquals("abcdef")
    }

    @Test
    fun `paste is clipped to max length`() = runComposeUiTest {
        setInputContent(maxLength = constant(3L))

        field.performTextInput("abcdef")

        field.assertTextEquals("abc")
        assertEquals("abc", source.getValue())
    }

    @Test
    fun `middle insertion preserves text after cursor`() = runComposeUiTest {
        source.set("abcd")
        setInputContent(maxLength = constant(6L))
        field.performTextInputSelection(TextRange(2))

        field.performTextInput("WXYZ")

        field.assertTextEquals("abWXcd")
    }

    @Test
    fun `selection replacement uses available length`() = runComposeUiTest {
        source.set("abcdef")
        setInputContent(maxLength = constant(6L))
        field.performTextInputSelection(TextRange(2, 4))

        field.performTextInput("WXYZ")

        field.assertTextEquals("abWXef")
    }

    @Test
    fun `reversed selection replacement uses available length`() = runComposeUiTest {
        source.set("abcdef")
        setInputContent(maxLength = constant(6L))
        field.performTextInputSelection(TextRange(4, 2))

        field.performTextInput("WXYZ")

        field.assertTextEquals("abWXef")
    }

    @Test
    fun `whole text replacement is clipped`() = runComposeUiTest {
        source.set("abc")
        setInputContent(maxLength = constant(3L))

        field.performTextReplacement("WXYZ")

        field.assertTextEquals("WXY")
    }

    @Test
    fun `whole text replacement does not preserve a matching suffix`() = runComposeUiTest {
        source.set("abc")
        setInputContent(maxLength = constant(3L))
        field.performTextInputSelection(TextRange(1))

        field.performTextReplacement("abXYc")

        field.assertTextEquals("abX")
    }

    @Test
    fun `whole text replacement at start does not preserve old text`() = runComposeUiTest {
        source.set("abc")
        setInputContent(maxLength = constant(4L))
        field.performTextInputSelection(TextRange(0))

        field.performTextReplacement("WXYZabc")

        field.assertTextEquals("WXYZ")
        assertEquals("WXYZ", source.getValue())
    }

    @Test
    fun `cutoff does not split a surrogate pair`() = runComposeUiTest {
        setInputContent(maxLength = constant(2L))

        field.performTextInput("a🙂b")

        field.assertTextEquals("a")
    }

    @Test
    fun `initial text is clipped without changing source`() = runComposeUiTest {
        source.set("abcdef")

        setInputContent(maxLength = constant(3L))

        field.assertTextEquals("abc")
        assertEquals("abcdef", source.getValue())
    }

    @Test
    fun `external text is clipped without changing source`() = runComposeUiTest {
        setInputContent(maxLength = constant(3L))

        source.set("abcdef")

        field.assertTextEquals("abc")
        assertEquals("abcdef", source.getValue())
    }

    @Test
    fun `external text with unchanged display preserves cursor`() = runComposeUiTest {
        source.set("abc")
        setInputContent(maxLength = constant(3L))
        field.performTextInputSelection(TextRange(1))

        source.set("abcdef")

        field.assertTextEquals("abc")
        field.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(1)),
        )
        assertEquals("abcdef", source.getValue())
    }

    @Test
    fun `external text with unchanged display preserves selection`() = runComposeUiTest {
        source.set("abcdef")
        setInputContent(maxLength = constant(3L))
        field.performTextInputSelection(TextRange(1, 2))

        source.set("abcxyz")

        field.assertTextEquals("abc")
        field.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(1, 2)),
        )
        assertEquals("abcxyz", source.getValue())
    }

    @Test
    fun `moving cursor keeps oversized source unchanged`() = runComposeUiTest {
        source.set("abcdef")
        setInputContent(maxLength = constant(3L))

        field.performTextInputSelection(TextRange(1))

        assertEquals("abcdef", source.getValue())
    }

    @Test
    fun `replacing displayed text with equal content keeps oversized source`() = runComposeUiTest {
        source.set("abcdef")
        setInputContent(maxLength = constant(3L))

        field.performTextReplacement("abc")

        field.assertTextEquals("abc")
        assertEquals("abcdef", source.getValue())
    }

    @Test
    fun `rejected insertion keeps oversized source unchanged`() = runComposeUiTest {
        source.set("abcdef")
        setInputContent(maxLength = constant(3L))

        field.performTextInput("X")

        field.assertTextEquals("abc")
        assertEquals("abcdef", source.getValue())
    }

    @Test
    fun `rejected repeated character insertion keeps cursor`() = runComposeUiTest {
        source.set("aaa")
        setInputContent(maxLength = constant(3L))
        field.performTextInputSelection(TextRange(1))

        field.performTextInput("a")

        field.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(1)),
        )
    }

    @Test
    fun `decreasing max length preserves current text and cursor`() = runComposeUiTest {
        val limit = Variable.IntegerVariable("limit", 6)
        variableController.declare(limit)
        source.set("abcdef")
        setInputContent(maxLength = intExpression("@{limit}"))
        field.performTextInputSelection(TextRange(2))

        limit.set(3)

        field.assertTextEquals("abcdef")
        field.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(2)),
        )
    }

    @Test
    fun `next replacement uses decreased max length`() = runComposeUiTest {
        val limit = Variable.IntegerVariable("limit", 6)
        variableController.declare(limit)
        source.set("abcdef")
        setInputContent(maxLength = intExpression("@{limit}"))
        limit.set(4)
        field.performTextInputSelection(TextRange(2, 5))

        field.performTextInput("XYZ")

        field.assertTextEquals("abXf")
    }

    @Test
    fun `whole text replacement uses decreased max length at end cursor`() = runComposeUiTest {
        val limit = Variable.IntegerVariable("limit", 6)
        variableController.declare(limit)
        source.set("abcdef")
        setInputContent(maxLength = intExpression("@{limit}"))
        limit.set(3)
        field.performTextInputSelection(TextRange(6))

        field.performTextReplacement("abcdefX")

        field.assertTextEquals("abc")
    }

    @Test
    fun `append preserves existing text after decreasing max length`() = runComposeUiTest {
        val limit = Variable.IntegerVariable("limit", 6)
        variableController.declare(limit)
        source.set("abcdef")
        setInputContent(maxLength = intExpression("@{limit}"))
        limit.set(3)
        field.performTextInputSelection(TextRange(6))

        field.performTextInput("X")

        field.assertTextEquals("abcdef")
    }

    @Test
    fun `deletion is allowed while text exceeds decreased limit`() = runComposeUiTest {
        val limit = Variable.IntegerVariable("limit", 6)
        variableController.declare(limit)
        source.set("abcdef")
        setInputContent(maxLength = intExpression("@{limit}"))
        limit.set(3)
        field.performTextInputSelection(TextRange(1, 2))

        field.performTextInput("")

        field.assertTextEquals("acdef")
    }

    @Test
    fun `increased max length allows more input`() = runComposeUiTest {
        val limit = Variable.IntegerVariable("limit", 2)
        variableController.declare(limit)
        source.set("ab")
        setInputContent(maxLength = intExpression("@{limit}"))
        limit.set(6)

        field.performTextInput("cdef")

        field.assertTextEquals("abcdef")
    }

    @Test
    fun `user input is clipped before regex validation`() = runComposeUiTest {
        setInputContent(maxLength = constant(3L), pattern = constant("[a-z]{3}"))

        field.performTextInput("abcdef")

        field.assertTextEquals("abc")
    }

    @Test
    fun `external text is validated before clipping`() = runComposeUiTest {
        setInputContent(maxLength = constant(3L), pattern = constant("[a-z]{4,}"))

        source.set("abcdef")

        field.assertTextEquals("abc")
        assertEquals("abcdef", source.getValue())
    }

    @Test
    fun `selection change does not validate clipped display`() = runComposeUiTest {
        source.set("abcdef")
        setInputContent(maxLength = constant(3L), pattern = constant("[a-z]{4,}"))

        field.performTextInputSelection(TextRange(1))

        field.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(1)),
        )
    }

    @Test
    fun `source observer normalization is reflected in display`() = runComposeUiTest {
        source.set("AB")
        source.addObserver { variable ->
            val value = variable.getValue().toString().uppercase()
            if (variable.getValue() != value) variable.set(value)
        }
        setInputContent(maxLength = constant(4L))

        field.performTextInput("c")

        field.assertTextEquals("ABC")
        assertEquals("ABC", source.getValue())
    }

    @Test
    fun `filter change applies a previously rejected external value`() = runComposeUiTest {
        val pattern = Variable.StringVariable("pattern", "[0-9]+")
        variableController.declare(pattern)
        source.set("123")
        setInputContent(maxLength = constant(3L), pattern = expression("@{pattern}"))
        source.set("abcdef")
        waitForIdle()

        pattern.set("[a-z]+")

        field.assertTextEquals("abc")
        assertEquals("abcdef", source.getValue())
    }

    @Test
    fun `external text uses a limit changed in the same update`() = runComposeUiTest {
        val limit = Variable.IntegerVariable("limit", 3)
        variableController.declare(limit)
        setInputContent(maxLength = intExpression("@{limit}"))

        runOnIdle {
            limit.set(5)
            source.set("abcdef")
        }

        field.assertTextEquals("abcde")
    }

    @Test
    fun `external text uses a filter changed in the same update`() = runComposeUiTest {
        val pattern = Variable.StringVariable("pattern", "[0-9]+")
        variableController.declare(pattern)
        source.set("123")
        setInputContent(maxLength = constant(3L), pattern = expression("@{pattern}"))

        runOnIdle {
            pattern.set("[a-z]+")
            source.set("abcdef")
        }

        field.assertTextEquals("abc")
    }

    @Test
    fun `external text uses a limit decreased after it in the same update`() = runComposeUiTest {
        val limit = Variable.IntegerVariable("limit", 5)
        variableController.declare(limit)
        setInputContent(maxLength = intExpression("@{limit}"))

        runOnIdle {
            source.set("abcdef")
            limit.set(3)
        }

        field.assertTextEquals("abc")
    }

    @Test
    fun `source observer can restore the preceding value`() = runComposeUiTest {
        source.set("AB")
        source.addObserver { variable ->
            if (variable.getValue() != "AB") variable.set("AB")
        }
        setInputContent(maxLength = constant(4L))

        field.performTextInput("c")

        field.assertTextEquals("AB")
        assertEquals("AB", source.getValue())
    }

    @Test
    fun `filter update does not reclip text after decreasing limit`() = runComposeUiTest {
        val limit = Variable.IntegerVariable("limit", 6)
        val pattern = Variable.StringVariable("pattern", "[a-z]+")
        variableController.declare(limit, pattern)
        source.set("abcdef")
        setInputContent(maxLength = intExpression("@{limit}"), pattern = expression("@{pattern}"))
        limit.set(3)
        waitForIdle()

        pattern.set(".*")

        field.assertTextEquals("abcdef")
    }

    @Test
    fun `filter update does not expand text after increasing limit`() = runComposeUiTest {
        val limit = Variable.IntegerVariable("limit", 3)
        val pattern = Variable.StringVariable("pattern", "[a-z]+")
        variableController.declare(limit, pattern)
        source.set("abcdef")
        setInputContent(maxLength = intExpression("@{limit}"), pattern = expression("@{pattern}"))
        limit.set(6)
        waitForIdle()

        pattern.set(".*")

        field.assertTextEquals("abc")
    }

    private fun ComposeUiTest.setInputContent(
        maxLength: Expression<Long>? = null,
        pattern: Expression<String>? = null,
    ) {
        variableController.declare(source)
        setDivContent(
            configuration = configuration,
            content = input(
                filters = pattern?.let {
                    listOf(DivInputFilter.Regex(DivInputFilterRegex(pattern = it)))
                },
                maxLength = maxLength,
                textVariable = "text",
            ),
        )
    }
}
