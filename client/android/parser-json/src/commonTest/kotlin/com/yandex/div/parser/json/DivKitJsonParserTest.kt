package com.yandex.div.parser.json

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.DataArray
import com.yandex.div.core.type.DataObject
import com.yandex.div.core.type.Url
import com.yandex.div.evaluable.ScopedStoredValueProvider
import com.yandex.div.model.Div
import com.yandex.div.model.DivActionTyped
import com.yandex.div.model.DivTemplate
import com.yandex.div.model.DivTypedValue
import com.yandex.div.model.DivVariable
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import com.yandex.div.runtime.expression.EvaluationErrorLogger
import com.yandex.div.runtime.expression.ExpressionResolverImpl
import com.yandex.div.runtime.expression.ExpressionScope
import com.yandex.div.runtime.variable.DivVariableController
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import com.yandex.div.evaluable.types.Url as EvaluableUrl

@OptIn(ExperimentalApi::class, InternalApi::class)
class DivKitJsonParserTest {
    @Test
    fun parsesStandaloneActions() {
        val parser = DivKitJsonParser.Builder().build()
        val urlAction = parser.deserializeAction(
            JsonObject("""{"log_id":"open","url":"div-action://set_variable?name=x&value=1"}""")
        )
        assertEquals("open", urlAction.logId?.rawValue)
        assertEquals("div-action://set_variable?name=x&value=1", urlAction.url?.rawValue.toString())

        val typedAction = parser.deserializeAction(JsonObject(
            """{"log_id":"set","typed":{"type":"set_variable","variable_name":"x","value":{"type":"integer","value":1}}}"""
        ))
        val setVariable = assertIs<DivActionTyped.SetVariable>(typedAction.typed).value
        assertEquals("x", setVariable.variableName.rawValue)
        assertEquals(1L, assertIs<DivTypedValue.Integer>(setVariable.value).value.value.rawValue)
    }

    @Test
    fun retainsTemplatesForCardsAndPatches() {
        val parser = DivKitJsonParser.Builder().build()
        val templates = parser.retainTemplates(JsonObject("""
            {
                "subtitle": {"type": "title", "font_size": 18},
                "title": {"type": "text", "${'$'}text": "label"}
            }
        """.trimIndent()))
        assertEquals(setOf("title"), templates.templateDependencies["subtitle"])

        val card = parser.deserializeData(card("""{"type":"subtitle","label":"@{message}"}"""))
        val text = assertIs<Div.Text>(card.states.single().div).value
        assertEquals("@{message}", text.text.rawValue)
        assertEquals(18L, text.fontSize.rawValue)
        val serialized = parser.serializeData(card)
        assertEquals("@{message}", serialized.getArray("states").getObject(0).getObject("div").getString("text"))
        assertEquals(serialized.toString(), parser.serializeData(parser.deserializeData(serialized)).toString())

        val patch = parser.deserializePatch(JsonObject("""
            {"changes": [{"id":"caption","items":[{"type":"subtitle","label":"Next"}]}]}
        """.trimIndent()))
        val serializedPatch = parser.serializePatch(patch)
        val item = serializedPatch.getArray("changes").getObject(0).getArray("items").getObject(0)
        assertEquals("Next", item.getString("text"))
        assertEquals(serializedPatch.toString(), parser.serializePatch(parser.deserializePatch(serializedPatch)).toString())
    }

    @Test
    fun recordsRecoverableErrorsOnTheCard() {
        val errors = mutableListOf<Exception>()
        val parser = DivKitJsonParser.Builder().logger(ParsingErrorLogger { errors.add(it) }).build()
        val data = parser.deserializeData(card("""{"type":"text","text":"Hello","font_size":-1}"""))
        val text = assertIs<Div.Text>(data.states.single().div).value
        assertEquals(12L, text.fontSize.rawValue)
        assertIs<ParsingException>(errors.single())
        assertEquals(errors, data.parsingErrors)
        assertEquals(errors, data.copy().parsingErrors)

        val nextCard = parser.deserializeData(card("""{"type":"text","text":"Hello"}"""))
        assertTrue(nextCard.parsingErrors.orEmpty().isEmpty())
    }

