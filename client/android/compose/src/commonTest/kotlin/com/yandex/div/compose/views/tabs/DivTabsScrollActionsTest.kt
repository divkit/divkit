package com.yandex.div.compose.views.tabs

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivActionScrollDestination
import com.yandex.div.model.DivData
import com.yandex.div.model.IndexDestination
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.scrollToAction
import com.yandex.div.test.model.tabItem
import com.yandex.div.test.model.tabs
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class DivTabsScrollActionsTest : ComposeTestBase() {
    private val reporter = TestReporter()
    private val divContext = createDivContext(
        divConfiguration { reporter = this@DivTabsScrollActionsTest.reporter }
    )
    private lateinit var tabsData: DivData

    @Test
    fun `set_current_item selects the tab`() = runComposeUiTest {
        setTabsContent()

        perform(action(url = "div-action://set_current_item?id=tabs&item=2"))

        onPage("Page 3").assertIsDisplayed()
    }

    @Test
    fun `set_current_item without animation selects the tab`() = runComposeUiTest {
        setTabsContent()

        perform(action(url = "div-action://set_current_item?id=tabs&item=2&animated=false"))

        onPage("Page 3").assertIsDisplayed()
    }

    @Test
    fun `scroll_to with duration switches the page over the duration`() = runComposeUiTest {
        setTabsContent()
        val pageStart = pageLeft("Page 1")
        mainClock.autoAdvance = false

        perform(
            action(
                typed = scrollToAction(
                    id = "tabs",
                    destination = DivActionScrollDestination.Index(IndexDestination(constant(2L))),
                    duration = constant(10_000L),
                )
            )
        )
        mainClock.advanceTimeBy(5_000)

        assertNotEquals(pageStart, pageLeft("Page 3"), absoluteTolerance = 0.5f)
        mainClock.advanceTimeBy(5_500)
        assertEquals(pageStart, pageLeft("Page 3"), absoluteTolerance = 0.5f)
    }

    @Test
    fun `set_next_item selects the following tab`() = runComposeUiTest {
        setTabsContent()

        perform(action(url = "div-action://set_next_item?id=tabs"))

        onPage("Page 2").assertIsDisplayed()
    }

    @Test
    fun `set_next_item counts from the target of a pending action`() = runComposeUiTest {
        setTabsContent()

        perform(
            action(url = "div-action://set_current_item?id=tabs&item=2"),
            action(url = "div-action://set_next_item?id=tabs"),
        )

        onPage("Page 4").assertIsDisplayed()
    }

    @Test
    fun `set_previous_item on the first tab stays with clamp`() = runComposeUiTest {
        setTabsContent()

        perform(action(url = "div-action://set_previous_item?id=tabs"))

        onPage("Page 1").assertIsDisplayed()
    }

    @Test
    fun `set_previous_item on the first tab wraps with ring`() = runComposeUiTest {
        setTabsContent()

        perform(action(url = "div-action://set_previous_item?id=tabs&overflow=ring"))

        onPage("Page 5").assertIsDisplayed()
    }

    @Test
    fun `set_next_item with a step clamps at the last tab`() = runComposeUiTest {
        setTabsContent()

        perform(
            action(url = "div-action://set_current_item?id=tabs&item=4&animated=false"),
            action(url = "div-action://set_next_item?id=tabs&step=2"),
        )

        onPage("Page 5").assertIsDisplayed()
    }

    @Test
    fun `scroll_to_end selects the last tab`() = runComposeUiTest {
        setTabsContent()

        perform(action(url = "div-action://scroll_to_end?id=tabs"))

        onPage("Page 5").assertIsDisplayed()
    }

    @Test
    fun `scroll_to_start returns to the first tab`() = runComposeUiTest {
        setTabsContent()

        perform(
            action(url = "div-action://scroll_to_end?id=tabs&animated=false"),
            action(url = "div-action://scroll_to_start?id=tabs"),
        )

        onPage("Page 1").assertIsDisplayed()
    }

    @Test
    fun `scroll_to_item_id selects the tab with the id`() = runComposeUiTest {
        setTabsContent()

        perform(action(url = "div-action://scroll_to_item_id?id=tabs&item_id=page4"))

        onPage("Page 4").assertIsDisplayed()
    }

    @Test
    fun `scroll_forward keeps the tab and warns`() = runComposeUiTest {
        setTabsContent()

        perform(action(url = "div-action://scroll_forward?id=tabs&step=100"))

        onPage("Page 1").assertIsDisplayed()
        assertEquals("Tabs 'tabs' switch by tabs, offset 100 is ignored", reporter.lastWarning)
    }

    @Test
    fun `tabs without items report the index`() = runComposeUiTest {
        reporter.failOnError = false
        setTabsContent(pages = 0)

        perform(action(url = "div-action://set_current_item?id=tabs&item=0"))

        assertEquals("Scroll index 0 is not in range [0, 0) for 'tabs'", reporter.lastError)
    }

    private fun ComposeUiTest.setTabsContent(pages: Int = 5) {
        tabsData = data(
            tabs(
                id = "tabs",
                items = List(pages) { index ->
                    tabItem(
                        div = text(
                            height = fixed(200),
                            id = "page${index + 1}",
                            text = constant("Page ${index + 1}"),
                        ),
                        title = "Tab ${index + 1}",
                    )
                },
            )
        )
        setDivContent(divContext, tabsData)
        waitForIdle()
    }

    private fun ComposeUiTest.perform(vararg actions: DivAction) {
        runOnIdle {
            actions.forEach { divContext.debugFeatures.performAction(tabsData, it) }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.onPage(text: String) = onNode(hasText(text) and isPlaced())

    private fun ComposeUiTest.pageLeft(text: String): Float = onPage(text).fetchSemanticsNode().positionInRoot.x
}

// Measurement can compose an unplaced copy of a page.
private fun isPlaced() = SemanticsMatcher("is placed") { it.layoutInfo.isPlaced }
