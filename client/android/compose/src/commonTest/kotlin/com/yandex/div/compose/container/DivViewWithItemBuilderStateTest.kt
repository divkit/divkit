package com.yandex.div.compose.container

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivState
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.arrayExpression
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DivViewWithItemBuilderStateTest : ComposeTestBase() {
    private val variableController = DivVariableController()
    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = this@DivViewWithItemBuilderStateTest.variableController
    }

    @Test
    fun `changing the resolved item id resets local state`() = runComposeUiTest {
        val id = Variable.StringVariable("id", "before")
        variableController.declare(
            id,
            Variable.ArrayVariable("elements", jsonArray(jsonObject("id" to "item")))
        )
        setDivContent(configuration, data(editableItems(id = expression("@{id}"))))
        onNodeWithTag("before").performClick()
        onNodeWithTag("before").assertTextEquals("changed item 0")

        id.set("after")

        onNodeWithTag("after").assertTextEquals("initial item 0")
    }

    @Test
    fun `new prototype does not evaluate old prototype expressions on changed item data`() = runComposeUiTest {
        val elements = Variable.ArrayVariable(
            "elements", jsonArray(jsonObject("kind" to "a", "a" to "First"))
        )
        variableController.declare(elements)
        setDivContent(configuration, data(container(itemBuilder = itemBuilder(
            data = arrayExpression("@{elements}"),
            prototypes = listOf(
                prototype(
                    id = constant("item"),
                    selector = booleanExpression("@{it.getString('kind') == 'a'}"),
                    div = text(text = expression("@{it.getString('a')}"))
                ),
                prototype(
                    id = constant("item"),
                    div = text(text = expression("@{it.getString('b')}"))
                )
            )
        ))))
        onNodeWithTag("item").assertTextEquals("First")

        elements.set(jsonArray(jsonObject("kind" to "b", "b" to "Second")))

        onNodeWithTag("item").assertTextEquals("Second")
    }

    @Test
    fun `nested selector observes updated outer item data with stable id`() = runComposeUiTest {
        val elements = Variable.ArrayVariable(
            "elements", jsonArray(jsonObject("choice" to "first"))
        )
        variableController.declare(elements)
        val nested = container(itemBuilder = itemBuilder(
            data = jsonArray(jsonObject()),
            prototypes = listOf(
                prototype(
                    selector = booleanExpression("@{outer.getString('choice') == 'first'}"),
                    div = text(text = "First")
                ),
                prototype(div = text(text = "Second"))
            )
        ))
        setDivContent(configuration, data(container(itemBuilder = itemBuilder(
            data = arrayExpression("@{elements}"),
            dataElementName = "outer",
            prototypes = listOf(prototype(id = constant("outer"), div = nested))
        ))))
        onNodeWithText("First").assertExists()

        elements.set(jsonArray(jsonObject("choice" to "second")))

        onNodeWithText("Second").assertExists()
    }

    @Test
    fun `item local variable survives leaving and re-entering composition`() = runComposeUiTest {
        val elements = Variable.ArrayVariable("elements", jsonArray(jsonObject("id" to "kept")))
        val active = Variable.StringVariable("active", "list")
        variableController.declare(elements, active)
        setDivContent(configuration, data(switchable(editableItems())))
        onNodeWithTag("kept").performClick()
        active.set("empty")
        onNodeWithText("empty").assertExists()

        active.set("list")

        onNodeWithTag("kept").assertTextEquals("changed kept 0")
    }
}

private fun switchable(content: Div): Div = state(
    id = "switch",
    stateIdVariable = "active",
    states = listOf(
        DivState.State(div = content, stateId = "list"),
        DivState.State(div = text(text = "empty"), stateId = "empty")
    )
)
