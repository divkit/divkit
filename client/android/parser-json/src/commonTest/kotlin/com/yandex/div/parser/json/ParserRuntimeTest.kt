package com.yandex.div.parser.json

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.evaluable.types.createForExpression
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivBackground
import com.yandex.div.model.DivText
import com.yandex.div.model.DivVariable
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.value.ANY_TO_URL
import com.yandex.div.model.value.TYPE_HELPER_STRING
import com.yandex.div.model.value.TYPE_HELPER_URL
import com.yandex.div.model.value.ValueValidator
import com.yandex.div.model.value.alwaysValid
import com.yandex.div.model.value.json.ANY_TO_URL_REFERENCE
import com.yandex.div.model.value.json.TYPE_HELPER_URL_REFERENCE
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.parser.json.context.ParsingContext
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import com.yandex.div.parser.json.template.TemplateProvider
import com.yandex.div.runtime.expression.EvaluationErrorLogger
import com.yandex.div.runtime.expression.ExpressionResolverImpl
import com.yandex.div.runtime.expression.ExpressionScope
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.PropertyVariableExecutor
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.runtime.variable.VariableMutationException
import com.yandex.div.runtime.variable.toVariable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import com.yandex.div.model.UrlVariable as ModelUrlVariable

@OptIn(ExperimentalApi::class, ExperimentalCoroutinesApi::class, InternalApi::class)
class ParserRuntimeTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun reportsDeferredLiteralErrorToParserLoggerOnce() {
        val parserErrors = mutableListOf<Exception>()
        val resolverErrors = mutableListOf<Exception>()
        val parser = DivKitJsonParser.Builder().logger { parserErrors.add(it) }.build()
        val data = parser.deserializeData(JsonObject("""
            {"log_id":"literal_error","states":[{"state_id":0,"div":{"type":"text","text":"broken\\"}}]}
        """.trimIndent()))
        val text = assertIs<Div.Text>(data.states.single().div).value.text
        val scope = ExpressionScope(
            DivVariableController().variableSource,
            logger = EvaluationErrorLogger { resolverErrors.add(it) },
        )

