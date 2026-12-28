package com.yandex.div.compose.views.input

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.input
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DivInputSelectAllOnFocusTest : ComposeTestBase() {
    private val source = Variable.StringVariable("text", "abc")
    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = DivVariableController().apply { declare(source) }
    }
    private val ComposeUiTest.field
        get() = onNode(hasSetTextAction())

    @Test
    fun `tap selects all text`() = runComposeUiTest {
        setInputContent(selectAllOnFocus = true)

        field.performTouchInput { click(centerLeft) }

        field.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(0, 3)),
        )
    }

    @Test
    fun `focus request selects all text`() = runComposeUiTest {
        setInputContent(selectAllOnFocus = true)

        field.performSemanticsAction(SemanticsActions.RequestFocus)

        field.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(0, 3)),
        )
    }

    @Test
    fun `tap places cursor without select all on focus`() = runComposeUiTest {
        setInputContent(selectAllOnFocus = false)

        field.performTouchInput { click(centerLeft) }

        field.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(0)),
        )
    }

    @Test
    fun `empty text stays empty on focus`() = runComposeUiTest {
        source.set("")
        setInputContent(selectAllOnFocus = true)

        field.performSemanticsAction(SemanticsActions.RequestFocus)

        field.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(0)),
        )
    }

    @Test
    fun `enabling select all on focus applies on the next focus`() = runComposeUiTest {
        val selectAll = Variable.BooleanVariable("select_all", false)
        configuration.variableController.declare(selectAll)
        setDivContent(
            configuration = configuration,
            content = container(
                items = listOf(
                    input(
                        selectAllOnFocus = booleanExpression("@{select_all}"),
                        textVariable = "text",
                    ),
                    input(textVariable = "text"),
                )
            ),
        )
        val first = onAllNodes(hasSetTextAction()).onFirst()
        first.performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()

        selectAll.set(true)

        first.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(3)),
        )
        onAllNodes(hasSetTextAction())
            .onLast()
            .performSemanticsAction(SemanticsActions.RequestFocus)
        first.performSemanticsAction(SemanticsActions.RequestFocus)
        first.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(0, 3)),
        )
    }

    private fun ComposeUiTest.setInputContent(selectAllOnFocus: Boolean) {
        setDivContent(
            configuration = configuration,
            content = input(selectAllOnFocus = constant(selectAllOnFocus), textVariable = "text"),
        )
    }
}
