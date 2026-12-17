package com.yandex.div.compose

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.model.Div
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.model.DivFunction
import com.yandex.div.model.DivFunctionArgument
import com.yandex.div.model.DivVariable
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.text
import com.yandex.div.test.model.visibilityExpression
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test

@RunWith(AndroidJUnit4::class)
class DivViewWithFunctionsTest {

    @get:Rule
    val rule = createComposeRule()

    private val variableController = DivVariableController()

    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = this@DivViewWithFunctionsTest.variableController
    }

    @Test
    fun `expression with DivData-level function`() {
        setContent(
            text(
                id = "title",
                text = expression("getMessage() = '@{getMessage()}'")
            ),
            functions = listOf(getMessageFunction("@{'Hello!'}"))
        )

        rule.onNodeWithTag("title").assertTextEquals("getMessage() = 'Hello!'")
    }

    @Test
    fun `container local function is available in items`() {
        setContent(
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

        rule.onNodeWithTag("title").assertTextEquals("getMessage() = 'Hello!'")
    }

    @Test
    fun `local function shadows parent local function`() {
        setContent(
            text(
                functions = listOf(getMessageFunction("@{'Hello from div-text!'}")),
                id = "title",
                text = expression("getMessage() = '@{getMessage()}'")
            ),
            functions = listOf(getMessageFunction("@{'Hello!'}")),
        )

        rule.onNodeWithTag("title").assertTextEquals("getMessage() = 'Hello from div-text!'")
    }

    @Test
    fun `local function shadows system function`() {
        setContent(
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

        rule.onNodeWithTag("title").assertTextEquals("len('123') = 20")
    }

    @Test
    fun `container resolves the visibility of a child with a local function in its scope`() {
        setContent(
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

        rule.onNodeWithTag("title").assertIsDisplayed()
    }

    private fun setContent(
        content: Div,
        functions: List<DivFunction>? = null,
        variables: List<DivVariable>? = null
    ) {
        rule.setContent(
            configuration = configuration,
            data = data(content, functions = functions, variables = variables)
        )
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
