package com.yandex.div.compose.views.tabs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.custom.DivCustomEnvironment
import com.yandex.div.compose.custom.DivCustomViewFactory
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivTabs
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.custom
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.separator
import com.yandex.div.test.model.tabItem
import com.yandex.div.test.model.tabs
import com.yandex.div.test.model.wrapContent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivTabsMeasurementTest : ComposeTestBase() {
    private val createdPages = mutableListOf<Int>()
    private val heights = listOf(100, 200, 300)
    private val selectedTab = Variable.IntegerVariable("selected_tab", 0)

    private val configuration = divConfiguration {
        customViewFactories = heights.indices.associate { index ->
            "page-$index" to object : DivCustomViewFactory {
                @Composable
                override fun Content(modifier: Modifier, environment: DivCustomEnvironment) {
                    DisposableEffect(Unit) {
                        createdPages.add(index)
                        onDispose { }
                    }
                    Box(modifier)
                }
            }
        }
        reporter = TestReporter()
        variableController = DivVariableController().apply { declare(selectedTab) }
    }

    private var initialHeight = 0.dp
    private var touchSlop = 0f

    @Test
    fun `only two copies of the first page are created on the first tab`() = runComposeUiTest {
        setTabsContent()

        // One copy measures the page height; the other is displayed by HorizontalPager.
        assertEquals(listOf(0, 0), createdPages)
    }

    @Test
    fun `only two copies of the first page are created inside an intrinsic-width parent`() =
        runComposeUiTest {
            setContentWithDivContext(configuration) {
                DivView(
                    data = data(
                        container(
                            width = wrapContent(),
                            items = listOf(
                                tabs(
                                    items = heights.mapIndexed { index, height ->
                                        tabItem(
                                            title = "Tab $index",
                                            div = custom(
                                                height = fixed(height),
                                                type = "page-$index",
                                            ),
                                        )
                                    },
                                )
                            ),
                        )
                    ),
                )
            }
            waitForIdle()

            assertEquals(listOf(0, 0), createdPages)
        }

    @Test
    fun `only two copies of the selected page are created for dynamic height`() = runComposeUiTest {
        selectedTab.set(1)

        setTabsContent(dynamicHeight = true)

        // One copy measures the page height; the other is displayed by HorizontalPager.
        assertEquals(listOf(1, 1), createdPages)
    }

    @Test
    fun `nonfirst tab uses maximum page height when height is not dynamic`() = runComposeUiTest {
        setTabsContent()

        selectedTab.set(1)
        waitForIdle()

        assertEquals(initialHeight + 200.dp, tabsHeight())
    }

    @Test
    fun `dynamic height follows the selected page`() = runComposeUiTest {
        setTabsContent(dynamicHeight = true)

        selectedTab.set(1)
        waitForIdle()

        assertEquals(initialHeight + 100.dp, tabsHeight())
    }

    @Test
    fun `returning to the first tab restores its height`() = runComposeUiTest {
        setTabsContent()


        selectedTab.set(1)
        waitForIdle()

        selectedTab.set(0)
        waitForIdle()

        assertEquals(initialHeight, tabsHeight())
    }

    @Test
    fun `swiping back to the first tab restores its height after settling`() = runComposeUiTest {
        setTabsContent()


        onNodeWithTag("tabs").performTouchInput { swipeLeft() }
        waitForIdle()

        assertEquals(initialHeight + 200.dp, tabsHeight())

        onNodeWithTag("tabs").performTouchInput { swipeRight() }
        waitForIdle()

        assertEquals(initialHeight, tabsHeight())
    }

    @Test
    fun `measurement page is reused after returning to the first tab`() = runComposeUiTest {
        setTabsContent()

        selectedTab.set(1)
        waitForIdle()

        selectedTab.set(0)
        waitForIdle()

        selectedTab.set(1)
        waitForIdle()

        assertEquals(1, createdPages.count { it == 2 })
    }

    @Test
    fun `dynamic height interpolates between the first and second pages`() = runComposeUiTest {
        setTabsContent(dynamicHeight = true)

        dragQuarterPage()

        onNodeWithTag("tabs").assertHeightIsEqualTo(initialHeight + 25.dp)
    }

    @Test
    fun `dynamic height interpolates between nonfirst pages`() = runComposeUiTest {
        selectedTab.set(1)

        setTabsContent(dynamicHeight = true)

        dragQuarterPage()

        onNodeWithTag("tabs").assertHeightIsEqualTo(initialHeight + 25.dp)
    }

    @Test
    fun `nondynamic height interpolates from the first page to the maximum height`() =
        runComposeUiTest {
            setTabsContent()

            dragQuarterPage()

            onNodeWithTag("tabs").assertHeightIsEqualTo(initialHeight + 50.dp)
        }

    @Test
    fun `nondynamic height remains maximal between nonfirst pages`() = runComposeUiTest {
        selectedTab.set(1)

        setTabsContent()

        dragQuarterPage()

        onNodeWithTag("tabs").assertHeightIsEqualTo(initialHeight)
    }

    @Test
    fun `unbounded width uses the widest page even when it is not selected`() = runComposeUiTest {
        setTabsContent(
            items = heights.mapIndexed { index, size ->
                tabItem(
                    title = "$index",
                    div = separator(height = fixed(size), width = fixed(size)),
                )
            },
            width = wrapContent(),
        )

        onNodeWithTag("tabs").assertWidthIsEqualTo(300.dp)
    }

    private fun ComposeUiTest.dragQuarterPage() {
        onNodeWithTag("tabs").performTouchInput {
            down(Offset(width * 0.75f, height - 10f))
            moveBy(Offset(-width / 4f - touchSlop, 0f))
        }
        waitForIdle()
    }

    private fun ComposeUiTest.tabsHeight(): Dp {
        return onNodeWithTag("tabs")
            .getUnclippedBoundsInRoot()
            .let { it.bottom - it.top }
    }

    private fun ComposeUiTest.setTabsContent(
        dynamicHeight: Boolean = false,
        items: List<DivTabs.Item> = heights.mapIndexed { index, height ->
            tabItem(
                title = "Tab $index",
                div = custom(height = fixed(height), type = "page-$index"),
            )
        },
        width: DivSize = fixed(300),
    ) {
        setContentWithDivContext(configuration) {
            touchSlop = LocalViewConfiguration.current.touchSlop
            DivView(
                data = data(
                    tabs(
                        dynamicHeight = constant(dynamicHeight),
                        id = "tabs",
                        items = items,
                        selectedTab = intExpression("@{selected_tab}"),
                        width = width,
                    )
                ),
                modifier = Modifier.wrapContentWidth(unbounded = true),
            )
        }
        waitForIdle()
        initialHeight = tabsHeight()
    }
}