        assertTrue(parserErrors.isEmpty())
        ExpressionResolverImpl(scope).use { resolver ->
            repeat(2) { assertEquals("", text.evaluate(resolver)) }
        }
        assertEquals(1, parserErrors.size)
        assertEquals(parserErrors, data.parsingErrors)
        assertTrue(resolverErrors.isEmpty())
    }

    @Test
    fun reportsMutableEvaluationErrorToParserAndResolverLoggers() {
        val parserErrors = mutableListOf<Exception>()
        val resolverErrors = mutableListOf<Exception>()
        val parser = DivKitJsonParser.Builder().logger { parserErrors.add(it) }.build()
        val data = parser.deserializeData(JsonObject("""
            {"log_id":"expression_error","states":[{"state_id":0,"div":{"type":"text","text":"@{missing}"}}]}
        """.trimIndent()))
        val text = assertIs<Div.Text>(data.states.single().div).value.text
        val scope = ExpressionScope(
            DivVariableController().variableSource,
            logger = EvaluationErrorLogger { resolverErrors.add(it) },
        )

        assertTrue(parserErrors.isEmpty())
        ExpressionResolverImpl(scope).use { resolver ->
            assertEquals("", text.evaluate(resolver))
        }
        assertEquals(1, parserErrors.size)
        assertEquals(parserErrors, resolverErrors)
        assertEquals(parserErrors, data.parsingErrors)
    }

    @Test
    fun reportsEvaluatedListValidationErrorToParserLogger() {
        val parserErrors = mutableListOf<Exception>()
        val resolverErrors = mutableListOf<Exception>()
        val parser = DivKitJsonParser.Builder().logger { parserErrors.add(it) }.build()
        val data = parser.deserializeData(JsonObject("""
            {"log_id":"list_error","states":[{"state_id":0,"div":{
                "type":"text","text":"Test","background":[{"type":"gradient","colors":["@{base_color}"]}]
            }}]}
        """.trimIndent()))
        val text = assertIs<Div.Text>(data.states.single().div).value
        val gradient = assertIs<DivBackground.LinearGradient>(text.background?.single()).value
        val colors = assertNotNull(gradient.colors)
        val controller = DivVariableController()
        controller.declare(Variable.ColorVariable("base_color", Color.parse("#ff0000")))
        val scope = ExpressionScope(controller.variableSource, logger = EvaluationErrorLogger { resolverErrors.add(it) })

        ExpressionResolverImpl(scope).use { resolver ->
            val error = assertFailsWith<RuntimeException> { colors.evaluate(resolver) }
            assertEquals(listOf<Exception>(error), parserErrors)
        }
        assertTrue(resolverErrors.isEmpty())
    }

    @Test
    fun updatesParsedUrlVariableInTextAndAction() {
        val absoluteUrl = "https://example.test/"
        val literals = listOf(
            "details",
            "div-action://set_variable?name=x&value=100%",
            "https://[fe80::a%25en0]/",
            absoluteUrl,
        )
        val cases = literals.map { it to it } + ("@{initial_url}" to absoluteUrl)
        for ((rawValue, initialUrl) in cases) {
            val parser = DivKitJsonParser.Builder().build()
            val data = parser.deserializeData(JsonObject("""
                {
                    "log_id": "typed_url",
                    "variables": [{"name": "destination", "type": "url", "value": "$rawValue"}],
                    "states": [{"state_id": 0, "div": {
                        "type": "text",
                        "text": "@{destination}",
                        "actions": [{"log_id": "open", "url": "@{destination}"}]
                    }}]
                }
            """.trimIndent()))
            val errors = mutableListOf<Exception>()
            val logger = EvaluationErrorLogger { errors.add(it) }
            val controller = DivVariableController()
            controller.declare(Variable.UrlVariable("initial_url", Url.create(absoluteUrl)))
            val variableSource = controller.variableSource

            ExpressionResolverImpl(ExpressionScope(variableSource, logger = logger)).use { resolver ->
                val variable = assertIs<DivVariable.Url>(data.variables?.single())
                val destination = variable.toVariable(resolver, variableSource, PropertyVariableExecutor.STUB, logger)
                controller.declare(assertNotNull(destination))
                val text = assertIs<Div.Text>(data.states.single().div).value
                val actionUrl = assertNotNull(text.actions?.single()?.url)

                assertEquals(initialUrl, text.text.evaluate(resolver), "Initial text for $rawValue")
                assertEquals(initialUrl, actionUrl.evaluate(resolver).toString(), "Initial action for $rawValue")

                for (newUrl in listOf(initialUrl, absoluteUrl, "new-details", "https://example.test/a b")) {
                    destination.set(newUrl)
                    assertEquals(newUrl, text.text.evaluate(resolver), "Updated text for $rawValue")
                    assertEquals(newUrl, actionUrl.evaluate(resolver).toString(), "Updated action for $rawValue")
                }
            }
            assertTrue(data.parsingErrors.isNullOrEmpty(), data.parsingErrors.toString())
            assertTrue(errors.isEmpty(), errors.toString())
        }
    }

    @Test
    fun keepsProgrammaticUrlVariablesStrictWhenSetFromString() {
        val initialUrl = Url.create("https://example.test/")
        val variableSource = DivVariableController().variableSource
        val logger = EvaluationErrorLogger.LOG
        val modelVariable = DivVariable.Url(ModelUrlVariable("model_url", Expression.constant(initialUrl)))

        ExpressionResolverImpl(ExpressionScope(variableSource, logger = logger)).use { resolver ->
            val variables = listOf(
                Variable.UrlVariable("runtime_url", initialUrl),
                assertNotNull(modelVariable.toVariable(resolver, variableSource, PropertyVariableExecutor.STUB, logger)),
            )
            for (variable in variables) {
                assertFailsWith<VariableMutationException> { variable.set("details") }
                assertEquals(initialUrl, variable.getValue())
            }
        }
    }

    @Test
    fun keepsUrlAssignmentModeOnDeclarationWhenChangingValue() {
        val initialUrl = Url.create("https://example.test/")
        val environment = DivParsingEnvironment(logger = ParsingErrorLogger { throw it })
        val parsed = assertIs<DivVariable.Url>(environment.parseVariable(
            JsonObject("""{"type":"url","name":"parsed","value":"$initialUrl"}"""),
        )).value
        val prototype = builtInParserComponent.divVariableJsonTemplateParser.value.deserialize(
            context = environment,
            data = JsonObject("""{"type":"url","name":"templated","value":"$initialUrl"}"""),
        )
        val templateContext = object : ParsingContext {
            override val templates = TemplateProvider.wrap(mapOf("url_prototype" to prototype))
            override val logger = environment.logger
        }
        val templated = assertIs<DivVariable.Url>(templateContext.parseVariable(
            JsonObject("""{"type":"url_prototype"}"""),
        )).value
        val programmatic = DivVariable.Url(ModelUrlVariable("programmatic", parsed.value))
        val source = DivVariableController().variableSource
        val logger = EvaluationErrorLogger.LOG

        ExpressionResolverImpl(ExpressionScope(source, logger = logger)).use { resolver ->
            for (variable in listOf(parsed, templated)) {
                val copy = DivVariable.Url(variable.copy(value = Expression.constant(initialUrl)))
                val runtimeVariable = assertNotNull(
                    copy.toVariable(resolver, source, PropertyVariableExecutor.STUB, logger)
                )
                runtimeVariable.set("details")
                assertEquals("details", runtimeVariable.getValue().toString())
            }

            val programmaticVariable = assertNotNull(
                programmatic.toVariable(resolver, source, PropertyVariableExecutor.STUB, logger)
            )
            assertFailsWith<VariableMutationException> { programmaticVariable.set("details") }
            assertEquals(initialUrl, programmaticVariable.getValue())
        }
    }

    @Test
    fun usesTransparentFallbackForParsedColorProperty() {
        val data = DivKitJsonParser.Builder().build().deserializeData(JsonObject("""
            {
                "log_id": "color_property",
                "variables": [
                    {"name": "alias", "type": "property", "value_type": "color", "get": "@{destination}"}
                ],
                "states": [{"state_id": 0, "div": {"type": "text", "text": "Color"}}]
            }
        """.trimIndent()))
        val parsed = assertIs<DivVariable.Property>(data.variables?.single())
        val programmatic = DivVariable.Property(parsed.value.copy(get = Expression.constant("@{destination}")))
        val controller = DivVariableController()
        val source = controller.variableSource
        val errors = mutableListOf<Exception>()
        val logger = EvaluationErrorLogger(errors::add)

        ExpressionResolverImpl(ExpressionScope(source, logger = logger)).use { resolver ->
            val executor = object : PropertyVariableExecutor by PropertyVariableExecutor.STUB {
                override fun evaluate(getExpression: Expression<*>): Any = getExpression.evaluate(resolver)
            }
            val parsedProperty = assertNotNull(parsed.toVariable(resolver, source, executor, logger))
            val programmaticProperty = assertNotNull(programmatic.toVariable(resolver, source, executor, logger))

            assertEquals(Color.create(0), parsedProperty.getValue())
            assertEquals(Color.parse("#000000"), programmaticProperty.getValue())

            val color = Color.parse("#ff0000")
            controller.declare(Variable.ColorVariable("destination", color))
            assertEquals(color, parsedProperty.getValue())

            controller.removeAll("destination")
            assertEquals(color, parsedProperty.getValue())
        }
        assertEquals(3, errors.size)
    }

    @Test
    fun readsCurrentRawUrlThroughParsedProperty() {
        withUrlProperty("details") {
            assertUrl("details")
            destination.set("https://example.test/")
            assertUrl("https://example.test/")
            destination.set("https://[fe80::a%25en0]/")
            assertUrl("https://[fe80::a%25en0]/")
            assertTrue(errors.isEmpty(), errors.toString())
        }
    }

    @Test
    fun parsedUrlPropertySetterUsesEvaluatorUrlValidation() {
        withUrlProperty("https://example.test/") {
            val scopedUrl = "https://[fe80::a%25en0]/"
            val expectedWrites = mutableListOf<String>()
            // The evaluator's URL validator uses the target platform's URL implementation.
            if (runCatching { Url.createForExpression(scopedUrl) }.isSuccess) {
                property.set(scopedUrl)
                expectedWrites.add(scopedUrl)
                assertUrl(scopedUrl)
            } else {
                assertFailsWith<VariableMutationException> { property.set(scopedUrl) }
            }
            assertEquals(expectedWrites, setterValues)

            assertFailsWith<VariableMutationException> { property.set("details") }
            assertEquals(expectedWrites, setterValues)

            val updatedUrl = "https://example.test/updated"
            property.set(updatedUrl)
            expectedWrites.add(updatedUrl)
            assertEquals(expectedWrites, setterValues)
            assertUrl(updatedUrl)
            assertTrue(errors.isEmpty(), errors.toString())
        }
    }

    @Test
    fun programmaticUrlPropertyKeepsStrictConversion() {
        withUrlProperty("details", parsedProperty = false) {
            assertEquals(TYPE_HELPER_URL.typeDefault, property.getValue())
            assertEquals(1, errors.size)
            assertFailsWith<VariableMutationException> { property.set("https://[fe80::a%25en0]/") }
            assertTrue(setterValues.isEmpty())
        }
    }

    @Test
    fun preservesStrictAdaptationForRegularConverters() {
        val errors = mutableListOf<Exception>()
        val logger = EvaluationErrorLogger { errors.add(it) }
        val controller = DivVariableController()
        val reference = Url.createUnchecked("details")
        assertFailsWith<IllegalArgumentException> { ANY_TO_URL(reference) }
        assertEquals(reference, ANY_TO_URL_REFERENCE(reference))
        controller.declare(Variable.UrlVariable("destination", reference))
        val url = MutableExpression<Url, Url>(
            expressionKey = "strict_url",
            rawExpression = "@{destination}",
            converter = { it },
            validator = alwaysValid(),
            typeHelper = TYPE_HELPER_URL,
        )
        val text = MutableExpression(
            expressionKey = "strict_text",
            rawExpression = "@{destination}",
            converter = Url::toString,
            validator = alwaysValid(),
            typeHelper = TYPE_HELPER_STRING,
        )

        ExpressionResolverImpl(ExpressionScope(controller.variableSource, logger = logger)).use { resolver ->
            assertEquals(TYPE_HELPER_URL.typeDefault, url.evaluate(resolver))
            assertEquals(TYPE_HELPER_STRING.typeDefault, text.evaluate(resolver))
        }
        assertEquals(2, errors.size)
    }

    @Test
    fun stillValidatesUrlFieldAfterParserConversion() {
        val errors = mutableListOf<Exception>()
        val controller = DivVariableController()
        controller.declare(Variable.UrlVariable("destination", Url.create("http://example.test/")))
        val expression = MutableExpression(
            expressionKey = "https_url",
            rawExpression = "@{destination}",
            converter = ANY_TO_URL_REFERENCE,
            validator = ValueValidator { it.scheme == "https" },
            typeHelper = TYPE_HELPER_URL_REFERENCE,
        )
        val logger = EvaluationErrorLogger { errors.add(it) }

        ExpressionResolverImpl(ExpressionScope(controller.variableSource, logger = logger)).use { resolver ->
            assertEquals(TYPE_HELPER_URL_REFERENCE.typeDefault, expression.evaluate(resolver))
        }
        assertEquals(1, errors.size)
    }

    @Test
    fun rejectsNonFiniteNumbersInEvaluatedJson() {
        val parser = DivKitJsonParser.Builder().build()
        val data = parser.deserializeData(JsonObject("""
            {
                "log_id": "non_finite_expression",
                "variables": [{"name": "result", "type": "dict", "value": "@{input_dict}"}],
                "states": [{"state_id": 0, "div": {
                    "type": "container",
                    "item_builder": {
                        "data": "@{input_array}",
                        "prototypes": [{"div": {"type": "text", "text": "Item"}}]
                    }
                }}]
            }
        """.trimIndent()))
        val errors = mutableListOf<Exception>()
        val logger = EvaluationErrorLogger { errors.add(it) }
        val controller = DivVariableController()
        controller.declare(
            Variable.DictVariable("input_dict", JsonObject("""{"items": [1e309]}""")),
            Variable.ArrayVariable("input_array", JsonArray("""[{"value": 1e309}]""")),
        )

        ExpressionResolverImpl(ExpressionScope(controller.variableSource, logger = logger)).use { resolver ->
            val variable = assertIs<DivVariable.Dict>(data.variables?.single()).value
            val container = assertIs<Div.Container>(data.states.single().div).value
            val itemBuilder = assertNotNull(container.itemBuilder)

            assertTrue(variable.value.evaluate(resolver).isEmpty())
            assertTrue(itemBuilder.data.evaluate(resolver).isEmpty())
        }
        assertEquals(2, errors.size)
    }

    private fun withUrlProperty(
        initialUrl: String,
        parsedProperty: Boolean = true,
        test: UrlPropertyTestScope.() -> Unit,
    ) {
        val data = DivKitJsonParser.Builder().build().deserializeData(JsonObject("""
            {
                "log_id": "url_property",
                "variables": [
                    {"name": "destination", "type": "url", "value": "$initialUrl"},
                    {"name": "alias", "type": "property", "value_type": "url", "get": "@{destination}",
                     "set": [{"log_id": "setter", "url": "div-action://set_variable?name=destination&value=@{new_value}"}]}
                ],
                "states": [{"state_id": 0, "div": {
                    "type": "text", "text": "@{alias}",
                    "actions": [{"log_id": "open", "url": "@{alias}"}]
                }}]
            }
        """.trimIndent()))
        val variables = assertNotNull(data.variables)
        val controller = DivVariableController()
        val source = controller.variableSource
        val errors = mutableListOf<Exception>()
        val logger = EvaluationErrorLogger(errors::add)

        ExpressionResolverImpl(ExpressionScope(source, logger = logger)).use { resolver ->
            val destination = assertIs<Variable.UrlVariable>(
                variables[0].toVariable(resolver, source, PropertyVariableExecutor.STUB, logger)
            )
            controller.declare(destination)

            val setterValues = mutableListOf<String>()
            val executor = object : PropertyVariableExecutor by PropertyVariableExecutor.STUB {
                override fun evaluate(getExpression: Expression<*>): Any = getExpression.evaluate(resolver)

                override fun performSet(
                    propertyName: String,
                    newValueVarName: String,
                    actions: List<DivAction>,
                    newValue: Any,
                ) {
                    assertEquals("alias", propertyName)
                    assertEquals("new_value", newValueVarName)
                    assertEquals("setter", actions.single().logId?.evaluate(resolver))
                    val url = assertIs<Url>(newValue)
                    setterValues.add(url.toString())
                    destination.set(url)
                }
            }
            val parsed = assertIs<DivVariable.Property>(variables[1])
            val model = if (parsedProperty) parsed else {
                DivVariable.Property(parsed.value.copy(get = Expression.constant("@{destination}")))
            }
            val property = assertIs<Variable.PropertyVariable>(model.toVariable(resolver, source, executor, logger))
            controller.declare(property)
            val text = assertIs<Div.Text>(data.states.single().div).value
            UrlPropertyTestScope(resolver, destination, property, text, setterValues, errors).test()
        }
        assertTrue(data.parsingErrors.isNullOrEmpty(), data.parsingErrors.toString())
    }

    private class UrlPropertyTestScope(
        val resolver: ExpressionResolverImpl,
        val destination: Variable.UrlVariable,
        val property: Variable.PropertyVariable,
        val text: DivText,
        val setterValues: List<String>,
        val errors: List<Exception>,
    ) {
        fun assertUrl(expected: String) {
            assertEquals(expected, property.getValue().toString())
            assertEquals(expected, text.text.evaluate(resolver))
            val actionUrl = assertNotNull(text.actions?.single()?.url)
            assertEquals(expected, actionUrl.evaluate(resolver).toString())
        }
    }
}
