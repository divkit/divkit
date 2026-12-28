package com.yandex.div.compose.views.pager

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivAlignmentVertical
import com.yandex.div.model.DivVariable
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.expression.Expression
import com.yandex.div.test.model.action
import com.yandex.div.test.model.alignmentVerticalExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.text
import com.yandex.div.test.model.uriExpression
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.visibilityExpression
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A pager filters out the gone pages, aligns a page and runs its `selected_actions` on its behalf,
 * so it has to resolve them in the page scope; the card declares the same names with other values.
 */
@OptIn(ExperimentalTestApi::class)
class PagerChildScopeTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()

    @Test
    fun `page visible by its local variable is shown`() = runComposeUiTest {
        setPagerContent(
            page(
                variables = listOf(variable("hidden", false)),
                visibility = "@{hidden ? 'gone' : 'visible'}",
            ),
            variables = listOf(variable("hidden", true)),
        )

        onNodeWithTag("page").assertIsDisplayed()
    }

    @Test
    fun `page cross-axis alignment from its local variable is applied`() = runComposeUiTest {
        setPagerContent(
            page(
                alignmentVertical = alignmentVerticalExpression("@{align}"),
                height = 50,
                variables = listOf(variable("align", "bottom")),
            ),
            variables = listOf(variable("align", "top")),
        )

        val page = onNodeWithTag("page").fetchSemanticsNode().boundsInRoot
        val pager = onNodeWithTag("pager").fetchSemanticsNode().boundsInRoot
        assertEquals(50f * density.density, page.top - pager.top, absoluteTolerance = 0.5f)
    }

    @Test
    fun `selected actions of a page are resolved in the page scope`() = runComposeUiTest {
        setPagerContent(
            page(
                selectedActions = listOf(
                    action(url = uriExpression("divkit-test://select?name=@{name}"))
                ),
                variables = listOf(variable("name", "page")),
            ),
            variables = listOf(variable("name", "card")),
        )

        runOnIdle {
            assertEquals(
                listOf("page"),
                actionHandler.handledActions
                    .filter { it.source == DivActionSource.SELECTION }
                    .map { it.url?.getQueryParameter("name") },
            )
        }
    }

    private fun ComposeUiTest.setPagerContent(page: Div, variables: List<DivVariable>) {
        setDivContent(
            configuration = divConfiguration {
                actionHandler = this@PagerChildScopeTest.actionHandler
                reporter = TestReporter()
            },
            content = pager(
                height = fixed(100),
                id = "pager",
                items = listOf(page),
                width = fixed(300),
            ),
            variables = variables,
        )
    }
}

private fun page(
    alignmentVertical: Expression<DivAlignmentVertical>? = null,
    height: Int = 100,
    selectedActions: List<DivAction>? = null,
    variables: List<DivVariable>,
    visibility: String? = null,
): Div = text(
    alignmentVertical = alignmentVertical,
    height = fixed(height),
    id = "page",
    selectedActions = selectedActions,
    text = constant("page"),
    variables = variables,
    visibility = visibility?.let(::visibilityExpression) ?: constant(DivVisibility.VISIBLE),
    width = fixed(300),
)
