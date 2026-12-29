package com.yandex.div.compose.views.input

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.LocalComponentTestBase
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.DivInputValidator
import com.yandex.div.model.DivInputValidatorExpression
import com.yandex.div.model.DivInputValidatorRegex
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.variable.Variable
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, InternalApi::class)
class DivInputValidatorTest : LocalComponentTestBase() {
    @Test
    fun `regex validator sets true for matching text`() = runComposeUiTest {
        val resultVar = declareBoolean("is_valid", false)

        validate(listOf(regexValidator("[a-z]+", "is_valid")), "hello")

        assertEquals(true, resultVar.getValue())
    }

    @Test
    fun `regex validator sets false for non-matching text`() = runComposeUiTest {
        val resultVar = declareBoolean("is_valid", true)

        validate(listOf(regexValidator("[a-z]+", "is_valid")), "123")

        assertEquals(false, resultVar.getValue())
    }

    @Test
    fun `regex validator allows empty when allowEmpty is true`() = runComposeUiTest {
        val resultVar = declareBoolean("is_valid", false)

        validate(listOf(regexValidator("[a-z]+", "is_valid", allowEmpty = true)), "")

        assertEquals(true, resultVar.getValue())
    }

    @Test
    fun `regex validator rejects empty when allowEmpty is false`() = runComposeUiTest {
        val resultVar = declareBoolean("is_valid", true)

        validate(listOf(regexValidator("[a-z]+", "is_valid", allowEmpty = false)), "")

        assertEquals(false, resultVar.getValue())
    }

    @Test
    fun `expression validator sets true when condition is true`() = runComposeUiTest {
        val resultVar = declareBoolean("is_valid", false)

        validate(listOf(expressionValidator(condition = true, "is_valid")), "anything")

        assertEquals(true, resultVar.getValue())
    }

    @Test
    fun `expression validator sets false when condition is false`() = runComposeUiTest {
        val resultVar = declareBoolean("is_valid", true)

        validate(listOf(expressionValidator(condition = false, "is_valid")), "anything")

        assertEquals(false, resultVar.getValue())
    }

    @Test
    fun `expression validator allows empty when allowEmpty is true`() = runComposeUiTest {
        val resultVar = declareBoolean("is_valid", false)

        validate(listOf(expressionValidator(condition = false, "is_valid", allowEmpty = true)), "")

        assertEquals(true, resultVar.getValue())
    }

    @Test
    fun `expression validator with allowEmpty false uses condition for empty input`() = runComposeUiTest {
        val resultVar = declareBoolean("is_valid", true)

        validate(listOf(expressionValidator(condition = false, "is_valid", allowEmpty = false)), "")

        assertEquals(false, resultVar.getValue())
    }

    @Test
    fun `expression validator with allowEmpty false accepts empty when condition is true`() = runComposeUiTest {
        val resultVar = declareBoolean("is_valid", false)

        validate(listOf(expressionValidator(condition = true, "is_valid", allowEmpty = false)), "")

        assertEquals(true, resultVar.getValue())
    }

    @Test
    fun `multiple validators write to separate variables`() = runComposeUiTest {
        val regexResult = declareBoolean("regex_valid", false)
        val exprResult = declareBoolean("expr_valid", false)

        validate(
            listOf(
                regexValidator("[a-z]+", "regex_valid"),
                expressionValidator(condition = true, "expr_valid"),
            ),
            "hello"
        )

        assertEquals(true, regexResult.getValue())
        assertEquals(true, exprResult.getValue())
    }

    @Test
    fun `validator updates when text changes`() = runComposeUiTest {
        val resultVar = declareBoolean("is_valid", false)
        val validators = listOf(regexValidator("[a-z]+", "is_valid"))
        val text = mutableStateOf("hello")

        setContentWithLocalComponent { validators.validate(text.value) }
        assertEquals(true, resultVar.getValue())

        text.value = "123"
        waitForIdle()
        assertEquals(false, resultVar.getValue())

        text.value = "abc"
        waitForIdle()
        assertEquals(true, resultVar.getValue())
    }

    @Test
    fun `invalid regex reports error and defaults to true`() = runComposeUiTest {
        reporter.failOnError = false
        val resultVar = declareBoolean("is_valid", false)

        validate(listOf(regexValidator("[invalid", "is_valid")), "anything")

        assertEquals(true, resultVar.getValue())
        assertEquals("Invalid regex pattern '[invalid'", reporter.lastError)
    }

    @Test
    fun `validator silently skips when variable is missing and reports a single error`() = runComposeUiTest {
        reporter.failOnError = false

        validate(listOf(regexValidator("[a-z]+", "missing_var")), "hello")

        assertEquals(listOf("Variable 'missing_var' is missing."), reporter.errors)
    }

    @Test
    fun `validator silently skips when variable is not boolean and reports a single error`() = runComposeUiTest {
        reporter.failOnError = false
        variableController.declare(Variable.StringVariable("is_valid", "true"))

        validate(listOf(regexValidator("[a-z]+", "is_valid")), "hello")

        assertEquals(listOf("variable [is_valid] is not a boolean variable"), reporter.errors)
    }

    private fun ComposeUiTest.validate(validators: List<DivInputValidator>, text: String) {
        setContentWithLocalComponent { validators.validate(text) }
    }

    private fun declareBoolean(name: String, defaultValue: Boolean): Variable.BooleanVariable {
        val variable = Variable.BooleanVariable(name, defaultValue)
        variableController.declare(variable)
        return variable
    }

    private fun regexValidator(
        pattern: String,
        variable: String,
        allowEmpty: Boolean = false,
    ) = DivInputValidator.Regex(
        DivInputValidatorRegex(
            pattern = Expression.constant(pattern),
            variable = variable,
            labelId = Expression.constant("label"),
            allowEmpty = Expression.constant(allowEmpty),
        )
    )

    private fun expressionValidator(
        condition: Boolean,
        variable: String,
        allowEmpty: Boolean = false,
    ) = DivInputValidator.Expression(
        DivInputValidatorExpression(
            condition = Expression.constant(condition),
            variable = variable,
            labelId = Expression.constant("label"),
            allowEmpty = Expression.constant(allowEmpty),
        )
    )
}
