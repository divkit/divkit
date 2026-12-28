package com.yandex.div.compose.views.pager

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.core.json.JsonArray
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivActionScrollDestination
import com.yandex.div.model.DivCollectionItemBuilder
import com.yandex.div.model.DivData
import com.yandex.div.model.DivVariable
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.ItemIdDestination
import com.yandex.div.model.expression.Expression
import com.yandex.div.render.common.pager.PagerItemWindow
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.arrayExpression
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.scrollToAction
import com.yandex.div.test.model.text
import com.yandex.div.test.model.uriExpression
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.visibilityExpression
import kotlin.test.Test
import kotlin.test.assertEquals

private const val PAGE_WIDTH = 300

@OptIn(ExperimentalTestApi::class)
class DivViewWithPagerItemBuilderTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val reporter = TestReporter()
    private val variableController = DivVariableController()
    private val divContext = createDivContext(
        divConfiguration {
            actionHandler = this@DivViewWithPagerItemBuilderTest.actionHandler
            reporter = this@DivViewWithPagerItemBuilderTest.reporter
            variableController = this@DivViewWithPagerItemBuilderTest.variableController
        }
    )

    @Test
    fun `pages are built from data with element and index constants`() = runComposeUiTest {
        setPagerContent(builtPager(
            data = constant(jsonArray(
                jsonObject("title" to "First"),
                jsonObject("title" to "Second")
            )),
            prototypes = listOf(prototype(
                div = page(text = expression("@{it.getString('title')} @{index}")),
                id = expression("page_@{index}")
            )),
            defaultItem = 1
        ))

        onNodeWithTag("page_1").assertTextEquals("Second 1")
    }

    @Test
    fun `item_count_variable counts the visible built pages`() = runComposeUiTest {
        val count = Variable.IntegerVariable("count", -1)
        variableController.declare(count)
        setPagerContent(pager(
            itemBuilder = itemBuilder(
                data = jsonArray(jsonObject(), jsonObject(), jsonObject()),
                prototypes = listOf(prototype(div = page(
                    visibility = visibilityExpression("@{index != 0 ? 'visible' : 'gone'}")
                )))
            ),
            itemCountVariable = "count"
        ))

        runOnIdle { assertEquals(2L, count.getValue()) }
    }

    @Test
    fun `selected_actions of a built page resolve its index`() = runComposeUiTest {
        setPagerContent(builtPager(
            data = constant(jsonArray(jsonObject(), jsonObject(), jsonObject())),
            prototypes = listOf(prototype(div = page(
                selectedActions = listOf(
                    action(url = uriExpression("divkit-test://select?page=@{index}"))
                )
            ))),
            defaultItem = 1
        ))

        runOnIdle { assertEquals(listOf("1"), selections()) }
    }

    @Test
    fun `data change does not rerun selected_actions of the current page`() = runComposeUiTest {
        val elements = Variable.ArrayVariable("elements", jsonArray(jsonObject("v" to 1)))
        variableController.declare(elements)
        setPagerContent(container(items = listOf(
            selectablePager(name = "anonymous", id = null),
            selectablePager(name = "identified", id = constant("page"))
        )))

        elements.set(jsonArray(jsonObject("v" to 2)))

        runOnIdle {
            assertEquals(listOf("anonymous_1", "identified_1"), selections())
        }
    }

    @Test
    fun `pager keeps its position without selected_actions when a page is inserted before the current one`() =
        runComposeUiTest {
            val elements = Variable.ArrayVariable("elements", elements(2))
            variableController.declare(elements)
            setPagerContent(indexedPager())

            elements.set(
                jsonArray(
                    jsonObject("id" to "new"),
                    jsonObject("id" to "page0"),
                    jsonObject("id" to "page1"),
                ),
            )

            onNodeWithTag("page0").assertIsDisplayed()
            runOnIdle { assertEquals(listOf("page1_1"), selections()) }
        }

    @Test
    fun `pager keeps its position without selected_actions when a page before the current one is removed`() =
        runComposeUiTest {
            val elements = Variable.ArrayVariable("elements", elements(3))
            variableController.declare(elements)
            setPagerContent(indexedPager())

            elements.set(jsonArray(jsonObject("id" to "page1"), jsonObject("id" to "page2")))

            onNodeWithTag("page2").assertIsDisplayed()
            runOnIdle { assertEquals(listOf("page1_1"), selections()) }
        }

    @Test
    fun `selected_actions of a page moved to a clamped position run when the current position is removed`() =
        runComposeUiTest {
            val elements = Variable.ArrayVariable("elements", elements(3))
            variableController.declare(elements)
            setPagerContent(indexedPager(defaultItem = 2))

            elements.set(jsonArray(jsonObject("id" to "page1"), jsonObject("id" to "page2")))

            onNodeWithTag("page2").assertIsDisplayed()
            runOnIdle { assertEquals(listOf("page2_2", "page2_1"), selections()) }
        }

    @Test
    fun `selected_actions of the current page with an id do not rerun when a page is added after it`() =
        runComposeUiTest {
            val elements = Variable.ArrayVariable("elements", elements(2))
            variableController.declare(elements)
            setPagerContent(indexedPager())

            elements.set(
                jsonArray(
                    jsonObject("id" to "page0"),
                    jsonObject("id" to "page1"),
                    jsonObject("id" to "new"),
                ),
            )

            runOnIdle { assertEquals(listOf("page1_1"), selections()) }
        }

    @Test
    fun `selected_actions of a swipe target run once when its index changes before the swipe settles`() =
        runComposeUiTest {
            val elements = Variable.ArrayVariable("elements", elements(2))
            variableController.declare(elements)
            setPagerContent(
                indexedPager(
                    defaultItem = 0,
                    selector = booleanExpression("@{it.getString('id') != 'skipped'}"),
                ),
            )
            waitForIdle()
            mainClock.autoAdvance = false

            onNodeWithTag("pager").performTouchInput {
                swipeLeft(startX = right - 1f, endX = left + 1f, durationMillis = 50)
            }
            mainClock.advanceTimeByFrame()
            elements.set(
                jsonArray(
                    jsonObject("id" to "skipped"),
                    jsonObject("id" to "page0"),
                    jsonObject("id" to "page1"),
                ),
            )
            mainClock.autoAdvance = true

            runOnIdle { assertEquals(listOf("page0_0", "page1_2"), selections()) }
        }

    @Test
    fun `page with an id keeps its state when a page inserted before it takes the current position`() =
        runComposeUiTest {
            val elements = Variable.ArrayVariable("elements", jsonArray(jsonObject("id" to "kept")))
            variableController.declare(elements)
            setPagerContent(editablePager())
            onNodeWithTag("kept").performClick()

            elements.set(jsonArray(jsonObject("id" to "new"), jsonObject("id" to "kept")))
            onNodeWithTag("new").assertIsDisplayed()
            onNode(hasScrollToIndexAction()).performScrollToIndex(1)

            onNodeWithTag("kept").assertIsDisplayed().assertTextEquals("changed kept 1")
        }

    @Test
    fun `page without an id gets fresh local state when its data changes`() = runComposeUiTest {
        val elements = Variable.ArrayVariable("elements", jsonArray(jsonObject("id" to "page")))
        variableController.declare(elements)
        setPagerContent(editablePager(id = null))
        onNodeWithText("initial page 0").performClick()
        onNodeWithText("changed page 0").assertExists()

        elements.set(jsonArray(jsonObject("id" to "page", "version" to 2)))

        onNodeWithText("initial page 0").assertIsDisplayed()
    }

    @Test
    fun `cycle copies of a built page share its local state in infinite scroll`() =
        runComposeUiTest {
            variableController.declare(Variable.ArrayVariable("elements", elements(3)))
            setPagerContent(editablePager(infiniteScroll = true))
            onNodeWithTag("page0").performClick()
            val window = PagerItemWindow.virtuallyUnbounded(realItemCount = 3)

            onNode(hasScrollToIndexAction()).performScrollToIndex(window.rawIndex(0) + 3)

            onNodeWithTag("page0").assertIsDisplayed().assertTextEquals("changed page0 0")
        }

    @Test
    fun `scroll to an item id reaches a built page`() = runComposeUiTest {
        val card = data(builtPager(
            data = constant(elements(5)),
            id = "pager",
            prototypes = listOf(prototype(div = page(), id = expression("page_@{index}")))
        ))
        setDivContent(divContext, card)
        onNodeWithTag("page_3").assertDoesNotExist()

        perform(card, scrollTo("page_3"))

        onNodeWithTag("page_3").assertIsDisplayed()
    }

    @Test
    fun `scroll to an id shared by pages built from a prototype without an id is reported`() =
        runComposeUiTest {
            reporter.failOnError = false
            val card = data(builtPager(
                data = constant(jsonArray(jsonObject(), jsonObject())),
                id = "pager",
                prototypes = listOf(prototype(div = page(id = "element")))
            ))
            setDivContent(divContext, card)

            perform(card, scrollTo("element"))

            assertEquals(
                listOf("Several items with id 'element' found in 'pager' for scroll_to action"),
                reporter.errors
            )
        }

    private fun ComposeUiTest.setPagerContent(content: Div) =
        setDivContent(divContext, data(content))

    private fun ComposeUiTest.perform(card: DivData, action: DivAction) {
        runOnIdle { divContext.debugFeatures.performAction(card, action) }
    }

    private fun selections(): List<String?> = actionHandler.handledActions
        .filter { it.source == DivActionSource.SELECTION }
        .map { it.url?.getQueryParameter("page") }
}