    @Test
    fun parsesVariablesAndTemplatesThroughTheEnvironment() {
        val environment = DivParsingEnvironment(logger = ParsingErrorLogger { throw it })
        val variable = environment.parseVariable(
            JsonObject("""{"type":"string","name":"caption","value":"Hello"}"""),
        )
        val template = environment.parseTemplate(JsonObject("""{"type":"text","text":"Hello"}"""))

        assertEquals("caption", assertIs<DivVariable.Str>(variable).value.name)
        assertIs<DivTemplate.Text>(template)
    }

    @Test
    fun failsWhenRequiredValueIsMissing() {
        val parser = DivKitJsonParser.Builder().build()
        assertFailsWith<ParsingException> {
            parser.deserializeData(card("""{"type":"text"}"""))
        }
    }

    @Test
    fun preservesRelativeAndEmptyActionReferences() {
        val errors = mutableListOf<Exception>()
        val parser = DivKitJsonParser.Builder().logger(ParsingErrorLogger { errors.add(it) }).build()

        for (reference in listOf("details", "")) {
            val data = parser.deserializeData(cardWithAction(reference))
            val text = assertIs<Div.Text>(data.states.single().div).value
            val url = assertIs<Url>(text.actions?.single()?.url?.rawValue)
            assertEquals(reference, url.toString())
            assertEquals("", url.scheme)

            val serialized = parser.serializeData(data)
            val serializedDiv = serialized.getArray("states").getObject(0).getObject("div")
            assertEquals(reference, serializedDiv.getArray("actions").getObject(0).getString("url"))
        }
        assertTrue(errors.isEmpty(), errors.toString())
    }

    @OptIn(InternalApi::class)
    @Test
    fun actionUrlExpressionUsesEmptyReferenceAsFallback() {
        val parser = DivKitJsonParser.Builder().build()
        val data = parser.deserializeData(cardWithAction("@{details_url}"))
        val text = assertIs<Div.Text>(data.states.single().div).value
        val expression = assertIs<MutableExpression<Any, Url>>(text.actions?.single()?.url)
        val convert = assertNotNull(expression.converter)

        assertEquals("", expression.typeHelper.typeDefault.toString())
        assertEquals("details", convert(EvaluableUrl("details")).toString())
    }

    @Test
    fun convertsItemBuilderDataFromDictKeys() {
        val source = DataObject.of(mapOf("a" to 1))
        val parser = DivKitJsonParser.Builder().build()
        val data = parser.deserializeData(card("""
            {
                "type": "container",
                "item_builder": {
                    "data": "@{getDictKeys(getStoredDictValue('source', 'card'))}",
                    "prototypes": [{"div": {"type": "text", "text": "@{it}"}}]
                }
            }
        """.trimIndent()))
        val container = assertIs<Div.Container>(data.states.single().div).value
        val expression = assertNotNull(container.itemBuilder?.data)
        val converted = evaluateWithStoredValues(expression, mapOf("source" to source))

        assertEquals(JsonArray("""["a"]""").asKtxJsonArray(), converted.asKtxJsonArray())
    }

    @Test
    fun convertsNestedDictVariableExpressionToJson() {
        val source = DataObject.of(mapOf(
            "nested" to DataArray.of(listOf(
                DataObject.of(mapOf("large" to 9_007_199_254_740_993L, "flag" to true)),
                null,
                2.5,
                JsonArray("""["existing"]"""),
            )),
            "null_value" to null,
        ))
        val parser = DivKitJsonParser.Builder().build()
        val input = card("""{"type":"text","text":"Hello"}""").modify {
            put("variables", JsonArray("""
                [{"type":"dict","name":"result","value":"@{getStoredDictValue('source', 'card')}"}]
            """.trimIndent()))
        }
        val variable = assertIs<DivVariable.Dict>(parser.deserializeData(input).variables?.single()).value
        val converted = evaluateWithStoredValues(variable.value, mapOf("source" to source))

        val expected = JsonObject("""
            {"nested":[{"large":9007199254740993,"flag":true},null,2.5,["existing"]],"null_value":null}
        """.trimIndent())
        assertEquals(expected.asKtxJsonObject(), converted.asKtxJsonObject())
    }

