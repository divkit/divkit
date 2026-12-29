package com.yandex.div.compose.views.pager

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.observer.DivComponentObserver
import com.yandex.div.compose.observer.events.DivPagerPageChangedEvent
import com.yandex.div.compose.observer.events.DivScrollDirection
import com.yandex.div.compose.rememberDivContext
import com.yandex.div.compose.setRestorableContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.model.DivPager
import com.yandex.div.model.DivPatch
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.text
import com.yandex.div.test.model.visibilityExpression
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PagerScrollObserverTest : ComposeTestBase() {
    private val events = mutableListOf<DivPagerPageChangedEvent>()
    private val lastPageVisibility = Variable.StringVariable("last_page_visibility", "visible")

    private val configuration = divConfiguration {
        componentObserver = object : DivComponentObserver {
            override fun onPagerPageChanged(event: DivPagerPageChangedEvent) {
                events.add(event)
            }
        }
        reporter = TestReporter()
        variableController = DivVariableController().apply {
            declare(lastPageVisibility)
        }
    }

    private lateinit var context: DivContext
    private lateinit var restoreState: () -> Unit

    private var card by mutableStateOf<DivData?>(null)

    @Test
    fun `reselecting the default page does not report a change`() = runComposeUiTest {
        setPagerContent(pagerCard(defaultItem = 1))

        perform("set_current_item?id=pager&item=1&animated=false")

        assertEquals(emptyList(), events)
    }

    @Test
    fun `swipe past the last page of an unnamed cyclic pager reports the first page going forward`() = runComposeUiTest {
        setPagerContent(pagerCard(pagerId = null, defaultItem = 2, infinite = true))

        onNode(hasScrollToIndexAction()).performTouchInput { swipeLeft() }
        waitForIdle()

        assertEquals(listOf(DivPagerPageChangedEvent("card", null, 0, DivScrollDirection.FORWARD)), events)
    }

    @Test
    fun `previous item before the first cyclic page reports the last page going back`() = runComposeUiTest {
        setPagerContent(pagerCard(infinite = true))

        perform("set_previous_item?id=pager&animated=false")

        assertEquals(listOf(DivPagerPageChangedEvent("card", "pager", 2, DivScrollDirection.BACKWARD)), events)
    }

    @Test
    fun `restoring the selected page does not report it again`() = runComposeUiTest {
        setPagerContent(pagerCard())
        perform("set_current_item?id=pager&item=2&animated=true")

        restoreState()

        onNodeWithText("2").assertIsDisplayed()
        assertEquals(listOf(DivPagerPageChangedEvent("card", "pager", 2, DivScrollDirection.FORWARD)), events)
    }

    @Test
    fun `replacement card reports only its own subsequent selection`() = runComposeUiTest {
        setPagerContent(pagerCard())
        runOnIdle { card = pagerCard(cardId = "replacement", pagerId = "other", defaultItem = 1) }
        waitForIdle()

        perform("set_current_item?id=other&item=2&animated=false")

        assertEquals(listOf(DivPagerPageChangedEvent("replacement", "other", 2, DivScrollDirection.FORWARD)), events)
    }

    @Test
    fun `hiding the selected last page reports the replacement selection`() = runComposeUiTest {
        setPagerContent(pagerCard(defaultItem = 2, items = pagesWithVariableLastItem()))

        runOnIdle { lastPageVisibility.set("gone") }
        waitForIdle()

        onNodeWithText("1").assertIsDisplayed()
        assertEquals(listOf(DivPagerPageChangedEvent("card", "pager", 1, DivScrollDirection.BACKWARD)), events)
    }

    @Test
    fun `hiding the selected last cyclic page reports the replacement selection`() = runComposeUiTest {
        setPagerContent(pagerCard(defaultItem = 2, infinite = true, items = pagesWithVariableLastItem()))

        runOnIdle { lastPageVisibility.set("gone") }
        waitForIdle()

        onNodeWithText("1").assertIsDisplayed()
        assertEquals(listOf(DivPagerPageChangedEvent("card", "pager", 1, DivScrollDirection.BACKWARD)), events)
    }

    @Test
    fun `remapping a cyclic window keeps the unchanged selection silent`() = runComposeUiTest {
        setPagerContent(pagerCard(defaultItem = 1, infinite = true, items = pagesWithVariableLastItem()))

        runOnIdle { lastPageVisibility.set("gone") }
        waitForIdle()

        onNodeWithText("1").assertIsDisplayed()
        assertEquals(emptyList(), events)
    }

    @Test
    fun `previous item after a silent cyclic remapping reports backward direction`() = runComposeUiTest {
        setPagerContent(pagerCard(defaultItem = 1, infinite = true, items = pagesWithVariableLastItem()))
        runOnIdle { lastPageVisibility.set("gone") }
        waitForIdle()

        perform("set_previous_item?id=pager&animated=false")

        assertEquals(listOf(DivPagerPageChangedEvent("card", "pager", 0, DivScrollDirection.BACKWARD)), events)
    }

    @Test
    fun `rebinding a card with the same ids does not report its initial selection`() = runComposeUiTest {
        setPagerContent(pagerCard(defaultItem = 2))

        runOnIdle {
            card = pagerCard(items = listOf(text(text = constant("replacement"), width = fixed(300))))
        }
        waitForIdle()

        onNodeWithText("replacement").assertIsDisplayed()
        assertEquals(emptyList(), events)
    }

    @Test
    fun `removing the selected page by patch reports the replacement selection`() = runComposeUiTest {
        val initial = pagerCard(
            defaultItem = 2,
            items = listOf(
                text(text = constant("0"), width = fixed(300)),
                text(text = constant("1"), width = fixed(300)),
                text(id = "last", text = constant("2"), width = fixed(300)),
            ),
        )
        setPagerContent(initial)

        runOnIdle {
            runBlocking {
                assertTrue(context.patcher.applyPatch(initial, DivPatch(listOf(DivPatch.Change("last")))))
            }
        }
        waitForIdle()

        onNodeWithText("1").assertIsDisplayed()
        assertEquals(listOf(DivPagerPageChangedEvent("card", "pager", 1, DivScrollDirection.BACKWARD)), events)
    }

    private fun pagesWithVariableLastItem(): List<Div> = listOf(
        text(text = constant("0"), width = fixed(300)),
        text(text = constant("1"), width = fixed(300)),
        text(
            text = constant("2"),
            width = fixed(300),
            visibility = visibilityExpression("@{last_page_visibility}"),
        ),
    )

    private fun pagerCard(
        cardId: String = "card",
        pagerId: String? = "pager",
        defaultItem: Long = 0,
        infinite: Boolean = false,
        items: List<Div> = List(3) { text(text = constant(it.toString()), width = fixed(300)) },
    ): DivData = data(pager(
        id = pagerId,
        width = fixed(300),
        height = fixed(100),
        items = items,
        defaultItem = defaultItem,
        infiniteScroll = infinite,
        scrollAxisAlignment = DivPager.ItemAlignment.START,
    ), logId = cardId)

    private fun ComposeUiTest.setPagerContent(initial: DivData) {
        card = initial
        restoreState = setRestorableContent {
            context = rememberDivContext(configuration)
            CompositionLocalProvider(LocalDivContext provides context) {
                card?.let { DivView(it) }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.perform(uri: String) {
        runOnIdle {
            context.debugFeatures.performAction(checkNotNull(card), action(url = "div-action://$uri"))
        }
        waitForIdle()
    }
}
