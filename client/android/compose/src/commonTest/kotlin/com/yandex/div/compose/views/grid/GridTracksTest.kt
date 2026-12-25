package com.yandex.div.compose.views.grid

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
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
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.doubleExpression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.grid
import com.yandex.div.test.model.insets
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.separator
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class GridTracksTest : ComposeTestBase() {
    private val variableController = DivVariableController()

    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = this@GridTracksTest.variableController
    }

    @Test
    fun `zero column and row spans occupy one cell`() = runComposeUiTest {
        val item = separator(
            id = "item",
            columnSpan = 0,
            rowSpan = 0,
            width = matchParent(),
            height = matchParent(),
        )
        setGridContent(
            grid(
                columnCount = constant(2L),
                width = fixed(20),
                height = fixed(20),
                items = listOf(
                    item,
                    separator(width = fixed(10), height = fixed(10)),
                    separator(width = fixed(10), height = fixed(10)),
                ),
            )
        )

        assertNodeSize("item", width = 10, height = 10)
    }

    @Test
    fun `weighted tracks react to expression changes on both axes`() = runComposeUiTest {
        val weight = Variable.DoubleVariable("weight", 1.0)
        variableController.declare(weight)
        val observedWeight = doubleExpression("@{weight}")

        setGridContent(
            grid(
                columnCount = constant(2L),
                width = fixed(120),
                height = fixed(120),
                items = listOf(
                    weightedSeparator("top-left", observedWeight, observedWeight),
                    weightedSeparator("top-right", constant(1.0), observedWeight),
                    weightedSeparator("bottom-left", observedWeight, constant(1.0)),
                    weightedSeparator("bottom-right", constant(1.0), constant(1.0)),
                ),
            )
        )

        assertNodeSize("top-left", width = 60, height = 60)
        assertNodeSize("bottom-right", width = 60, height = 60)

        weight.set(3.0)
        waitForIdle()

        assertNodeSize("top-left", width = 90, height = 90)
        assertNodeSize("bottom-right", width = 30, height = 30)
    }

    @Test
    fun `match parent margins set the weighted track base size`() = runComposeUiTest {
        val itemMargins = insets(start = 10, end = 10)
        setGridContent(
            grid(
                columnCount = constant(2L),
                width = fixed(10),
                height = fixed(10),
                items = listOf(
                    separator(
                        width = matchParent(constant(1.0)),
                        height = fixed(5),
                        margins = itemMargins,
                    ),
                    separator(
                        width = matchParent(constant(1.0)),
                        height = fixed(5),
                        margins = itemMargins,
                    ),
                    separator(
                        id = "first-marker",
                        width = fixed(1),
                        height = fixed(5),
                    ),
                    separator(
                        id = "second-marker",
                        width = fixed(1),
                        height = fixed(5),
                    ),
                ),
            )
        )

        val firstLeft = onNodeWithTag("first-marker").fetchSemanticsNode().boundsInRoot.left
        val secondLeft = onNodeWithTag("second-marker").fetchSemanticsNode().boundsInRoot.left

        assertEquals(20f, secondLeft - firstLeft)
    }

    @Test
    fun `resolved base size is applied to a non weighted track`() = runComposeUiTest {
        val itemMargins = insets(start = 10, end = 10)
        setGridContent(
            grid(
                columnCount = constant(3L),
                width = fixed(40),
                height = fixed(15),
                items = listOf(
                    separator(width = matchParent(constant(1.0)), height = fixed(5)),
                    separator(width = fixed(5), height = fixed(5)),
                    separator(width = fixed(5), height = fixed(5)),
                    separator(width = fixed(1), height = fixed(5)),
                    separator(
                        width = matchParent(),
                        height = fixed(5),
                        margins = itemMargins,
                    ),
                    separator(width = fixed(1), height = fixed(5)),
                    separator(width = fixed(1), height = fixed(5)),
                    separator(
                        id = "second-marker",
                        width = fixed(1),
                        height = fixed(5),
                    ),
                    separator(
                        id = "third-marker",
                        width = fixed(1),
                        height = fixed(5),
                    ),
                ),
            )
        )

        val secondLeft = onNodeWithTag("second-marker").fetchSemanticsNode().boundsInRoot.left
        val thirdLeft = onNodeWithTag("third-marker").fetchSemanticsNode().boundsInRoot.left

        assertEquals(20f, thirdLeft - secondLeft)
    }

    private fun ComposeUiTest.setGridContent(content: Div) {
        setContentWithDivContext(configuration) {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                DivView(data = data(content))
            }
        }
    }

    private fun ComposeUiTest.assertNodeSize(tag: String, width: Int, height: Int) {
        val size = onNodeWithTag(tag).fetchSemanticsNode().size
        assertEquals(width, size.width)
        assertEquals(height, size.height)
    }

    private fun weightedSeparator(
        id: String,
        widthWeight: Expression<Double>,
        heightWeight: Expression<Double>,
        margins: DivEdgeInsets? = null,
    ): Div = separator(
        id = id,
        width = matchParent(widthWeight),
        height = matchParent(heightWeight),
        margins = margins,
    )
}