    @Test
    fun rejectsNonFiniteNumbersInRawJson() {
        val errors = mutableListOf<Exception>()
        val parser = DivKitJsonParser.Builder().logger(ParsingErrorLogger { errors.add(it) }).build()
        val input = JsonObject("""
            {
                "log_id": "non_finite",
                "variables": [
                    {"type": "dict", "name": "bad", "value": {"items": [1e309]}},
                    {"type": "dict", "name": "valid", "value": {"items": [2.5, null, "1e309"]}}
                ],
                "states": [{"state_id": 0, "div": {
                    "type": "container",
                    "item_builder": {
                        "data": [{"value": 1e309}],
                        "prototypes": [{"div": {"type": "text", "text": "Item"}}]
                    }
                }}]
            }
        """.trimIndent())

        val data = parser.deserializeData(input)

        val container = assertIs<Div.Container>(data.states.single().div).value
        assertNull(container.itemBuilder)
        val variable = assertIs<DivVariable.Dict>(data.variables?.single()).value
        assertEquals("valid", variable.name)
        val value = assertIs<JsonObject>(variable.value.rawValue)
        assertEquals(JsonObject("""{"items":[2.5,null,"1e309"]}""").asKtxJsonObject(), value.asKtxJsonObject())
        assertEquals(2, errors.size)
        for (error in errors) {
            assertTrue(generateSequence<Throwable>(error) { it.cause }.any {
                it.message.orEmpty().contains("JSON does not allow non-finite numbers")
            }, error.toString())
        }
        assertEquals(errors, data.parsingErrors)
    }

    @Test
    fun serializesRawJsonWithLegacyNumberValues() {
        val parser = DivKitJsonParser.Builder().build()
        val input = JsonObject("""
            {
                "log_id": "raw_numbers",
                "states": [{"state_id": 0, "div": {"type": "text", "text": "Test"}}],
                "variables": [
                    {"type": "dict", "name": "dict", "value": {"nested": [1e-400, 9007199254740993]}},
                    {"type": "array", "name": "array", "value": [{"number": 9007199254740993.0, "text": "1e-400"}]}
                ]
            }
        """.trimIndent())
        val expectedDict = JsonObject {
            put("nested", JsonArray {
                add(0.0)
                add(9_007_199_254_740_993L)
            })
        }
        val expectedArray = JsonArray {
            add(JsonObject {
                put("number", 9_007_199_254_740_992.0)
                put("text", "1e-400")
            })
        }

        val serialized = parser.serializeData(parser.deserializeData(input)).getArray("variables")

        assertEquals(expectedDict.asKtxJsonObject(), serialized.getObject(0).getObject("value").asKtxJsonObject())
        assertEquals(expectedArray.asKtxJsonArray(), serialized.getObject(1).getArray("value").asKtxJsonArray())
    }

    @Test
    fun preservesLegacyActionQueryValues() {
        val errors = mutableListOf<Exception>()
        val parser = DivKitJsonParser.Builder().logger(ParsingErrorLogger { errors.add(it) }).build()
        val cases = listOf(
            "div-action://set_variable?name=regex&value=[a-zA-Z]%2B" to "[a-zA-Z]+",
            "div-action://set_variable?name=var&value=new value" to "new value",
            "div-action://set_variable?name=raw_input&value=!@%23$%25^&*()" to "!@#$%^",
            "div-action://set_variable?name=var&value=one^two#fragment?value=ignored" to "one^two",
        )
        for ((rawUrl, decodedValue) in cases) {
            assertFailsWith<IllegalArgumentException> { Url.create(rawUrl) }

            val data = parser.deserializeData(cardWithAction(rawUrl))
            val serialized = parser.serializeData(data)
            val serializedDiv = serialized.getArray("states").getObject(0).getObject("div")
            assertEquals(rawUrl, serializedDiv.getArray("actions").getObject(0).optString("url"))

            val reloaded = parser.deserializeData(serialized)
            for (parsed in listOf(data, reloaded)) {
                val text = assertIs<Div.Text>(parsed.states.single().div).value
                val url = assertIs<Url>(text.actions?.single()?.url?.rawValue)
                assertEquals(rawUrl, url.toString())
                assertEquals(decodedValue, url.getQueryParameter("value"))
            }
        }
        assertTrue(errors.isEmpty(), errors.toString())
    }

