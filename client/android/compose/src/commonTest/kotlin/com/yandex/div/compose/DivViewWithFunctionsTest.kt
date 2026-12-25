package com.yandex.div.compose

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.model.DivFunction
import com.yandex.div.model.DivFunctionArgument
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.text
import com.yandex.div.test.model.visibilityExpression
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DivViewWithFunctionsTest : ComposeTestBase() {
    private val variableController = DivVariableController()

    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = this@DivViewWithFunctionsTest.variableController
    }

    @Test
    fun `expression with DivData-level function`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = "title",
                text = expression("getMessage() = '@{getMessage()}'")
            ),
            functions = listOf(getMessageFunction("@{'Hello!'}"))
        )

        onNodeWithTag("title").assertTextEquals("getMessage() = 'Hello!'")
    }

    @Test
    fun `container local function is available in items`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                items = listOf(
                    text(
                        id = "title",
                        text = expression("getMessage() = '@{getMessage()}'")
                    )
                )
            ),
            functions = listOf(getMessageFunction("@{'Hello!'}"))
        )

        onNodeWithTag("title").assertTextEquals("getMessage() = 'Hello!'")
    }

    @Test
    fun `local function shadows parent local function`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                functions = listOf(getMessageFunction("@{'Hello from div-text!'}")),
                id = "title",
                text = expression("getMessage() = '@{getMessage()}'")
            ),
            functions = listOf(getMessageFunction("@{'Hello!'}")),
        )

        onNodeWithTag("title").assertTextEquals("getMessage() = 'Hello from div-text!'")
    }

    @Test
    fun `local function shadows system function`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                functions = listOf(
                    DivFunction(
                        arguments = listOf(
                            DivFunctionArgument(
                                name = "value",
                                type = DivEvaluableType.STRING
                            )
                        ),
                        body = "@{20}",
                        name = "len",
                        returnType = DivEvaluableType.INTEGER
                    )
                ),
                id = "title",
                text = expression("len('123') = @{len('123')}")
            )
        )

        onNodeWithTag("title").assertTextEquals("len('123') = 20")
    }

    @Test
    fun `container resolves the visibility of a child with a local function in its scope`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    items = listOf(
                        text(
                            id = "title",
                            text = constant("Hello!"),
                            functions = listOf(isHiddenFunction("@{false}")),
                            visibility = visibilityExpression(
                                "@{isHidden() ? 'gone' : 'visible'}"
                            )
                        )
                    )
                ),
                functions = listOf(isHiddenFunction("@{true}"))
            )

            onNodeWithTag("title").assertIsDisplayed()
        }
}

private fun getMessageFunction(body: String): DivFunction {
    return DivFunction(
        arguments = listOf(),
        body = body,
        name = "getMessage",
        returnType = DivEvaluableType.STRING
    )
}

private fun isHiddenFunction(body: String): DivFunction {
    return DivFunction(
        arguments = listOf(),
        body = body,
        name = "isHidden",
        returnType = DivEvaluableType.BOOLEAN
    )
}
