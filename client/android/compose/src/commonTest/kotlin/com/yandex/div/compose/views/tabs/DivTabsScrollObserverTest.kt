package com.yandex.div.compose.views.tabs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.custom.DivCustomEnvironment
import com.yandex.div.compose.custom.DivCustomViewFactory
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.observer.RecordingComponentObserver
import com.yandex.div.compose.observer.RecordingComponentObserver.TabChanged
import com.yandex.div.compose.observer.RecordingComponentObserver.TitlesScrolled
import com.yandex.div.compose.observer.events.DivTabChangedEvent
import com.yandex.div.compose.observer.events.DivTabTitlesScrolledEvent
import com.yandex.div.compose.rememberDivContext
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivTabs
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.custom
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.insets
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.tabItem
import com.yandex.div.test.model.tabs
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivTabsScrollObserverTest : ComposeTestBase() {
    private val observer = RecordingComponentObserver()
    private val selectedTab = Variable.IntegerVariable("selected_tab", 0)
    private val configuration = divConfiguration {
        reporter = TestReporter()
        componentObserver = observer
        variableController = DivVariableController().apply { declare(selectedTab) }
    }

    @Test
    fun `tapping a title reports the selected index even without a tabs id`() = runComposeUiTest {
        setDivContent(configuration = configuration, data = tabsData(id = null))

        onNodeWithText("Tab 1").performClick()
        waitForIdle()

        assertEquals(listOf(TabChanged(DivTabChangedEvent("card", null, 1))), observer.events)
    }

    @Test
    fun `a scroll action reports only the destination tab`() = runComposeUiTest {
        val selectLast = action(url = "div-action://set_current_item?id=tabs&item=5")
        setDivContent(configuration = configuration, data = tabsData(pageAction = selectLast))

        page("Page 0").performClick()
        waitForIdle()

        assertEquals(listOf(TabChanged(DivTabChangedEvent("card", "tabs", 5))), observer.events)
    }

    @Test
    fun `changing the selected tab expression reports its new value`() = runComposeUiTest {
        setDivContent(configuration = configuration, data = tabsData())

        selectedTab.set(3)
        waitForIdle()

        assertEquals(listOf(TabChanged(DivTabChangedEvent("card", "tabs", 3))), observer.events)
    }

    @Test
    fun `tab selection is still reported after a gesture interrupts an expression animation`() = runComposeUiTest {
        setDivContent(configuration = configuration, data = tabsData())
        mainClock.autoAdvance = false
        selectedTab.set(3)
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()

        onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("Page ", substring = true)))
            .performTouchInput {
                down(center)
                moveBy(Offset(-width / 4f, 0f))
                up()
            }
        mainClock.autoAdvance = true
        waitForIdle()
        titleRow().performScrollToIndex(5)
        onNodeWithText("Tab 5").performClick()
        waitForIdle()

        val expected = TabChanged(DivTabChangedEvent("card", "tabs", 5))
        assertEquals(1, observer.events.count { it == expected })
    }

    @Test
    fun `changing the selected tab inside a visible tab reports only one event`() = runComposeUiTest {
        val innerTabs = tabs(
            id = "inner",
            selectedTab = intExpression("@{selected_tab}"),
            items = listOf(
                tabItem(text(text = "First page"), title = "First"),
                tabItem(text(text = "Second page"), title = "Second"),
            ),
        )
        val outerTabs = tabs(items = listOf(tabItem(innerTabs, title = "Outer")))
        setDivContent(configuration = configuration, data = data(outerTabs, logId = "card"))

        selectedTab.set(1)
        waitForIdle()

        assertEquals(listOf(TabChanged(DivTabChangedEvent("card", "inner", 1))), observer.events)
    }

    @Test
    fun `a nested DivView inside a tab reports selection only from its visible copy`() = runComposeUiTest {
        val nestedCard = tabsData(id = "inner")
        val outerObserver = RecordingComponentObserver()
        val factory = object : DivCustomViewFactory {
            @Composable
            override fun Content(modifier: Modifier, environment: DivCustomEnvironment) {
                val context = rememberDivContext(configuration)
                CompositionLocalProvider(LocalDivContext provides context) {
                    DivView(nestedCard, modifier)
                }
            }
        }
        setDivContent(
            configuration = divConfiguration {
                reporter = TestReporter()
                componentObserver = outerObserver
                customViewFactories = mapOf("nested" to factory)
            },
            data = data(
                tabs(items = listOf(tabItem(custom(type = "nested"), title = "Outer"))),
                logId = "outer",
            ),
        )

        selectedTab.set(1)
        waitForIdle()

        assertEquals(listOf(TabChanged(DivTabChangedEvent("card", "inner", 1))), observer.events)
        assertTrue(outerObserver.events.isEmpty())
    }

    @Test
    fun `a scroll action selects the visible nested tab and reports one event`() = runComposeUiTest {
        val openSecond = action(url = "div-action://set_current_item?id=inner&item=1&animated=false")
        val innerTabs = tabs(
            id = "inner",
            height = fixed(160),
            items = listOf(
                tabItem(text(text = "Open second page", action = openSecond), title = "First"),
                tabItem(text(text = "Second page"), title = "Second"),
            ),
        )
        val outerTabs = tabs(items = listOf(tabItem(innerTabs, title = "Outer")))
        setDivContent(configuration = divConfiguration {
            reporter = TestReporter()
            componentObserver = observer
        }, data = data(outerTabs, logId = "card"))

        page("Open second page").performClick()
        waitForIdle()

        page("Second page").assertIsDisplayed()
        assertEquals(listOf(TabChanged(DivTabChangedEvent("card", "inner", 1))), observer.events)
    }

    @Test
    fun `title strip reports each drag once without changing tabs`() = runComposeUiTest {
        setDivContent(configuration = configuration, data = tabsData())
        val titleRow = titleRow()
        val event = DivTabTitlesScrolledEvent("card", "tabs", 0)

        titleRow.performTouchInput { swipeLeft() }
        waitForIdle()
        assertEquals(listOf(TitlesScrolled(event)), observer.events)
        titleRow.performTouchInput { swipeRight() }
        waitForIdle()

        assertEquals(listOf(TitlesScrolled(event), TitlesScrolled(event)), observer.events)
    }

    @Test
    fun `scrolling tab titles reports the latest settled selection`() = runComposeUiTest {
        setDivContent(configuration = configuration, data = tabsData())
        selectedTab.set(2)
        waitForIdle()

        titleRow().performTouchInput { swipeLeft() }
        waitForIdle()

        val event = DivTabChangedEvent("card", "tabs", 2)
        assertEquals(2, observer.events.size)
        assertContains(observer.events, TabChanged(event))
        assertContains(observer.events, TitlesScrolled(DivTabTitlesScrolledEvent("card", "tabs", 2)))
    }

    @Test
    fun `a title drag after a wheel scroll is reported separately`() = runComposeUiTest {
        setDivContent(configuration = configuration, data = tabsData())
        val titleRow = titleRow()
        val event = DivTabTitlesScrolledEvent("card", "tabs", 0)
        titleRow.performMouseInput {
            moveTo(center)
            scroll(1f, ScrollWheel.Horizontal)
        }
        waitForIdle()
        assertEquals(listOf(TitlesScrolled(event)), observer.events)

        titleRow.performTouchInput { swipeLeft() }
        waitForIdle()

        assertEquals(listOf(TitlesScrolled(event), TitlesScrolled(event)), observer.events)
    }

    @Test
    fun `a tab selection after rebinding goes only to the new context observer`() = runComposeUiTest {
        val newObserver = RecordingComponentObserver()
        val newConfiguration = divConfiguration {
            reporter = TestReporter()
            componentObserver = newObserver
            variableController = configuration.variableController
        }
        val oldCard = tabsData()
        val newCard = tabsData(pagePrefix = "Updated")
        val rebound = mutableStateOf(false)
        setContent {
            val activeConfiguration = if (rebound.value) newConfiguration else configuration
            val context = rememberDivContext(activeConfiguration)
            CompositionLocalProvider(LocalDivContext provides context) {
                DivView(if (rebound.value) newCard else oldCard)
            }
        }

        rebound.value = true
        onNodeWithText("Tab 1").performClick()
        waitForIdle()

        assertTrue(observer.events.isEmpty())
        assertEquals(listOf(TabChanged(DivTabChangedEvent("card", "tabs", 1))), newObserver.events)
    }

    @Test
    fun `replacement card with the same ids does not report its initial selected tab`() = runComposeUiTest {
        val current = mutableStateOf(cardWithSelectedTab("card", 0))
        setContentWithDivContext(configuration) { DivView(current.value) }

        current.value = cardWithSelectedTab("card", 2)
        waitForIdle()

        page("card page 2").assertIsDisplayed()
        assertTrue(observer.events.isEmpty())
    }

    @Test
    fun `replacement card with the same selected_tab keeps the user's selection`() = runComposeUiTest {
        val current = mutableStateOf(cardWithSelectedTab("A", 0))
        setContentWithDivContext(configuration) { DivView(current.value) }
        onNodeWithText("Tab 1").performClick()
        waitForIdle()

        current.value = cardWithSelectedTab("B", 0)

        page("B page 1").assertIsDisplayed()
        assertEquals(listOf(TabChanged(DivTabChangedEvent("A", "tabs", 1))), observer.events)
    }

    private fun cardWithSelectedTab(cardId: String, selected: Long) = data(
        logId = cardId,
        content = tabs(
            id = "tabs",
            selectedTab = constant(selected),
            items = List(3) { index -> tabItem(text(text = "$cardId page $index"), title = "Tab $index") },
        ),
    )

    private fun ComposeUiTest.page(text: String) = onNode(
        hasText(text) and SemanticsMatcher("is placed") { it.layoutInfo.isPlaced }
    )

    private fun ComposeUiTest.titleRow() =
        onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("Tab ", substring = true)))

    private fun tabsData(id: String? = "tabs", pageAction: DivAction? = null, pagePrefix: String = "Page") = data(
        logId = "card",
        content = tabs(
            id = id,
            width = fixed(300),
            selectedTab = intExpression("@{selected_tab}"),
            tabTitleStyle = DivTabs.TabTitleStyle(paddings = insets(start = 40, end = 40)),
            items = List(6) { index ->
                tabItem(
                    title = "Tab $index",
                    div = text(height = fixed(160), text = constant("$pagePrefix $index"), action = pageAction),
                )
            },
        ),
    )
}