    @Test
    fun preservesStoredJsonInterpolatedIntoActionQuery() {
        val values = mapOf(
            "stored_set_array_card" to JsonArray("""[true,1,1.0,"typed_card_array"]"""),
            "stored_set_dict_card" to JsonObject(
                """{"boolean":true,"integer":1,"number":1.0,"string":"typed_card_dict"}"""
            ),
        )
        val parser = DivKitJsonParser.Builder().build()
        val cases = listOf(
            Triple(
                "result_array_card",
                "getStoredArrayValue('stored_set_array_card', 'card')",
                """[true,1,1.0,"typed_card_array"]""",
            ),
            Triple(
                "result_dict_card",
                "getStoredDictValue('stored_set_dict_card', 'card')",
                """{"boolean":true,"integer":1,"number":1.0,"string":"typed_card_dict"}""",
            ),
        )

        for ((name, valueExpression, expectedValue) in cases) {
            val actionPrefix = "div-action://set_variable?name=$name&value="
            val data = parser.deserializeData(cardWithAction("$actionPrefix@{$valueExpression}"))
            val text = assertIs<Div.Text>(data.states.single().div).value
            val expression = assertNotNull(text.actions?.single()?.url)
            val url = evaluateWithStoredValues(expression, values)
            assertEquals("$actionPrefix$expectedValue", url.toString())
            assertEquals(expectedValue, url.getQueryParameter("value"))
        }
    }

    @Test
    fun roundTripsRawUrlsAcceptedByTheAndroidParser() {
        val errors = mutableListOf<Exception>()
        val parser = DivKitJsonParser.Builder().logger(ParsingErrorLogger { errors.add(it) }).build()
        val rawUrls = listOf(
            "https://example.com?tags[]=one",
            "https://example.com/some path",
            "div-action://set_variable?name=x&value=salut\u00A0!",
            "div-action://set_variable?name=x&value=100%",
            "https://[fe80::a%25en0]/",
            "data:image/svg+xml,%3Csvg\nwidth='10'/%3E",
            "data:image/svg+xml;utf8,%3Csvg width='10'/%3E",
            "https://example.com:65536/",
            "https://example.com?raw={foo}",
        )
        for (rawUrl in rawUrls) {
            val serialized = parser.serializeData(parser.deserializeData(cardWithAction(rawUrl)))
            val div = serialized.getArray("states").getObject(0).getObject("div")
            assertEquals(rawUrl, div.getArray("actions").getObject(0).getString("url"))
        }
        assertTrue(errors.isEmpty(), errors.toString())
    }

    private fun <T : Any> evaluateWithStoredValues(expression: Expression<T>, values: Map<String, Any>): T =
        ExpressionResolverImpl(
            ExpressionScope(
                DivVariableController().variableSource,
                storedValues = { name, scope -> if (scope == ScopedStoredValueProvider.CARD) values[name] else null },
                logger = EvaluationErrorLogger { throw it },
                reportWarning = { _, message -> error(message) },
            )
        ).use { it.evaluate(expression) }

    private fun cardWithAction(url: String): JsonObject {
        val action = JsonObject.builder().apply {
            put("log_id", "set_value")
            put("url", url)
        }.build()
        return card("""{"type":"text","text":"Hello","actions":[$action]}""")
    }

    private fun card(div: String): JsonObject =
        JsonObject("""{"log_id":"parser_test","states":[{"state_id":0,"div":$div}]}""")
}
