package com.yandex.div.compose.views.tabs

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.model.DivData
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.tabItem
import com.yandex.div.test.model.tabs
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivTabsSelectionTest : ComposeTestBase() {
    private val selectedTab = Variable.IntegerVariable("selected_tab", 0)
    private val swipeEnabled = Variable.BooleanVariable("swipe_enabled", true)

    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = DivVariableController().apply {
            declare(selectedTab)
            declare(swipeEnabled)
        }
    }
    private val data = mutableStateOf(tabsData(pages = 3))

    @Test
    fun `selected_tab expression change selects its page`() = runComposeUiTest {
        setTabsContent()
        onPage("Page 1").assertIsDisplayed()

        selectedTab.set(1)
        waitForIdle()

        onPage("Page 2").assertIsDisplayed()
        onPage("Page 1").assertDoesNotExist()
    }

    @Test
    fun `selected_tab above the range selects the last tab`() = runComposeUiTest {
        selectedTab.set(5)

        setTabsContent()

        onPage("Page 3").assertIsDisplayed()
    }

    @Test
    fun `selected_tab change with the same clamped index selects its page`() = runComposeUiTest {
        selectedTab.set(2)
        setTabsContent()
        onNodeWithText("Tab 1").performClick()
        waitForIdle()

        selectedTab.set(5)
        waitForIdle()

        onPage("Page 3").assertIsDisplayed()
    }

    @Test
    fun `selected_tab change to the same target finishes an ongoing page scroll`() =
        runComposeUiTest {
            setTabsContent()
            val range = onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.PageRight))
                .fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange]
            mainClock.autoAdvance = false
            selectedTab.set(2)
            var progress = 0f
            for (frame in 0 until 120) {
                mainClock.advanceTimeByFrame()
                waitForIdle()
                progress = range.value() / range.maxValue()
                if (progress in 0.80f..0.98f) break
            }
            assertTrue(progress in 0.80f..0.98f, "Page scroll progress: $progress")

            selectedTab.set(5)
            mainClock.autoAdvance = true
            waitForIdle()

            assertEquals(range.maxValue(), range.value(), absoluteTolerance = 0.5f)
        }

    @Test
    fun `content swipe switches the page`() = runComposeUiTest {
        setTabsContent()

        swipePageLeft("Page 1")

        onPage("Page 2").assertIsDisplayed()
    }

    @Test
    fun `disabled content swipe keeps the page while a title tap still switches it`() =
        runComposeUiTest {
            swipeEnabled.set(false)
            setTabsContent()

            swipePageLeft("Page 1")

            onPage("Page 1").assertIsDisplayed()
            onPage("Page 2").assertDoesNotExist()

            onNodeWithText("Tab 2").performClick()

            onPage("Page 2").assertIsDisplayed()
        }

    @Test
    fun `updated items show the new page content and keep the selected tab`() = runComposeUiTest {
        setTabsContent()
        onNodeWithText("Tab 2").performClick()
        onPage("Page 2").assertIsDisplayed()

        data.value = tabsData(pages = 3, pageSuffix = " updated")
        waitForIdle()

        onPage("Page 2 updated").assertIsDisplayed()
    }

    @Test
    fun `fewer updated items clamp the selected tab to the last one`() = runComposeUiTest {
        setTabsContent()
        onNodeWithText("Tab 3").performClick()
        onPage("Page 3").assertIsDisplayed()

        data.value = tabsData(pages = 2)
        waitForIdle()

        onPage("Page 2").assertIsDisplayed()
        onNodeWithText("Tab 3").assertDoesNotExist()
    }

    @Test
    fun `fewer updated items keep user selection when selected_tab is unchanged`() =
        runComposeUiTest {
            selectedTab.set(2)
            setTabsContent()
            onNodeWithText("Tab 1").performClick()
            waitForIdle()

            data.value = tabsData(pages = 2)
            waitForIdle()

            onPage("Page 1").assertIsDisplayed()
        }

    @Test
    fun `more updated items make the added tab selectable`() = runComposeUiTest {
        data.value = tabsData(pages = 2)
        setTabsContent()

        data.value = tabsData(pages = 3)
        waitForIdle()
        onNodeWithText("Tab 3").performClick()

        onPage("Page 3").assertIsDisplayed()
    }

    private fun ComposeUiTest.setTabsContent() {
        setContentWithDivContext(configuration) {
            DivView(data = data.value)
        }
    }

    private fun ComposeUiTest.swipePageLeft(pageText: String) {
        onPage(pageText).performTouchInput { swipeLeft() }
        waitForIdle()
    }

    private fun ComposeUiTest.onPage(text: String) = onNode(hasText(text) and isPlaced())

    private fun tabsData(pages: Int, pageSuffix: String = ""): DivData = data(
        tabs(
            items = List(pages) { index ->
                tabItem(
                    div = text(
                        height = fixed(200),
                        text = constant("Page ${index + 1}$pageSuffix"),
                    ),
                    title = "Tab ${index + 1}",
                )
            },
            selectedTab = intExpression("@{selected_tab}"),
            switchTabsByContentSwipeEnabled = booleanExpression("@{swipe_enabled}"),
        )
    )
}

// Measurement can compose an unplaced copy of a page.
private fun isPlaced() = SemanticsMatcher("is placed") { it.layoutInfo.isPlaced }
