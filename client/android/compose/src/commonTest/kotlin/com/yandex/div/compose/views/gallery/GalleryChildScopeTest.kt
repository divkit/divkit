package com.yandex.div.compose.views.gallery

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivGallery
import com.yandex.div.test.model.alignmentHorizontalExpression
import com.yandex.div.test.model.alignmentVerticalExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.wrapContent
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every layout path of a gallery reads the cross-axis alignment of an item on the item's behalf,
 * so it has to resolve it in the item scope; the card declares the same name with another value.
 * The 50 dp item is aligned to the far side of its 100 dp lane.
 */
@OptIn(ExperimentalTestApi::class)
class GalleryChildScopeTest : ComposeTestBase() {

    @Test
    fun `list applies vertical alignment from the item scope`() = checkAlignment(Layout.LIST)

    @Test
    fun `row applies vertical alignment from the item scope`() = checkAlignment(Layout.ROW)

    @Test
    fun `column applies horizontal alignment from the item scope`() = checkAlignment(Layout.COLUMN)

    @Test
    fun `horizontal grid applies vertical alignment from the item scope`() =
        checkAlignment(Layout.HORIZONTAL_GRID)

    @Test
    fun `vertical grid applies horizontal alignment from the item scope`() =
        checkAlignment(Layout.VERTICAL_GRID)

    @Test
    fun `measured lanes apply vertical alignment from the item scope`() =
        checkAlignment(Layout.MEASURED_LANES)

    private fun checkAlignment(layout: Layout) = runComposeUiTest {
        setDivContent(
            configuration = divConfiguration { reporter = TestReporter() },
            content = layout.gallery(listOf(layout.item(), filler())),
            variables = listOf(variable("align", layout.cardAlignment)),
        )

        val item = bounds("item")
        val gallery = bounds("gallery")
        val offset = if (layout.isHorizontal) item.top - gallery.top else item.left - gallery.left
        assertEquals(50f * density.density, offset, absoluteTolerance = 0.5f)
    }

    private fun ComposeUiTest.bounds(tag: String) =
        onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private enum class Layout(val isHorizontal: Boolean) {
        LIST(isHorizontal = true) {
            override fun gallery(items: List<Div>) = gallery(
                height = fixed(100),
                id = "gallery",
                items = items,
                width = fixed(300),
            )
        },
        ROW(isHorizontal = true) {
            override fun gallery(items: List<Div>) = gallery(
                height = fixed(100),
                id = "gallery",
                items = items,
                width = wrapContent(),
            )
        },
        COLUMN(isHorizontal = false) {
            override fun gallery(items: List<Div>) = gallery(
                height = wrapContent(),
                id = "gallery",
                items = items,
                orientation = constant(DivGallery.Orientation.VERTICAL),
                width = fixed(100),
            )
        },
        HORIZONTAL_GRID(isHorizontal = true) {
            override fun gallery(items: List<Div>) = gallery(
                columnCount = 2,
                crossSpacing = constant(0L),
                height = fixed(200),
                id = "gallery",
                items = items,
                width = fixed(300),
            )
        },
        VERTICAL_GRID(isHorizontal = false) {
            override fun gallery(items: List<Div>) = gallery(
                columnCount = 2,
                crossSpacing = constant(0L),
                height = fixed(300),
                id = "gallery",
                items = items,
                orientation = constant(DivGallery.Orientation.VERTICAL),
                width = fixed(200),
            )
        },
        MEASURED_LANES(isHorizontal = true) {
            override fun gallery(items: List<Div>) = gallery(
                columnCount = 2,
                crossSpacing = constant(0L),
                height = wrapContent(),
                id = "gallery",
                items = items,
                width = fixed(300),
            )
        };

        val cardAlignment: String
            get() = if (isHorizontal) "top" else "left"

        abstract fun gallery(items: List<Div>): Div

        fun item(): Div = text(
            alignmentHorizontal = if (isHorizontal) null else alignmentHorizontalExpression(ALIGN),
            alignmentVertical = if (isHorizontal) alignmentVerticalExpression(ALIGN) else null,
            height = fixed(50),
            id = "item",
            text = constant("item"),
            variables = listOf(variable("align", if (isHorizontal) "bottom" else "right")),
            width = fixed(50),
        )
    }
}

private const val ALIGN = "@{align}"

/**
 * Sets the 100 dp lane size where the lane size comes from the content.
 */
private fun filler(): Div = text(
    height = fixed(100),
    text = constant("filler"),
    width = fixed(100),
)
