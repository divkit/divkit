package com.yandex.div.test.crossplatform

import android.net.Uri
import com.yandex.div.core.expression.variables.DivVariableController
import com.yandex.div.data.DivParsingEnvironment
import com.yandex.div.data.Variable
import com.yandex.div.internal.variables.name
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div2.DivAction
import com.yandex.div2.DivData
import com.yandex.div2.DivVariable
import org.json.JSONArray
import org.json.JSONObject
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

public class IntegrationTestCase(
    private val name: String,
    private val divData: JSONObject,
    private val actions: List<JSONObject>,
    private val expectedResults: List<ExpectedResult>
) {

    public sealed interface ExpectedResult {

        public class Variable(
            public val name: String,
            public val type: String,
            private val value: Any,
        ) : ExpectedResult {
            public fun matches(expressionResolver: ExpressionResolver): Boolean {
                val actualValue = expressionResolver.getVariable(name)?.getValue()
                return if (type == "array" || type == "dict" || type == "url") {
                    value.toString() == actualValue.toString()
                } else {
                    value == actualValue
                }
            }

            public fun check(expressionResolver: ExpressionResolver) {
                val actualValue = expressionResolver.getVariable(name)?.getValue()
                if (type == "array" || type == "dict" || type == "url") {
                    assertEquals(value.toString(), actualValue.toString())
                } else {
                    assertEquals(value, actualValue)
                }
            }
        }

        public class Errors(private val messages: List<String>) : ExpectedResult {
            public fun check(errors: List<String>) {
                messages.forEach { message ->
                    assertTrue(
                        errors.contains(message),
                        "Expected: <$message> but was: <${errors.toSet().joinToString(", ")}>"
                    )
                }
            }
        }

        public class View(
            public val id: String,
            public val isShown: Boolean,
            public val text: String?,
            public val scopeId: String?,
        ): ExpectedResult {
            public fun check(outerCheck: (View) -> Unit) {
                outerCheck(this)
            }
        }
    }

    public val logger: IntegrationTestLogger = IntegrationTestLogger()
    private val parsingEnvironment = DivParsingEnvironment(logger)

    override fun toString(): String = name

    public fun parseDivData(): DivData? {
        divData.optJSONObject("templates")?.let {
            parsingEnvironment.parseTemplates(it)
        }

        try {
            return DivData(parsingEnvironment, divData.getJSONObject("card"))
        } catch (throwable: Throwable) {
            var isErrorExpected = false
            expectedResults
                .filterIsInstance<ExpectedResult.Errors>()
                .forEach { result ->
                    result.check(logger.messages)
                    isErrorExpected = true
                }

            if (!isErrorExpected) {
                fail("Unexpected parsing error: ${throwable.message}")
            }
        }

        return null
    }

    public fun parseActions(): List<DivAction> {
        return actions.map {
            DivAction(json = it, env = parsingEnvironment)
        }
    }

    /**
     * Declares variables that are used in expected results but no not declared in DivData.
     */
    public fun declareResultVariables(
        variables: List<DivVariable>,
        variableController: DivVariableController
    ) {
        expectedResults
            .filterIsInstance<ExpectedResult.Variable>()
            .forEach { variable ->
                if (!variables.any { it.name == variable.name }) {
                    variableController.declare(createVariable(variable.type, variable.name))
                }
            }
    }

    public fun checkResult(
        expressionResolver: ExpressionResolver,
        checkView: (ExpectedResult.View) -> Unit,
    ) {
        expectedResults.forEach {
            when (it) {
                is ExpectedResult.Errors ->
                    it.check(logger.messages)

                is ExpectedResult.Variable ->
                    it.check(expressionResolver)

                is ExpectedResult.View ->
                    it.check(checkView)
            }
        }
    }

    public val hasExpectedVariables: Boolean
        get() = expectedResults.any { it is ExpectedResult.Variable }

    public fun areExpectedVariablesReady(expressionResolver: ExpressionResolver): Boolean =
        expectedResults
            .filterIsInstance<ExpectedResult.Variable>()
            .all { it.matches(expressionResolver) }
}

private fun createVariable(type: String, name: String): Variable {
    return when (type) {
        "array" -> Variable.ArrayVariable(name, JSONArray())
        "boolean" -> Variable.BooleanVariable(name, false)
        "color" -> Variable.ColorVariable(name, 0)
        "dict" -> Variable.DictVariable(name, JSONObject())
        "integer" -> Variable.IntegerVariable(name, 0)
        "number" -> Variable.DoubleVariable(name, 0.0)
        "string" -> Variable.StringVariable(name, "")
        "url" -> Variable.UrlVariable(name, Uri.EMPTY)
        else -> throw IllegalAccessException("Unknown variable type: $type")
    }
}
