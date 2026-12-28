package com.yandex.div.compose.views.pager

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivPageContentSize
import com.yandex.div.model.DivPagerLayoutMode
import com.yandex.div.model.DivVisibility
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.visibilityExpression
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PagerItemCountTest : ComposeTestBase() {
    private val itemCount = Variable.IntegerVariable("count", -1)
    private val visibility = Variable.StringVariable("visibility", "visible")
    private val reporter = TestReporter()
    private val controller = DivVariableController().apply {
        declare(itemCount)
        declare(visibility)
    }
    private val configuration = divConfiguration {
        reporter = this@PagerItemCountTest.reporter
        variableController = controller
    }

    @Test
    fun `count includes invisible pages and excludes gone pages`() = runComposeUiTest {
        setPagerContent(testPager(items = listOf(
            text(text = "Visible"),
            text(text = "Invisible", visibility = constant(DivVisibility.INVISIBLE)),
            text(text = "Gone", visibility = constant(DivVisibility.GONE)),
        )))

        assertEquals(2L, itemCount.getValue())
    }

    @Test
    fun `count is available to side effects of the same composition`() = runComposeUiTest {
        var firstCount: Any? = null
        val content = data(testPager())
        setContentWithDivContext(configuration) {
            DivView(content)
            SideEffect {
                if (firstCount == null) firstCount = itemCount.getValue()
            }
        }
        waitForIdle()

        assertEquals(1L, firstCount)
    }

    @Test
    fun `count is zero when items are absent`() = runComposeUiTest {
        setPagerContent(testPager(items = null))

        assertEquals(0L, itemCount.getValue())
    }

    @Test
    fun `count becomes zero when the last page is gone`() = runComposeUiTest {
        setPagerContent(testPager())

        visibility.set("gone")
        waitForIdle()

        assertEquals(0L, itemCount.getValue())
    }

    @Test
    fun `count increases when a gone page is restored`() = runComposeUiTest {
        visibility.set("gone")
        setPagerContent(testPager())

        visibility.set("visible")
        waitForIdle()

        assertEquals(1L, itemCount.getValue())
    }

    @Test
    fun `count keeps an invisible page`() = runComposeUiTest {
        setPagerContent(testPager())

        visibility.set("invisible")
        waitForIdle()

        assertEquals(1L, itemCount.getValue())
    }

    @Test
    fun `count excludes virtual pages in infinite scroll`() = runComposeUiTest {
        setPagerContent(testPager(infiniteScroll = true))

        assertEquals(1L, itemCount.getValue())
    }

    @Test
    fun `count writes the variable in the pager scope`() = runComposeUiTest {
        setPagerContent(container(
            variables = listOf(variable("count", -2)),
            items = listOf(testPager(), text(text = expression("Local count: @{count}"))),
        ))

        onNodeWithText("Local count: 1").assertIsDisplayed()
        assertEquals(-1L, itemCount.getValue())
    }

    @Test
    fun `missing count variable is reported`() = runComposeUiTest {
        reporter.failOnError = false

        setPagerContent(testPager(itemCountVariable = "missing"))

        assertEquals("Variable 'missing' is missing.", reporter.lastError)
    }

    @Test
    fun `non integer count variable is reported`() = runComposeUiTest {
        reporter.failOnError = false

        setPagerContent(testPager(itemCountVariable = "visibility"))

        assertEquals("variable [visibility] is not an integer variable", reporter.lastError)
    }

    @Test
    fun `parent visibility remains reactive with unrelated page variables`() = runComposeUiTest {
        setPagerContent(testPager(items = listOf(text(
            text = "Page",
            variables = listOf(variable("title", "Local title")),
            visibility = visibilityExpression("@{visibility}"),
        ))))

        visibility.set("gone")
        waitForIdle()

        assertEquals(0L, itemCount.getValue())
    }

    @Test
    fun `count is written to the new variable when data is replaced`() = runComposeUiTest {
        val replacementCount = Variable.IntegerVariable("replacement_count", -2)
        controller.declare(replacementCount)
        val content = mutableStateOf(data(testPager()))
        setContentWithDivContext(configuration) { DivView(content.value) }
        waitForIdle()

        content.value = data(testPager(itemCountVariable = "replacement_count"))
        waitForIdle()

        assertEquals(1L, replacementCount.getValue())
    }

    @Test
    fun `count reflects current visibility when pager reenters composition`() = runComposeUiTest {
        val showPager = mutableStateOf(true)
        val content = data(testPager())
        setContentWithDivContext(configuration) {
            if (showPager.value) DivView(content)
        }
        waitForIdle()
        showPager.value = false
        waitForIdle()
        visibility.set("gone")

        showPager.value = true
        waitForIdle()

        assertEquals(0L, itemCount.getValue())
    }

    private fun testPager(
        items: List<Div>? = listOf(
            text(text = "Page", visibility = visibilityExpression("@{visibility}")),
        ),
        itemCountVariable: String = "count",
        infiniteScroll: Boolean = false,
    ): Div = pager(
        height = fixed(constant(100L)),
        id = "pager",
        infiniteScroll = infiniteScroll,
        itemCountVariable = itemCountVariable,
        items = items,
        layoutMode = DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
        width = fixed(constant(300L)),
    )

    private fun ComposeUiTest.setPagerContent(content: Div) {
        setDivContent(configuration, content)
        waitForIdle()
    }
}
