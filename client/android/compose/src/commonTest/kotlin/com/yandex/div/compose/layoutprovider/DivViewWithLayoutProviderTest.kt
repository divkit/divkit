package com.yandex.div.compose.layoutprovider

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivLayoutProvider
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.insets
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivViewWithLayoutProviderTest : ComposeTestBase() {
    private val reporter = TestReporter()
    private val widthVariable = Variable.IntegerVariable("width", 0)
    private val heightVariable = Variable.IntegerVariable("height", 0)

    private val variableController = DivVariableController().apply {
        declare(widthVariable, heightVariable)
    }

    private val configuration = divConfiguration {
        reporter = this@DivViewWithLayoutProviderTest.reporter
        variableController = this@DivViewWithLayoutProviderTest.variableController
    }

    @Test
    fun `variables are updated after the initial layout`() = runComposeUiTest {
        setContentAndWaitForLayout(
            text(
                text = constant("Test"),
                width = fixed(80),
                height = fixed(50),
                margins = insets(10),
                paddings = insets(5),
                layoutProvider = DivLayoutProvider(
                    widthVariableName = "width",
                    heightVariableName = "height",
                ),
            )
        )

        assertEquals(80L, widthVariable.getValue())
        assertEquals(50L, heightVariable.getValue())
    }

    @Test
    fun `width variable is updated when the value of the size expression changes`() =
        runComposeUiTest {
            val desiredWidth = Variable.IntegerVariable("desired_width", 40)
            variableController.declare(desiredWidth)

            setContentAndWaitForLayout(
                text(
                    text = constant("Test"),
                    width = fixed(intExpression("@{desired_width}")),
                    layoutProvider = DivLayoutProvider(widthVariableName = "width"),
                )
            )

            desiredWidth.set(80)
            waitForIdle()

            assertEquals(80L, widthVariable.getValue())
        }

    @Test
    fun `height variable is updated when the text content changes`() = runComposeUiTest {
        val content = Variable.StringVariable("content", "One")
        variableController.declare(content)

        setContentAndWaitForLayout(
            text(
                text = expression("@{content}"),
                lineHeight = 20,
                layoutProvider = DivLayoutProvider(heightVariableName = "height"),
            )
        )

        content.set("One\nTwo\nThree")
        waitForIdle()

        assertEquals(60L, heightVariable.getValue())
    }

    @Test
    fun `local variable is updated`() = runComposeUiTest {
        setContentAndWaitForLayout(
            container(
                items = listOf(
                    text(
                        id = "text",
                        text = expression("width = @{width}"),
                        width = fixed(200),
                        layoutProvider = DivLayoutProvider(widthVariableName = "width"),
                    )
                ),
                variables = listOf(variable("width", 0))
            ),
        )

        onNodeWithTag("text").assertTextEquals("width = 200")

        assertEquals(0L, widthVariable.getValue())
    }

    @Test
    fun `variable is not updated when the maximum update count is reached`() = runComposeUiTest {
        setContentAndWaitForLayout(
            text(
                text = constant(""),
                width = fixed(intExpression("@{width + 1}")),
                layoutProvider = DivLayoutProvider(widthVariableName = "width"),
            )
        )

        assertEquals(3L, widthVariable.getValue())
        assertEquals(listOf("Recursive layout for variable: width"), reporter.warnings)
    }

    private fun ComposeUiTest.setContentAndWaitForLayout(content: Div) {
        setDivContent(configuration, content)
        waitForIdle()
    }
}
