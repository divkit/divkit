package com.yandex.div.compose.variables

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.model.DivTypedValue
import com.yandex.div.model.StrValue
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.property
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.stringProperty
import com.yandex.div.test.model.text
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.uriExpression
import com.yandex.div.test.model.variable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class DivPropertiesTest : ComposeTestBase() {
    private val reporter = TestReporter()
    private val variableController = DivVariableController()

    private val configuration = divConfiguration {
        reporter = this@DivPropertiesTest.reporter
        variableController = this@DivPropertiesTest.variableController
    }

    private val divContext = createDivContext(configuration)

    @Test
    fun `scoped setter keeps new value above target variables`() {
        val target = text(
            id = "target", text = "Target",
            variables = listOf(variable("counter", "before"), variable("new_value", "shadow")),
        )
        val viewContext = divContext.getViewContext(data(
            container(items = listOf(target)),
            variables = listOf(stringProperty(
                name = "title", get = "initial",
                set = listOf(action(
                    scopeId = "target",
                    typed = setVariableAction(
                        "counter",
                        DivTypedValue.Str(StrValue(expression("@{new_value}"))),
                    ),
                )),
            )),
        ))
        val root = viewContext.rootLocalComponent
        val resolver = viewContext.getOwnComponent(target.value(), root).expressionResolver

        root.actionHandler.handle(
            root.actionHandlingContext,
            action = action(typed = setVariableAction("title", typedValue("assigned"))),
            source = DivActionSource.EXTERNAL,
        )

        assertEquals("assigned", resolver.variableSource.getMutableVariable("counter")?.getValue())
        assertEquals("shadow", resolver.variableSource.getMutableVariable("new_value")?.getValue())
    }

    @Test
    fun `scoped property setter updates only its own repeated item`() = runComposeUiTest {
        val item = container(
            variables = listOf(stringProperty(
                name = "title", get = "initial",
                set = listOf(action(
                    scopeId = "target",
                    typed = setVariableAction(
                        "counter",
                        DivTypedValue.Str(StrValue(expression("@{new_value}"))),
                    ),
                )),
            )),
            items = listOf(
                text(
                    id = "target", text = expression("@{it.getString('label')}:@{counter}"),
                    variables = listOf(variable("counter", "before")),
                ),
                text(
                    text = expression("Set @{it.getString('label')}"),
                    action = action(typed = setVariableAction("title", typedValue("after"))),
                ),
            ),
        )
        setDivContent(configuration, data(container(itemBuilder = itemBuilder(
            data = jsonArray(jsonObject("label" to "first"), jsonObject("label" to "second")),
            prototypes = listOf(prototype(item)),
        ))))

        onNodeWithText("Set first").performClick()

        onNodeWithText("first:after").assertExists()
        onNodeWithText("second:before").assertExists()
    }

    @Test
    fun `property value changes after backing variable changes`() = runComposeUiTest {
        val value = Variable.StringVariable("value", "initial value")
        variableController.declare(value)

        setDivContent(
            configuration,
            data(
                text(id = "title", text = expression("@{title}")),
                variables = listOf(
                    stringProperty(
                        name = "title",
                        get = "@{alias}",
                    ),
                    stringProperty(
                        name = "alias",
                        get = "@{value}",
                    )
                )
            )
        )

        onNodeWithTag("title").assertTextEquals("initial value")

        runOnIdle { value.set("new value") }

        onNodeWithTag("title").assertTextEquals("new value")
    }

    @Test
    fun `property setter uses its scope`() = runComposeUiTest {
        setDivContent(
            configuration,
            data(
                container(
                    items = listOf(
                        text(
                            id = "root",
                            text = expression("@{title}"),
                        ),
                        text(
                            id = "button",
                            text = expression("@{title}"),
                            variables = listOf(
                                variable(name = "title", value = "initial item value")
                            ),
                            action = action(
                                typed = setVariableAction(
                                    name = "title_property",
                                    value = typedValue("updated value")
                                )
                            ),
                        )
                    )
                ),
                variables = listOf(
                    variable(name = "title", value = "initial root value"),
                    stringProperty(
                        name = "title_property",
                        get = "@{title}",
                        set = listOf(
                            action(
                                url = uriExpression(
                                    "div-action://set_variable?name=title&value=@{new_value}"
                                )
                            )
                        ),
                    )
                )
            )
        )

        onNodeWithTag("button").performClick()

        onNodeWithTag("root").assertTextEquals("updated value")
        onNodeWithTag("button").assertTextEquals("initial item value")
    }

    @Test
    fun `boolean property state writes through setter`() = runComposeUiTest {
        val variable = Variable.BooleanVariable("variable", false)
        variableController.declare(variable)

        var state: MutableState<Boolean>? = null
        setPropertyContent(type = DivEvaluableType.BOOLEAN) {
            state = mutableStateFromBooleanVariable("property")
        }

        runOnIdle { assertNotNull(state).value = true }

        assertEquals(true, variable.getValue())
    }

    @Test
    fun `integer property state writes through setter`() = runComposeUiTest {
        val variable = Variable.IntegerVariable("variable", 1)
        variableController.declare(variable)

        var state: MutableState<Long>? = null
        setPropertyContent(type = DivEvaluableType.INTEGER) {
            state = mutableStateFromIntegerVariable("property")
        }

        runOnIdle { assertNotNull(state).value = 2L }

        assertEquals(2L, variable.getValue())
    }

    @Test
    fun `string binding rejects integer property`() = runComposeUiTest {
        reporter.failOnError = false

        variableController.declare(Variable.IntegerVariable("variable", 1))

        var state: MutableState<String>? = null
        setPropertyContent(type = DivEvaluableType.INTEGER) {
            state = mutableStateFromStringVariable("property")
        }

        assertNull(state)
        assertEquals(listOf("variable [property] is not a string variable"), reporter.errors)
    }

    @Test
    fun `property state reads latest value after reentering composition`() = runComposeUiTest {
        val variable = Variable.StringVariable("variable", "initial value")
        variableController.declare(variable)

        var shown by mutableStateOf(true)
        var state: MutableState<String>? = null
        setPropertyContent(type = DivEvaluableType.STRING) {
            if (shown) {
                state = mutableStateFromStringVariable("property")
            }
        }

        runOnIdle { shown = false }
        runOnIdle { variable.set("new value") }

        assertEquals("initial value", state?.value)

        runOnIdle { shown = true }
        waitForIdle()

        assertEquals("new value", state?.value)
    }

    private fun ComposeUiTest.setPropertyContent(
        type: DivEvaluableType,
        content: @Composable () -> Unit
    ) {
        val card = data(
            text(text = "property"),
            variables = listOf(
                property(
                    name = "property",
                    valueType = type,
                    get = "@{variable}",
                    set = listOf(
                        action(
                            url = uriExpression(
                                "div-action://set_variable?name=variable&value=@{new_value}"
                            ),
                        )
                    ),
                )
            )
        )
        setContent {
            CompositionLocalProvider(
                LocalDivContext provides divContext,
                LocalDivViewContext provides divContext.getViewContext(card),
                LocalComponent provides divContext.getViewContext(card).rootLocalComponent,
                content = content
            )
        }
    }
}
