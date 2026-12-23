package com.yandex.div.compose.actions

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.runtime.variable.toVariable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.color
import com.yandex.div.test.model.property
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.typedColorValue
import com.yandex.div.test.model.typedUriValue
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.uriExpression
import org.junit.runner.RunWith
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import com.yandex.div.core.type.Color as DivColor

@RunWith(AndroidJUnit4::class)
class SetVariableActionHandlerWithPropertiesTest {
    private val actionHandlerEnvironment = ActionHandlerEnvironment()

    private val reporter: TestReporter
        get() = actionHandlerEnvironment.reporter

    private val variableController: DivVariableController
        get() = actionHandlerEnvironment.variableController

    @BeforeTest
    fun setUp() {
        actionHandlerEnvironment.init(
            setVariableActionHandler = SetVariableActionHandler(
                reporter = reporter
            )
        )
    }

    @Test
    fun `set string property`() {
        val variable = Variable.StringVariable("var", "value")
        variableController.declare(variable)
        declareProperty(DivEvaluableType.STRING)

        handle(
            action(typed = setVariableAction("property", typedValue("new value")))
        )

        assertEquals("new value", variable.getValue())
    }

    @Test
    fun `set boolean property`() {
        val variable = Variable.BooleanVariable("var", false)
        variableController.declare(variable)
        declareProperty(DivEvaluableType.BOOLEAN)

        handle(
            action(typed = setVariableAction("property", typedValue(true)))
        )

        assertEquals(true, variable.getValue())
    }

    @Test
    fun `set integer property`() {
        val variable = Variable.IntegerVariable("var", 1)
        variableController.declare(variable)
        declareProperty(DivEvaluableType.INTEGER)

        handle(
            action(typed = setVariableAction("property", typedValue(2)))
        )

        assertEquals(2L, variable.getValue())
    }

    @Test
    fun `set number property`() {
        val variable = Variable.DoubleVariable("var", 1.5)
        variableController.declare(variable)
        declareProperty(DivEvaluableType.NUMBER)

        handle(
            action(typed = setVariableAction("property", typedValue(2.5)))
        )

        assertEquals(2.5, variable.getValue())
    }

    @Test
    fun `set color property`() {
        val variable = Variable.ColorVariable("var", DivColor.create(0xFFAABBCC.toInt()))
        variableController.declare(variable)
        declareProperty(DivEvaluableType.COLOR)

        handle(
            action(typed = setVariableAction("property", typedColorValue(0xFFBBCCDD)))
        )

        assertEquals(color(0xFFBBCCDD), variable.getValue())
    }

    @Test
    fun `set url property`() {
        val variable = Variable.UrlVariable("var", Url.absolute("https://example.com/initial"))
        variableController.declare(variable)
        declareProperty(DivEvaluableType.URL)

        handle(
            action(
                typed = setVariableAction(
                    name = "property",
                    value = typedUriValue("https://example.com/updated"),
                )
            )
        )

        assertEquals(Url.absolute("https://example.com/updated"), variable.getValue())
        val propertyVariable = assertNotNull(
            actionHandlerEnvironment.expressionResolver.variableSource.getMutableVariable("property"),
        )
        assertEquals(Url.absolute("https://example.com/updated"), propertyVariable.getValue())
    }

    @Test
    fun `set url property from a string accepts custom schemes and rejects malformed URLs`() {
        val variable = Variable.UrlVariable("var", Url.absolute("https://example.com/initial"))
        variableController.declare(variable)
        declareProperty(DivEvaluableType.URL)

        handle(action(url = "div-action://set_variable?name=property&value=app://details"))
        assertEquals(Url.absolute("app://details"), variable.getValue())

        reporter.failOnError = false
        handle(action(url = "div-action://set_variable?name=property&value=https://example.com/a%20b"))
        assertEquals(Url.absolute("app://details"), variable.getValue())
        assertEquals("Invalid url https://example.com/a b", reporter.errors.single().substringBefore('\n'))
    }

    @Test
    fun `set array property`() {
        val variable = Variable.ArrayVariable("var", JsonArray {})
        variableController.declare(variable)
        declareProperty(DivEvaluableType.ARRAY)

        handle(
            action(
                typed = setVariableAction(
                    name = "property",
                    value = typedValue(JsonArray("[1, {\"title\": \"updated\"}]")),
                )
            )
        )

        assertEquals("[1,{\"title\":\"updated\"}]", variable.getValue().toString())
    }

    @Test
    fun `set dict property`() {
        val variable = Variable.DictVariable("var", JsonObject {})
        variableController.declare(variable)
        declareProperty(DivEvaluableType.DICT)

        handle(
            action(
                typed = setVariableAction(
                    name = "property",
                    value = typedValue(JsonObject("{\"items\": [1, 2]}")),
                )
            )
        )

        assertEquals("{\"items\":[1,2]}", variable.getValue().toString())
    }

    @Test
    fun `set property without setter reports error and keeps value`() {
        reporter.failOnError = false

        val variable = Variable.StringVariable("var", "initial value")
        variableController.declare(variable)
        declareProperty(type = DivEvaluableType.STRING, set = null)

        handle(
            action(typed = setVariableAction("property", typedValue("new value")))
        )

        assertEquals("initial value", variable.getValue())
        assertEquals(
            listOf("Cannot set property. No setters provided. Name: 'property'"),
            reporter.errors
        )
    }

    private fun declareProperty(
        type: DivEvaluableType,
        set: List<DivAction>? = listOf(
            action(url = uriExpression("div-action://set_variable?name=var&value=@{new_value}"))
        ),
    ) {
        val property = property(
            name = "property",
            valueType = type,
            get = "@{var}",
            set = set,
        ).toVariable(
            resolver = actionHandlerEnvironment.expressionResolver,
            variableSource = actionHandlerEnvironment.expressionResolver.variableSource,
            propertyVariableExecutor = actionHandlerEnvironment.propertyVariableExecutor,
            logger = { throw it },
        )
        variableController.declare(property!!)
    }

    private fun handle(action: DivAction) = actionHandlerEnvironment.handle(action)
}
