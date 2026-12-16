package com.yandex.div.core.view2

import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.DivDataTag
import com.yandex.div.core.Div2Context
import com.yandex.div.core.DivConfiguration
import com.yandex.div.test.data.constant
import com.yandex.div.test.data.container
import com.yandex.div.test.data.data
import com.yandex.div.test.data.grid
import com.yandex.div.test.data.text
import com.yandex.div.test.testContextThemeWrapper
import com.yandex.div2.Div
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame

@RunWith(AndroidJUnit4::class)
class Div2ComplexRebindTest {

    @Test
    fun `grid shows added cell after complex rebind`() {
        val tag = DivDataTag("grid")
        val firstCell = text(text = "First cell")
        val view = Div2View(Div2Context(testContextThemeWrapper(), complexRebindConfiguration()))

        view.setData(
            data(
                container(
                    items = listOf(grid(columnCount = constant(2), items = listOf(firstCell))),
                ),
            ),
            tag,
        )
        view.setData(
            data(
                container(
                    items = listOf(
                        grid(
                            columnCount = constant(2),
                            items = listOf(firstCell, text(id = ADDED_CELL_ID, text = "Added")),
                        ),
                    ),
                ),
            ),
            tag,
        )

        assertNotNull(view.findViewWithTag<TextView>(ADDED_CELL_ID))
    }

    @Test
    fun `complex rebind preserves the text updated by an intervening simple rebind`() {
        val view = Div2View(Div2Context(testContextThemeWrapper(), complexRebindConfiguration()))
        val tag = DivDataTag("complex-rebind")
        val gridItems = listOf(text(text = "First cell"))
        val extraItem = text(text = "Extra item")

        view.setData(card("Original text", gridItems), tag)
        val label = assertNotNull(view.findViewWithTag<TextView>(LABEL_ID))
        view.setData(card("Previous text", gridItems, extraItem), tag)
        view.setData(card("Current text", gridItems, extraItem), tag)

        val expandedGrid = gridItems + text(id = ADDED_CELL_ID, text = "Second cell")
        view.setData(card("Current text", expandedGrid, extraItem), tag)

        val currentLabel = view.findViewWithTag<TextView>(LABEL_ID)
        assertSame(label, currentLabel)
        assertEquals("Current text", label.text.toString())
        assertNotNull(view.findViewWithTag<TextView>(ADDED_CELL_ID))
    }

    private fun complexRebindConfiguration() = DivConfiguration.Builder(mock())
        .enableBindOnAttach(false)
        .enableComplexRebind(true)
        .build()

    private fun card(label: String, gridItems: List<Div>, vararg extraItems: Div) = data(
        container(
            id = "root",
            items = listOf(
                container(items = listOf(text(id = LABEL_ID, text = label))),
                grid(columnCount = constant(2), items = gridItems),
            ) + extraItems,
        )
    )

    private companion object {
        const val LABEL_ID = "label"
        const val ADDED_CELL_ID = "second-cell"
    }
}
