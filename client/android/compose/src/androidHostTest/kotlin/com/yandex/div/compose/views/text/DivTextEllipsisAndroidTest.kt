package com.yandex.div.compose.views.text

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.model.DivSolidBackground
import com.yandex.div.model.DivText
import com.yandex.div.model.DivTextRangeBackground
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.text
import com.yandex.div.test.model.textRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import com.yandex.div.core.type.Color as DivColor

// SkiaParagraph.isLineEllipsized always returns false on iOS.
@OptIn(ExperimentalTestApi::class)
class DivTextEllipsisAndroidTest : DivTextLayoutTestBase() {

    @Test
    fun `auto_ellipsize ellipsizes the text at the container height`() = runComposeUiTest {
        setContent(
            text(
                id = "text",
                text = constant("first\nsecond\nthird"),
                fontSize = 20,
                autoEllipsize = constant(true),
                height = fixed(30),
            )
        )

        val layout = ellipsisTextLayout()
        assertEquals(1, layout.lineCount)
        assertTrue(layout.isLineEllipsized(0))
    }

    @Test
    fun `text with max_lines is not ellipsized at the container height without auto_ellipsize`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("first\nsecond\nthird"),
                    fontSize = 20,
                    maxLines = 3,
                    height = fixed(30),
                )
            )

            val layout = ellipsisTextLayout()
            assertEquals(3, layout.lineCount)
            assertFalse(layout.isLineEllipsized(2))
        }

    @Test
    fun `text is ellipsized when auto_ellipsize changes`() = runComposeUiTest {
        val variable = Variable.BooleanVariable("auto_ellipsize", false)
        variableController.declare(variable)
        setContent(
            text(
                id = "text",
                text = constant("first\nsecond\nthird"),
                fontSize = 20,
                autoEllipsize = booleanExpression("@{auto_ellipsize}"),
                height = fixed(30),
            )
        )
        assertFalse(ellipsisTextLayout().isLineEllipsized(0))

        variable.set(true)

        assertTrue(ellipsisTextLayout().isLineEllipsized(0))
    }

    @Test
    fun `text is clipped without ellipsis at the container height when truncate is none`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("first\nsecond\nthird"),
                    fontSize = 20,
                    autoEllipsize = constant(true),
                    truncate = DivText.Truncate.NONE,
                    height = fixed(30),
                )
            )

            assertFalse(ellipsisTextLayout().isLineEllipsized(0))
        }

    @Test
    fun `start ellipsis is drawn on the only line that fits the container with auto_ellipsize`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("alpha beta gamma delta epsilon zeta eta theta"),
                    fontSize = 20,
                    autoEllipsize = constant(true),
                    truncate = DivText.Truncate.START,
                    width = fixed(150),
                    height = fixed(30),
                )
            )

            val layout = ellipsisTextLayout()
            assertEquals(1, layout.lineCount)
            assertTrue(layout.isLineEllipsized(0))
        }

    @Test
    fun `middle ellipsis is drawn on the only line that fits the container with auto_ellipsize`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("alpha beta gamma delta epsilon zeta eta theta"),
                    fontSize = 20,
                    autoEllipsize = constant(true),
                    truncate = DivText.Truncate.MIDDLE,
                    width = fixed(150),
                    height = fixed(30),
                )
            )

            val layout = ellipsisTextLayout()
            assertEquals(1, layout.lineCount)
            assertTrue(layout.isLineEllipsized(0))
        }

    @Test
    fun `middle ellipsis is drawn on the only line that fits the container in text with range color`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("alpha beta gamma delta epsilon zeta eta theta"),
                    fontSize = 20,
                    autoEllipsize = constant(true),
                    truncate = DivText.Truncate.MIDDLE,
                    ranges = listOf(textRange(end = 5, textColor = DivColor.create(0xFFFF0000.toInt()))),
                    width = fixed(150),
                    height = fixed(30),
                )
            )

            val layout = ellipsisTextLayout()
            assertEquals(1, layout.lineCount)
            assertTrue(layout.isLineEllipsized(0))
        }

    @Test
    fun `middle ellipsis is drawn on the only line that fits the container in text with range background`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("alpha beta gamma delta epsilon zeta eta theta"),
                    fontSize = 20,
                    autoEllipsize = constant(true),
                    truncate = DivText.Truncate.MIDDLE,
                    ranges = listOf(
                        textRange(
                            end = 5,
                            background = DivTextRangeBackground.Solid(DivSolidBackground(color = constant(DivColor.create(0xFFFF0000.toInt())))),
                        )
                    ),
                    width = fixed(150),
                    height = fixed(30),
                )
            )

            val layout = ellipsisTextLayout()
            assertEquals(1, layout.lineCount)
            assertTrue(layout.isLineEllipsized(0))
        }

    @Test
    fun `middle ellipsis is not limited to one line when two lines fit the container`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("alpha beta gamma delta epsilon zeta eta theta"),
                    fontSize = 20,
                    autoEllipsize = constant(true),
                    truncate = DivText.Truncate.MIDDLE,
                    width = fixed(150),
                    height = fixed(55),
                )
            )

            val layout = ellipsisTextLayout()
            assertTrue(layout.lineCount > 1)
            assertFalse(layout.isLineEllipsized(0))
        }

    @Test
    fun `middle ellipsis is drawn when min_hidden_lines crops the text to one line`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("alpha beta gamma delta epsilon zeta eta theta"),
                    fontSize = 20,
                    maxLines = 1,
                    minHiddenLines = constant(1),
                    truncate = DivText.Truncate.MIDDLE,
                    width = fixed(150),
                )
            )

            val layout = ellipsisTextLayout()
            assertEquals(1, layout.lineCount)
            assertTrue(layout.isLineEllipsized(0))
        }

    @Test
    fun `auto_ellipsize ellipsizes the text that min_hidden_lines does not crop`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("first\nsecond\nthird\nfourth"),
                    fontSize = 20,
                    maxLines = 2,
                    minHiddenLines = constant(2),
                    autoEllipsize = constant(true),
                    height = fixed(75),
                )
            )

            val layout = ellipsisTextLayout()
            assertEquals(3, layout.lineCount)
            assertTrue(layout.isLineEllipsized(2))
        }

    @Test
    fun `text is cropped to max_lines when it hides more lines than min_hidden_lines`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("first\nsecond\nthird\nfourth"),
                    maxLines = 1,
                    minHiddenLines = constant(2),
                )
            )

            val layout = ellipsisTextLayout()
            assertEquals(1, layout.lineCount)
            assertTrue(layout.isLineEllipsized(0))
        }
}