private fun scrollTo(itemId: String): DivAction = action(typed = scrollToAction(
    id = "pager",
    destination = DivActionScrollDestination.ItemId(ItemIdDestination(constant(itemId))),
    animated = false
))

private fun elements(count: Int) = JsonArray {
    repeat(count) { add(jsonObject("id" to "page$it")) }
}

private fun builtPager(
    data: Expression<JsonArray>,
    prototypes: List<DivCollectionItemBuilder.Prototype>,
    defaultItem: Long = 0,
    id: String? = null,
    infiniteScroll: Boolean = false,
): Div = pager(
    defaultItem = defaultItem,
    id = id,
    infiniteScroll = infiniteScroll,
    itemBuilder = itemBuilder(data = data, prototypes = prototypes),
    width = fixed(PAGE_WIDTH)
)

private fun editablePager(
    id: Expression<String>? = expression("@{it.getString('id')}"),
    infiniteScroll: Boolean = false,
): Div = builtPager(
    data = arrayExpression("@{elements}"),
    infiniteScroll = infiniteScroll,
    prototypes = listOf(prototype(
        div = page(
            action = action(url = "div-action://set_variable?name=local&value=changed"),
            text = expression("@{local} @{it.getString('id')} @{index}"),
            variables = listOf(variable("local", "initial"))
        ),
        id = id
    ))
)

