package com.yandex.div.compose.views.grid

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.model.Div
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivVariable
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.expression.Expression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.doubleExpression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.grid
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.visibilityExpression
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A grid reads the visibility, the size, the margins and the spans of a child on the child's
 * behalf, so it has to resolve them in the child scope; the card declares the same names with
 * other values.
 */
@OptIn(ExperimentalTestApi::class)
class GridChildScopeTest : ComposeTestBase() {
    private val configuration = divConfiguration { reporter = TestReporter() }

    @Test
    fun `child visible by its local variable is shown`() = runComposeUiTest {
        setGridContent(
            grid(
                columnCount = constant(2L),
                items = listOf(
                    cell(
                        id = "item",
                        variables = listOf(variable("hidden", false)),
                        visibility = HIDDEN_VISIBILITY,
                    ),
                ),
            ),
            variables = listOf(variable("hidden", true)),
        )

        onNodeWithTag("item").assertIsDisplayed()
    }

    @Test
    fun `child gone by its local variable does not size a track`() = runComposeUiTest {
        setGridContent(
            grid(
                columnCount = constant(2L),
                id = "grid",
                items = listOf(
                    cell(
                        id = "item",
                        variables = listOf(variable("hidden", true)),
                        visibility = HIDDEN_VISIBILITY,
                        width = fixed(30),
                    ),
                    cell(id = "first"),
                    cell(id = "second"),
                ),
            ),
            variables = listOf(variable("hidden", false)),
        )

        assertEquals(10f, left("second") - left("grid"))
    }

    @Test
    fun `size and margins of a child from its local variables set the track size`() =
        runComposeUiTest {
            setGridContent(
                grid(
                    columnCount = constant(2L),
                    id = "grid",
                    items = listOf(
                        cell(
                            id = "item",
                            margins = DivEdgeInsets(start = intExpression("@{margin}")),
                            variables = listOf(variable("margin", 20L), variable("size", 10L)),
                            width = fixed(intExpression("@{size}")),
                        ),
                        cell(id = "next"),
                    ),
                ),
                variables = listOf(variable("margin", 50L), variable("size", 40L)),
            )

            assertEquals(30f, left("next") - left("grid"))
        }

    @Test
    fun `weight of a child from its local variable sets the track share`() = runComposeUiTest {
        setGridContent(
            grid(
                columnCount = constant(2L),
                items = listOf(
                    cell(
                        id = "item",
                        variables = listOf(variable("weight", 3.0)),
                        width = matchParent(doubleExpression("@{weight}")),
                    ),
                    cell(id = "next", width = matchParent(constant(1.0))),
                ),
                width = fixed(120),
            ),
            variables = listOf(variable("weight", 1.0)),
        )

        assertEquals(90, onNodeWithTag("item").fetchSemanticsNode().size.width)
    }

    @Test
    fun `column span of a child from its local variable moves the next child to the next row`() =
        runComposeUiTest {
            setGridContent(
                grid(
                    columnCount = constant(2L),
                    id = "grid",
                    items = listOf(
                        cell(
                            columnSpan = intExpression("@{span}"),
                            id = "item",
                            variables = listOf(variable("span", 2L)),
                        ),
                        cell(id = "next"),
                    ),
                ),
                variables = listOf(variable("span", 1L)),
            )

            assertEquals(10f, top("next") - top("grid"))
        }

    private fun ComposeUiTest.setGridContent(content: Div, variables: List<DivVariable>) {
        setContentWithDivContext(configuration) {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                DivView(data = data(content, variables = variables))
            }
        }
    }

    private fun ComposeUiTest.left(tag: String) =
        onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.left

    private fun ComposeUiTest.top(tag: String) =
        onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.top
}

private fun cell(
    id: String,
    columnSpan: Expression<Long> = constant(1L),
    margins: DivEdgeInsets? = null,
    variables: List<DivVariable>? = null,
    visibility: String? = null,
    width: DivSize = fixed(10),
): Div = text(
    columnSpan = columnSpan,
    height = fixed(10),
    id = id,
    margins = margins,
    text = constant(id),
    variables = variables,
    visibility = visibility?.let(::visibilityExpression) ?: constant(DivVisibility.VISIBLE),
    width = width,
)

private const val HIDDEN_VISIBILITY = "@{hidden ? 'gone' : 'visible'}"
