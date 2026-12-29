package com.yandex.div.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.Div
import com.yandex.div.model.DivChangeBoundsTransition
import com.yandex.div.model.DivChangeTransition
import com.yandex.div.model.DivCollectionItemBuilder
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivData
import com.yandex.div.model.DivPageContentSize
import com.yandex.div.model.DivPager
import com.yandex.div.model.DivPagerLayoutMode
import com.yandex.div.model.DivPatch
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.parser.json.fromJson
import com.yandex.div.render.common.pager.PagerItemWindow
import com.yandex.div.test.model.action
import com.yandex.div.test.model.change
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.wrapContent
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivViewWithPatchTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val reporter = TestReporter()

    private val divContext = createDivContext(
        divConfiguration {
            reporter = this@DivViewWithPatchTest.reporter
            actionHandler = this@DivViewWithPatchTest.actionHandler
        }
    )

    @Test
    fun `state bounds use the geometry after a patch replaces the source subtree`() = runComposeUiTest {
        fun source(width: Int) = container(
            id = "source",
            items = listOf(container(id = "box", width = fixed(width), height = fixed(20))),
        )
        val data = data(state(id = "switcher", states = listOf(
            state(stateId = "first", div = source(30)),
            state(stateId = "second", div = container(
                id = "box", width = fixed(120), height = fixed(20),
                transitionChange = DivChangeTransition.Bounds(DivChangeBoundsTransition(startDelay = constant(192L))),
            )),
        )))
        setDivContent(divContext, data)
        val box = onNodeWithTag("box")
        assertEquals(30.dp, box.getUnclippedBoundsInRoot().right)
        assertTrue(applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("source", listOf(source(60)))))))
        assertEquals(60.dp, box.getUnclippedBoundsInRoot().right)

        mainClock.autoAdvance = false
        runOnIdle {
            divContext.getViewContext(data).component.stateStorage.setActiveState(DivStatePath.parse("0/switcher/second"))
        }
        mainClock.advanceTimeBy(96)
        assertEquals(60.dp, box.getUnclippedBoundsInRoot().right)
        mainClock.advanceTimeBy(512)
        assertEquals(120.dp, box.getUnclippedBoundsInRoot().right)
    }

    @Test
    fun `patch replaces a child in the rendered container`() = runComposeUiTest {
        val data = data(container(items = listOf(text(id = "target", text = "Before"))))
        setDivContent(divContext, data)

        assertTrue(applyPatch(data, DivPatch(changes = listOf(
            DivPatch.Change("target", listOf(text(id = "target", text = "After")))
        ))))

        onNodeWithTag("target").assertTextEquals("After")
    }

    @Test
    fun `omitted patch items remove a child`() = runComposeUiTest {
        val data = data(container(items = listOf(
            text(id = "target", text = "Remove"), text(id = "sibling", text = "Keep")
        )))
        setDivContent(divContext, data)

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target"))))

        onNodeWithTag("target").assertDoesNotExist()
        onNodeWithTag("sibling").assertTextEquals("Keep")
    }

    @Test
    fun `patch removal of active state falls back to the first remaining state`() = runComposeUiTest {
        val data = data(
            state(
                id = "switcher",
                states = listOf(
                    state(
                        stateId = "first",
                        div = text(
                            id = "first",
                            text = "First",
                            action = action(url = "div-action://set_state?state_id=0/switcher/second")
                        )
                    ),
                    state(stateId = "second", div = text(id = "target", text = "Second"))
                )
            )
        )
        setDivContent(divContext, data)
        onNodeWithTag("first").performClick()
        onNodeWithTag("target").assertTextEquals("Second")
        reporter.failOnError = false

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target"))))

        onNodeWithTag("first").assertTextEquals("First")
        assertEquals(listOf("State with id 'second' not found"), reporter.errors)
    }

    @Test
    fun `multiple patch items expand a child slot`() = runComposeUiTest {
        val data = data(container(items = listOf(text(id = "target", text = "Before"))))
        setDivContent(divContext, data)

        applyPatch(
            data,
            DivPatch(
                changes = listOf(
                    DivPatch.Change(
                        "target",
                        listOf(
                            text(id = "first", text = "First"),
                            text(id = "second", text = "Second")
                        )
                    )
                )
            )
        )

        onNodeWithTag("first").assertTextEquals("First")
        onNodeWithTag("second").assertTextEquals("Second")
        onNodeWithTag("target").assertDoesNotExist()
    }

    @Test
    fun `partial patch applies found changes and runs only success actions`() = runComposeUiTest {
        val data = data(container(items = listOf(text(id = "target", text = "Before"))))
        setDivContent(divContext, data)

        assertTrue(applyPatch(data, DivPatch(
            changes = listOf(
                DivPatch.Change("target", listOf(text(id = "target", text = "After"))),
                DivPatch.Change("missing")
            ),
            onAppliedActions = listOf(action(id = "applied")),
            onFailedActions = listOf(action(id = "failed"))
        )))

        onNodeWithTag("target").assertTextEquals("After")
        assertEquals(listOf(actionData(id = "applied", source = DivActionSource.PATCH)), actionHandler.handledActions)
    }

    @Test
    fun `transactional patch rolls back found changes and runs only failure actions`() = runComposeUiTest {
        val data = data(container(items = listOf(text(id = "target", text = "Before"))))
        setDivContent(divContext, data)

        assertFalse(applyPatch(data, DivPatch(
            changes = listOf(
                DivPatch.Change("target", listOf(text(id = "target", text = "After"))),
                DivPatch.Change("missing")
            ),
            mode = constant(DivPatch.Mode.TRANSACTIONAL),
            onAppliedActions = listOf(action(id = "applied")),
            onFailedActions = listOf(action(id = "failed"))
        )))

        onNodeWithTag("target").assertTextEquals("Before")
        assertEquals(listOf(actionData(id = "failed", source = DivActionSource.PATCH)), actionHandler.handledActions)
    }

    @Test
    fun `patch mode expression uses the card variable scope`() = runComposeUiTest {
        val data = data(text(id = "target", text = "Before"), variables = listOf(variable("mode", "transactional")))
        setDivContent(divContext, data)
        val patch = DivPatch.fromJson(DivParsingEnvironment({ throw it }), JsonObject("""
            {"mode":"@{mode}","changes":[{"id":"missing"}]}
        """))

        assertFalse(applyPatch(data, patch))

        onNodeWithTag("target").assertTextEquals("Before")
    }

    @Test
    fun `success actions update card variables in order`() = runComposeUiTest {
        val data = data(text(id = "target", text = expression("@{result}")), variables = listOf(variable("result", "Before")))
        setDivContent(divContext, data)

        applyPatch(data, DivPatch(
            changes = listOf(DivPatch.Change("missing")),
            onAppliedActions = listOf(
                action(url = "div-action://set_variable?name=result&value=First"),
                action(url = "div-action://set_variable?name=result&value=Ignored", isEnabled = false),
                action(url = "div-action://set_variable?name=result&value=Last")
            )
        ))

        onNodeWithTag("target").assertTextEquals("Last")
    }

    @Test
    fun `subsequent patch targets the previously inserted node`() = runComposeUiTest {
        val data = data(text(id = "original", text = "Before"))
        setDivContent(divContext, data)
        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("original", listOf(text(id = "inserted", text = "First"))))))

        assertTrue(applyPatch(data, DivPatch(
            changes = listOf(DivPatch.Change("inserted", listOf(text(id = "final", text = "Second")))),
            mode = constant(DivPatch.Mode.TRANSACTIONAL)
        )))

        onNodeWithTag("final").assertTextEquals("Second")
    }

    @Test
    fun `patch preserves changed ancestor local variables for new descendants`() = runComposeUiTest {
        val data = data(container(
            variables = listOf(variable("counter", 1)),
            items = listOf(
                text(id = "counter", text = expression("@{counter}"), action = action(url = "div-action://set_variable?name=counter&value=7")),
                text(id = "target", text = "Before")
            )
        ))
        setDivContent(divContext, data)
        onNodeWithTag("counter").performClick()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(id = "inserted", text = expression("@{counter}"))
        )))))

        onNodeWithTag("inserted").assertTextEquals("7")
    }

    @Test
    fun `patch preserves local variables of unchanged descendants`() = runComposeUiTest {
        val data = data(container(items = listOf(
            text(id = "target", text = "Before"),
            text(id = "counter", text = expression("@{counter}"), variables = listOf(variable("counter", 1)),
                action = action(url = "div-action://set_variable?name=counter&value=7"))
        )))
        setDivContent(divContext, data)
        onNodeWithTag("counter").performClick()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target"))))

        onNodeWithTag("counter").assertTextEquals("7")
    }

    @Test
    fun `patch survives leaving and returning to composition`() = runComposeUiTest {
        val data = data(text(id = "target", text = "Before"))
        val visible = mutableStateOf(true)
        setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                if (visible.value) DivView(data)
            }
        }
        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(text(id = "target", text = "After"))))))
        runOnIdle { visible.value = false }
        waitForIdle()

        runOnIdle { visible.value = true }

        onNodeWithTag("target").assertTextEquals("After")
    }

    @Test
    fun `unchanged gallery keeps its scroll when a preceding child expands`() = runComposeUiTest {
        assertGalleryKeepsScrollWhenPrecedingChildExpands(container(items = galleryAfterTarget()))
    }

    @Test
    fun `unchanged gallery keeps its scroll when a preceding wrap child expands`() = runComposeUiTest {
        assertGalleryKeepsScrollWhenPrecedingChildExpands(
            container(layoutMode = DivContainer.LayoutMode.WRAP, items = galleryAfterTarget())
        )
    }

    @Test
    fun `unchanged gallery keeps its scroll when a preceding overlap child expands`() = runComposeUiTest {
        assertGalleryKeepsScrollWhenPrecedingChildExpands(
            container(orientation = DivContainer.Orientation.OVERLAP, items = galleryAfterTarget())
        )
    }

    @Test
    fun `unchanged gallery keeps its scroll when a patch adds the first scoped sibling`() = runComposeUiTest {
        val data = data(container(items = listOf(
            text(id = "target", text = "Before"),
            gallery(id = "gallery", width = fixed(200), height = fixed(100), items = List(10) {
                text(id = "page$it", text = constant("Page $it"), width = fixed(100))
            })
        )))
        setDivContent(divContext, data)
        onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("gallery"))).performScrollToIndex(5)
        onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(text = expression("@{title}"), variables = listOf(variable("title", "After")))
        )))))

        onNodeWithText("After").assertIsDisplayed()
        onNodeWithTag("page5").assertIsDisplayed()
    }

    @Test
    fun `nested gallery keeps its scroll when a preceding non-scrollable gallery item expands`() = runComposeUiTest {
        val data = data(gallery(width = wrapContent(), height = fixed(100), items = listOf(
            text(id = "target", text = constant("Before"), width = fixed(20)),
            gallery(id = "gallery", width = fixed(200), height = fixed(100), items = List(10) {
                text(id = "page$it", text = constant("Page $it"), width = fixed(100))
            })
        )))
        setDivContent(divContext, data)
        onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("gallery"))).performScrollToIndex(5)
        onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(text = constant("First"), width = fixed(20)), text(text = constant("Second"), width = fixed(20))
        )))))

        onNodeWithTag("page5").assertIsDisplayed()
    }

    @Test
    fun `root deletion is rejected and invokes failure actions`() = runComposeUiTest {
        reporter.failOnError = false
        val data = data(text(id = "root", text = "Keep"))
        setDivContent(divContext, data)

        assertFalse(applyPatch(data, DivPatch(
            changes = listOf(DivPatch.Change("root")),
            onFailedActions = listOf(action(id = "failed"))
        )))

        onNodeWithText("Keep").assertIsDisplayed()
        assertEquals("Patch contains empty or invalid div for state '0'!", reporter.lastError)
        assertEquals(listOf(actionData(id = "failed", source = DivActionSource.PATCH)), actionHandler.handledActions)
    }

    @Test
    fun `patch preserves the visible gallery item when preceding items are removed`() = runComposeUiTest {
        val data = data(gallery(id = "gallery", width = fixed(200), height = fixed(100), items = List(10) {
            text(id = "page$it", text = constant("Page $it"), width = fixed(100))
        }))
        setDivContent(divContext, data)
        onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("gallery"))).performScrollToIndex(5)

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("page0"))))

        onNodeWithTag("page5").assertIsDisplayed()
    }

    @Test
    fun `explicitly replaced node gets new local variables`() = runComposeUiTest {
        val data = data(text(id = "counter", text = expression("@{counter}"), variables = listOf(variable("counter", 1)),
            action = action(url = "div-action://set_variable?name=counter&value=7")))
        setDivContent(divContext, data)
        onNodeWithTag("counter").performClick()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("counter", listOf(
            text(id = "counter", text = expression("@{counter}"), variables = listOf(variable("counter", 2)))
        )))))

        onNodeWithTag("counter").assertTextEquals("2")
    }

    @Test
    fun `patches are isolated between cards sharing a context`() = runComposeUiTest {
        val first = data(text(id = "target", text = "First"))
        val second = data(text(id = "target", text = "Second"))
        setDivContent(divContext, second)

        applyPatch(first, DivPatch(changes = listOf(DivPatch.Change("target", listOf(text(id = "target", text = "Patched"))))))

        onNodeWithTag("target").assertTextEquals("Second")
    }

    @Test
    fun `patch applied before composition is rendered`() = runComposeUiTest {
        val data = data(text(id = "target", text = "Before"))
        applyPatch(data, DivPatch(
            changes = listOf(DivPatch.Change("target", listOf(text(id = "target", text = "After")))),
            onAppliedActions = listOf(action(id = "applied"))
        ))
        var actionsAtFirstLayout: Int? = null

        setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                DivView(data, Modifier.onGloballyPositioned {
                    if (actionsAtFirstLayout == null) actionsAtFirstLayout = actionHandler.handledActions.size
                })
            }
        }

        onNodeWithTag("target").assertTextEquals("After")
        assertEquals(0, actionsAtFirstLayout)
        assertEquals(listOf(actionData(id = "applied", source = DivActionSource.PATCH)), actionHandler.handledActions)
    }

    @Test
    fun `removed local trigger stops observing card variables`() = runComposeUiTest {
        val data = data(
            container(items = listOf(
                text(
                    id = "target",
                    text = "Remove",
                    triggers = listOf(trigger(action(id = "triggered"), condition = "@{condition == 1}"))
                ),
                text(id = "button", text = "Trigger", action = action(url = "div-action://set_variable?name=condition&value=1"))
            )),
            variables = listOf(variable("condition", 0))
        )
        setDivContent(divContext, data)

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target"))))
        onNodeWithTag("target").assertDoesNotExist()
        onNodeWithTag("button").performClick()

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `ancestor trigger does not restart after patching its child`() = runComposeUiTest {
        val data = data(Div.Container(DivContainer(
            items = listOf(text(id = "target", text = "Before")),
            variableTriggers = listOf(trigger(action(id = "triggered"), condition = "@{true}"))
        )))
        setDivContent(divContext, data)
        waitForIdle()
        assertEquals(listOf(actionData(id = "triggered", source = DivActionSource.TRIGGER)), actionHandler.handledActions)

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(text(text = "After"))))))

        onNodeWithText("After").assertIsDisplayed()
        assertEquals(listOf(actionData(id = "triggered", source = DivActionSource.TRIGGER)), actionHandler.handledActions)
    }

    @Test
    fun `removed local trigger stops before success actions run`() = runComposeUiTest {
        val data = data(
            container(items = listOf(text(
                id = "target",
                text = "Remove",
                triggers = listOf(trigger(action(id = "triggered"), condition = "@{condition == 1}"))
            ))),
            variables = listOf(variable("condition", 0))
        )
        setDivContent(divContext, data)
        waitForIdle()

        applyPatch(data, DivPatch(
            changes = listOf(DivPatch.Change("target")),
            onAppliedActions = listOf(
                action(url = "div-action://set_variable?name=condition&value=1"),
                action(id = "applied")
            )
        ))
        waitForIdle()

        assertEquals(listOf(actionData(id = "applied", source = DivActionSource.PATCH)), actionHandler.handledActions)
    }

    @Test
    fun `pager keeps its position when a preceding page is removed`() = runComposeUiTest {
        val data = data(Div.Pager(DivPager(
            id = "pager",
            width = fixed(200),
            height = fixed(100),
            defaultItem = constant(5L),
            layoutMode = DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
            items = List(10) { text(id = "page$it", text = constant("Page $it"), width = fixed(200)) }
        )))
        setDivContent(divContext, data)
        onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("page0"))))

        onNodeWithTag("page6").assertIsDisplayed()
    }

    @Test
    fun `the same patch can expand a gallery repeatedly`() = runComposeUiTest {
        val data = data(gallery(
            items = listOf(text(id = "target", text = "Before")),
            height = fixed(100)
        ))
        val patch = DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(id = "target", text = "After"),
            text(text = "Added")
        ))))
        setDivContent(divContext, data)

        applyPatch(data, patch)
        onNodeWithTag("target").assertTextEquals("After")
        applyPatch(data, patch)

        onNodeWithTag("target").assertTextEquals("After")
    }

    @Test
    fun `infinite pager keeps its position when a preceding page is removed`() = runComposeUiTest {
        val data = data(Div.Pager(DivPager(
            id = "pager",
            width = fixed(200),
            height = fixed(100),
            defaultItem = constant(5L),
            infiniteScroll = constant(true),
            layoutMode = DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
            items = List(10) { text(id = "page$it", text = constant("Page $it"), width = fixed(200)) }
        )))
        setDivContent(divContext, data)
        onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("page0"))))

        onNodeWithTag("page6").assertIsDisplayed()
    }

    @Test
    fun `offscreen patch preserves nested gallery scroll in the next pager cycle`() = runComposeUiTest {
        val data = data(Div.Pager(DivPager(
            id = "pager",
            width = fixed(200),
            height = fixed(100),
            infiniteScroll = constant(true),
            layoutMode = DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
            items = listOf(
                text(id = "target", text = constant("Before"), width = fixed(200)),
                text(text = constant("Page 1"), width = fixed(200)),
                gallery(id = "gallery", width = fixed(200), height = fixed(100), items = List(10) {
                    text(id = "item$it", text = constant("Item $it"), width = fixed(100))
                }),
                text(text = constant("Page 3"), width = fixed(200)),
                text(text = constant("Page 4"), width = fixed(200)),
            )
        )))
        setDivContent(divContext, data)
        val window = PagerItemWindow.virtuallyUnbounded(realItemCount = 5)
        onNode(
            hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("pager")) and
                !hasAnyAncestor(hasTestTag("gallery"))
        ).performScrollToIndex(window.rawIndex(2) + 5)
        onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("gallery"))).performScrollToIndex(5)
        onNodeWithTag("item5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(id = "target", text = constant("After"), width = fixed(200))
        )))))

        onNodeWithTag("item5").assertIsDisplayed()
    }

    @Test
    fun `reusing a patch resets variables of replaced descendants`() = runComposeUiTest {
        val data = data(text(id = "target", text = "Before"))
        val patch = DivPatch(changes = listOf(DivPatch.Change("target", listOf(container(
            id = "target",
            items = listOf(text(
                id = "counter",
                text = expression("@{counter}"),
                variables = listOf(variable("counter", 1)),
                action = action(url = "div-action://set_variable?name=counter&value=7")
            ))
        )))))
        setDivContent(divContext, data)
        applyPatch(data, patch)
        onNodeWithTag("counter").performClick()
        onNodeWithTag("counter").assertTextEquals("7")

        applyPatch(data, patch)

        onNodeWithTag("counter").assertTextEquals("1")
    }

    @Test
    fun `patch replaces every gallery item with the same id`() = runComposeUiTest {
        val data = data(gallery(
            width = fixed(200),
            height = fixed(100),
            items = List(2) { text(id = "target", text = constant("Before"), width = fixed(100)) }
        ))
        setDivContent(divContext, data)

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(text = constant("After"), width = fixed(100))
        )))))

        onAllNodesWithText("After").assertCountEquals(2)
    }

    @Test
    fun `patch occurrences have independent local variables`() = runComposeUiTest {
        val data = data(container(items = List(2) { text(id = "target", text = "Before") }))
        setDivContent(divContext, data)
        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(
                id = "counter",
                text = expression("@{counter}"),
                variables = listOf(variable("counter", 1)),
                action = action(url = "div-action://set_variable?name=counter&value=7")
            )
        )))))

        onAllNodesWithTag("counter")[0].performClick()

        onAllNodesWithTag("counter")[0].assertTextEquals("7")
        onAllNodesWithTag("counter")[1].assertTextEquals("1")
    }

    @Test
    fun `copied ancestor keeps its key before recomposition`() = runComposeUiTest {
        val parent = container(items = listOf(text(id = "target", text = "Before")))
        val data = data(parent)
        setDivContent(divContext, data)

        runOnIdle {
            val compositionKeyStorage = divContext.getViewContext(data).component
                .compositionKeyStorage
            val key = compositionKeyStorage.get(parent.value())
            runBlocking {
                divContext.patcher.applyPatch(
                    data = data,
                    patch = DivPatch(
                        changes = listOf(
                            change(
                                id = "target",
                                items = listOf(text(text = "After")),
                            )
                        )
                    )
                )
            }

            assertEquals(key, compositionKeyStorage.get(parent.value()))
        }
    }

    @Test
    fun `stale ancestor lookup does not restart its trigger before recomposition`() = runComposeUiTest {
        val parent = Div.Container(DivContainer(
            items = listOf(text(id = "target", text = "Before")),
            variableTriggers = listOf(trigger(action(id = "triggered"), condition = "@{true}"))
        ))
        val data = data(parent)
        setDivContent(divContext, data)

        runOnIdle {
            val viewContext = divContext.getViewContext(data)
            runBlocking {
                divContext.patcher.applyPatch(data, DivPatch(changes = listOf(DivPatch.Change(
                    "target", listOf(text(text = "After"))
                ))))
            }
            viewContext.getLocalComponent(parent.value(), viewContext.rootLocalComponent)
        }

        waitForIdle()
        assertEquals(listOf(actionData(id = "triggered", source = DivActionSource.TRIGGER)), actionHandler.handledActions)
    }

    @Test
    fun `patched state occurrences have independent triggers`() = runComposeUiTest {
        val data = data(container(items = List(2) { index ->
            state(
                id = "state$index",
                states = listOf(state(div = text(id = "target", text = "Before"), stateId = "initial"))
            )
        }))
        setDivContent(divContext, data)

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(text(
            text = "After",
            triggers = listOf(trigger(action(id = "triggered"), condition = "@{true}"))
        ))))))

        waitForIdle()
        assertEquals(List(2) { actionData(id = "triggered", source = DivActionSource.TRIGGER) }, actionHandler.handledActions)
    }

    @Test
    fun `ancestor first composed from stale data keeps its component in the updated tree`() = runComposeUiTest {
        val parent = Div.Container(DivContainer(
            items = listOf(text(id = "target", text = "Before")),
            variableTriggers = listOf(trigger(action(id = "triggered"), condition = "@{true}"))
        ))
        val data = data(parent)
        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(text(text = "After"))))))
        runOnIdle {
            val viewContext = divContext.getViewContext(data)
            viewContext.getLocalComponent(parent.value(), viewContext.rootLocalComponent)
        }

        setDivContent(divContext, data)

        onNodeWithText("After").assertIsDisplayed()
        assertEquals(listOf(actionData(id = "triggered", source = DivActionSource.TRIGGER)), actionHandler.handledActions)
    }

    @Test
    fun `patch during gallery drag preserves the visible card scope`() = runComposeUiTest {
        val card = Div.Container(DivContainer(
            width = fixed(100),
            variables = listOf(variable("counter", 1)),
            variableTriggers = listOf(trigger(action(id = "triggered"), condition = "@{true}")),
            items = listOf(
                text(id = "counter", text = expression("@{counter}"),
                    action = action(url = "div-action://set_variable?name=counter&value=7")),
                text(id = "target", text = "Before")
            )
        ))
        val data = data(gallery(
            id = "gallery", width = fixed(200), height = fixed(100),
            items = List(30) { text(text = constant("Before $it"), width = fixed(100)) } + card +
                List(5) { text(text = constant("After $it"), width = fixed(100)) }
        ))
        val patch = DivPatch(changes = listOf(DivPatch.Change("target", listOf(text(text = "Patched")))))
        var patchOnMove = false
        var applied = false
        setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                DivView(data, Modifier.pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (patchOnMove && event.changes.any { it.positionChanged() }) {
                                val viewContext = divContext.getViewContext(data)
                                applied = viewContext.component.patchCoordinator.applyPatch(patch)
                                patchOnMove = false
                            }
                        }
                    }
                })
            }
        }
        onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("gallery"))).performScrollToIndex(29)
        onNodeWithTag("counter").performClick()
        onNodeWithTag("gallery").performTouchInput {
            down(Offset(width - 1f, height / 2f))
            moveBy(Offset(-70f, 0f))
        }
        val previousPosition = onNodeWithTag("counter").fetchSemanticsNode().positionInRoot.x
        runOnIdle { patchOnMove = true }

        onNodeWithTag("gallery").performTouchInput {
            moveBy(Offset(-70f, 0f))
            cancel()
        }

        assertTrue(applied)
        onNodeWithTag("counter").assertTextEquals("7")
        assertTrue(onNodeWithTag("counter").fetchSemanticsNode().positionInRoot.x < previousPosition)
        assertEquals(listOf(actionData(id = "triggered", source = DivActionSource.TRIGGER)), actionHandler.handledActions)
    }

    @Test
    fun `pager does not repeat selected actions when a preceding page is removed`() = runComposeUiTest {
        val data = pagerWithSelectedActions()
        setDivContent(divContext, data)
        onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("page0"))))
        waitForIdle()

        assertEquals(listOf(actionData(id = "page5", source = DivActionSource.SELECTION)), actionHandler.handledActions)
    }

    @Test
    fun `infinite pager does not repeat selected actions when a preceding page expands`() = runComposeUiTest {
        val data = pagerWithSelectedActions(infiniteScroll = true)
        setDivContent(divContext, data)
        onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("page0", listOf(
            text(text = constant("First"), width = fixed(200)),
            text(text = constant("Second"), width = fixed(200))
        )))))
        waitForIdle()

        assertEquals(listOf(actionData(id = "page5", source = DivActionSource.SELECTION)), actionHandler.handledActions)
    }

    @Test
    fun `pager does not run selected actions when the selected page is replaced`() = runComposeUiTest {
        val data = pagerWithSelectedActions()
        setDivContent(divContext, data)
        onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("page5", listOf(text(
            text = constant("Replacement"), width = fixed(200), selectedActions = listOf(action(id = "replacement"))
        ))))))
        waitForIdle()

        onNodeWithText("Replacement").assertIsDisplayed()
        assertEquals(listOf(actionData(id = "page5", source = DivActionSource.SELECTION)), actionHandler.handledActions)
    }

    private fun pagerWithSelectedActions(infiniteScroll: Boolean = false): DivData {

        return data(
            Div.Pager(
                DivPager(
                    id = "pager",
                    width = fixed(200),
                    height = fixed(100),
                    defaultItem = constant(5L),
                    infiniteScroll = constant(infiniteScroll),
                    layoutMode = DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
                    items = List(10) {
                        text(
                            id = "page$it",
                            text = constant("Page $it"),
                            width = fixed(200),
                            selectedActions = listOf(action(id = "page$it"))
                        )
                    }
                )
            )
        )
    }

    @Test
    fun `builder items start with fresh state when a patch replaces their container`() = runComposeUiTest {
        // A replaced element is a new model: its local components and composition keys start
        // over, as they do for static children.
        val target = {
            container(id = "target", itemBuilder = itemBuilder(
                data = jsonArray(jsonObject()),
                prototypes = listOf(prototype(id = constant("item"), div = text(
                    text = expression("@{local}"),
                    variables = listOf(variable("local", "initial")),
                    action = action(url = "div-action://set_variable?name=local&value=changed")
                )))
            ))
        }
        val data = data(target())
        setDivContent(divContext, data)
        onNodeWithTag("item").performClick()
        onNodeWithTag("item").assertTextEquals("changed")

        applyPatch(data, DivPatch(changes = listOf(
            DivPatch.Change("target", listOf(target()))
        )))

        onNodeWithTag("item").assertTextEquals("initial")
    }

    @Test
    fun `builder items start with fresh state when a patch replaces their container with the same builder`() =
        runComposeUiTest {
        val items = itemBuilder(
            data = jsonArray(jsonObject()),
            prototypes = listOf(prototype(id = constant("item"), div = text(
                text = expression("@{local}"),
                variables = listOf(variable("local", "initial")),
                action = action(url = "div-action://set_variable?name=local&value=changed")
            )))
        )
        val target = { container(id = "target", itemBuilder = items) }
        val data = data(target())
        setDivContent(divContext, data)
        onNodeWithTag("item").performClick()
        onNodeWithTag("item").assertTextEquals("changed")

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(target())))))

        onNodeWithTag("item").assertTextEquals("initial")
    }

    @Test
    fun `builder pages keep local state when a patch copies their pager`() = runComposeUiTest {
        val data = data(pager(
            itemBuilder = editablePages(count = 2),
            items = listOf(text(id = "target", text = "before")),
            width = fixed(200)
        ))
        setDivContent(divContext, data)
        onNodeWithTag("page0").performClick()
        onNodeWithTag("page0").assertTextEquals("changed")
        val pager = onNode(hasScrollToIndexAction())

        assertTrue(applyPatch(data, DivPatch(
            changes = listOf(DivPatch.Change("target", listOf(text(text = "after")))),
            mode = constant(DivPatch.Mode.TRANSACTIONAL)
        )))
        pager.performScrollToIndex(1)
        pager.performScrollToIndex(0)

        onNodeWithTag("page0").assertTextEquals("changed")
    }

    @Test
    fun `builder pages start with fresh state when a patch replaces their pager with the same builder`() =
        runComposeUiTest {
        val pages = editablePages(count = 1)
        val target = { pager(id = "target", itemBuilder = pages, width = fixed(200)) }
        val data = data(target())
        setDivContent(divContext, data)
        onNodeWithTag("page0").performClick()
        onNodeWithTag("page0").assertTextEquals("changed")

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(target())))))

        onNodeWithTag("page0").assertTextEquals("initial")
    }

    private fun galleryAfterTarget(): List<Div> = listOf(
        text(id = "target", text = "Before"),
        gallery(id = "gallery", width = fixed(200), height = fixed(100), items = List(10) {
            text(id = "page$it", text = constant("Page $it"), width = fixed(100))
        })
    )

    private fun ComposeUiTest.assertGalleryKeepsScrollWhenPrecedingChildExpands(content: Div) {
        val data = data(content)
        setDivContent(divContext, data)
        onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("gallery")))
            .performScrollToIndex(5)
        onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(text = "First"), text(text = "Second")
        )))))

        onNodeWithTag("page5").assertIsDisplayed()
    }

    private fun ComposeUiTest.applyPatch(data: DivData, patch: DivPatch): Boolean = runOnIdle {
        runBlocking { divContext.patcher.applyPatch(data, patch) }
    }

    private fun editablePages(count: Int): DivCollectionItemBuilder = itemBuilder(
        data = JsonArray { repeat(count) { add(jsonObject("id" to "page$it")) } },
        prototypes = listOf(prototype(id = expression("@{it.getString('id')}"), div = text(
            text = expression("@{local}"),
            variables = listOf(variable("local", "initial")),
            action = action(url = "div-action://set_variable?name=local&value=changed"),
            width = fixed(200)
        )))
    )
}