private fun indexedPager(
    defaultItem: Long = 1,
    selector: Expression<Boolean>? = null,
): Div = builtPager(
    data = arrayExpression("@{elements}"),
    defaultItem = defaultItem,
    id = "pager",
    prototypes = listOf(prototype(
        div = page(selectedActions = listOf(
            action(url = uriExpression("divkit-test://select?page=@{it.getString('id')}_@{index}"))
        )),
        id = expression("@{it.getString('id')}"),
        selector = selector
    ))
)

private fun selectablePager(name: String, id: Expression<String>?): Div = builtPager(
    data = arrayExpression("@{elements}"),
    prototypes = listOf(prototype(
        div = page(selectedActions = listOf(
            action(url = uriExpression("divkit-test://select?page=${name}_@{it.getInteger('v')}"))
        )),
        id = id
    ))
)

private fun page(
    action: DivAction? = null,
    id: String? = null,
    selectedActions: List<DivAction>? = null,
    text: Expression<String> = constant("page"),
    variables: List<DivVariable>? = null,
    visibility: Expression<DivVisibility> = constant(DivVisibility.VISIBLE),
): Div = text(
    action = action,
    id = id,
    selectedActions = selectedActions,
    text = text,
    variables = variables,
    visibility = visibility,
    width = fixed(PAGE_WIDTH)
)
