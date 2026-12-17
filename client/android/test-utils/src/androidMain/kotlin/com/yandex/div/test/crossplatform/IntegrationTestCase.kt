package com.yandex.div.test.crossplatform

import com.yandex.div.core.json.JsonObject
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

public class IntegrationTestCase(
    private val name: String,
    private val divData: JsonObject,
    public val actions: List<JsonObject>,
    private val expectedResults: List<ExpectedResult>
) {

    public sealed interface ExpectedResult {

        public class Variable(
            public val name: String,
            public val type: String,
            private val value: Any,
        ) : ExpectedResult {
            public fun matches(getValue: (String) -> Any?): Boolean {
                val actualValue = getValue(name)
                return if (type == "array" || type == "dict" || type == "url") {
                    value.toString() == actualValue.toString()
                } else {
                    value == actualValue
                }
            }

            public fun check(getValue: (String) -> Any?) {
                val actualValue = getValue(name)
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

    override fun toString(): String = name

    public fun <T> parseDivData(parse: (JsonObject?, JsonObject) -> T): T? {
        try {
            return parse(divData.optObject("templates"), divData.getObject("card"))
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

    /** Declares result variables missing from the card. */
    public fun declareResultVariables(
        declaredNames: Collection<String>,
        declare: (type: String, name: String) -> Unit,
    ) {
        expectedResults.filterIsInstance<ExpectedResult.Variable>().forEach { variable ->
            if (variable.name !in declaredNames) {
                declare(variable.type, variable.name)
            }
        }
    }

    public fun checkResult(
        getValue: (String) -> Any?,
        checkView: (ExpectedResult.View) -> Unit,
    ) {
        expectedResults.forEach {
            when (it) {
                is ExpectedResult.Errors ->
                    it.check(logger.messages)

                is ExpectedResult.Variable ->
                    it.check(getValue)

                is ExpectedResult.View ->
                    it.check(checkView)
            }
        }
    }

    public val hasExpectedVariables: Boolean
        get() = expectedResults.any { it is ExpectedResult.Variable }

    public fun areExpectedVariablesReady(getValue: (String) -> Any?): Boolean =
        expectedResults
            .filterIsInstance<ExpectedResult.Variable>()
            .all { it.matches(getValue) }
}
