package com.yandex.div.test.crossplatform

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color

public class IntegrationTestCaseParser(
    private val toVariableValue: (Any) -> Any = { it },
) {

    public fun parseCases(
        fileName: String,
        json: JsonObject,
    ): List<ParsingResult<IntegrationTestCase>> {
        val cases = json.optArray("cases")?.toObjectList() ?: listOf(json)
        return cases
            .filter { it.isForAndroid }
            .mapIndexed { index, jsonObject ->
                try {
                    val testCase = jsonObject.parseTestCase(
                        fileName = fileName,
                        index = index,
                        divData = json.getObject("div_data"),
                    )
                    ParsingResult.Success(testCase)
                } catch (e: Exception) {
                    ParsingResult.Error(fileName = fileName, error = e)
                }
            }
    }

    private fun JsonObject.parseTestCase(
        fileName: String,
        index: Int,
        divData: JsonObject,
    ): IntegrationTestCase {
        val actions = mutableListOf<JsonObject>()
        val expectedResults = mutableListOf<IntegrationTestCase.ExpectedResult>()
        var verificationFound = false

        getArray("steps").toObjectList().forEach { step ->
            when (val type = step.getString("type")) {
                "div_action" -> {
                    if (verificationFound) {
                        throw IllegalArgumentException(
                            "div_action after verification is not supported by the Android integration runner"
                        )
                    }
                    actions.add(step.getObject("action"))
                }

                "verify_variable", "verify_errors", "verify_view" -> {
                    verificationFound = true
                    expectedResults.add(step.parseExpectedResult())
                }

                else -> throw IllegalArgumentException("Unknown integration step type: $type")
            }
        }

        var name = "$fileName Case $index"
        actions.forEach {
            name += ", ${it.getString("log_id")}"
        }

        return IntegrationTestCase(
            name = name,
            divData = divData,
            actions = actions,
            expectedResults = expectedResults
        )
    }

    private fun JsonObject.parseExpectedResult(): IntegrationTestCase.ExpectedResult {
        return when (val type = getString("type")) {
            "verify_variable" -> {
                val value = getObject("value")
                IntegrationTestCase.ExpectedResult.Variable(
                    name = getString("variable_name"),
                    type = value.getString("type"),
                    value = toVariableValue(value.getVariableValue())
                )
            }

            "verify_errors" -> {
                val errors = getArray("errors")
                IntegrationTestCase.ExpectedResult.Errors(
                    List(errors.length()) { errors.getString(it) }
                )
            }

            "verify_view" -> {
                IntegrationTestCase.ExpectedResult.View(
                    id = getString("id"),
                    isShown = optBoolean("shown", true),
                    text = if (has("text")) getString("text") else null,
                    scopeId = if (has("scope_id")) getString("scope_id") else null,
                )
            }

            else -> throw IllegalArgumentException("Unknown expected result type: $type")
        }
    }
}

private fun JsonArray.toObjectList(): List<JsonObject> = List(length(), ::getObject)

private fun JsonObject.getVariableValue(): Any {
    return when (val type = getString("type")) {
        "array" -> getArray("value")
        "boolean" -> get("value")
        "color" -> Color.parse(getString("value"))
        "datetime" -> parseDateTime(getString("value"))
        "dict" -> getObject("value")
        "integer" -> getLong("value")
        "number" -> getDouble("value")
        "string" -> getString("value")
        "url" -> getString("value")
        else -> throw IllegalAccessException("Unknown variable type: $type")
    }
}
