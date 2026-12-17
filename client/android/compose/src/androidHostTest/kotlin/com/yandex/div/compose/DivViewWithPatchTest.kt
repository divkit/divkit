package com.yandex.div.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import com.yandex.div.test.model.setStateAction
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.wrapContent
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class DivViewWithPatchTest {
    @get:Rule
    val rule = createComposeRule()

    private val actionHandler = TestExternalActionHandler()
    private val reporter = TestReporter()

    private val divContext = DivContext(
        getApplicationContext(),
        divConfiguration {
            reporter = this@DivViewWithPatchTest.reporter
            actionHandler = this@DivViewWithPatchTest.actionHandler
        }
    )

    @Test
    fun `state bounds use the geometry after a patch replaces the source subtree`() {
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
        setContent(data)
        val box = rule.onNodeWithTag("box")
        assertEquals(30.dp, box.getUnclippedBoundsInRoot().right)
        assertTrue(applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("source", listOf(source(60)))))))
        assertEquals(60.dp, box.getUnclippedBoundsInRoot().right)

        rule.mainClock.autoAdvance = false
        rule.runOnIdle {
            divContext.getViewContext(data).component.stateStorage.setActiveState(DivStatePath.parse("0/switcher/second"))
        }
        rule.mainClock.advanceTimeBy(96)
        assertEquals(60.dp, box.getUnclippedBoundsInRoot().right)
        rule.mainClock.advanceTimeBy(512)
        assertEquals(120.dp, box.getUnclippedBoundsInRoot().right)
    }

    @Test
    fun `patch replaces a child in the rendered container`() {
        val data = data(container(items = listOf(text(id = "target", text = "Before"))))
        setContent(data)

        assertTrue(applyPatch(data, DivPatch(changes = listOf(
            DivPatch.Change("target", listOf(text(id = "target", text = "After")))
        ))))

        rule.onNodeWithTag("target").assertTextEquals("After")
    }

    @Test
    fun `omitted patch items remove a child`() {
        val data = data(container(items = listOf(
            text(id = "target", text = "Remove"), text(id = "sibling", text = "Keep")
        )))
        setContent(data)

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target"))))

        rule.onNodeWithTag("target").assertDoesNotExist()
        rule.onNodeWithTag("sibling").assertTextEquals("Keep")
    }

    @Test
    fun `patch removal of active state falls back to the first remaining state`() {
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
        setContent(data)
        rule.onNodeWithTag("first").performClick()
        rule.onNodeWithTag("target").assertTextEquals("Second")
        reporter.failOnError = false

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target"))))

        rule.onNodeWithTag("first").assertTextEquals("First")
        assertEquals(listOf("State with id 'second' not found"), reporter.errors)
    }

    @Test
    fun `multiple patch items expand a child slot`() {
        val data = data(container(items = listOf(text(id = "target", text = "Before"))))
        setContent(data)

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

        rule.onNodeWithTag("first").assertTextEquals("First")
        rule.onNodeWithTag("second").assertTextEquals("Second")
        rule.onNodeWithTag("target").assertDoesNotExist()
    }

    @Test
    fun `partial patch applies found changes and runs only success actions`() {
        val data = data(container(items = listOf(text(id = "target", text = "Before"))))
        setContent(data)

        assertTrue(applyPatch(data, DivPatch(
            changes = listOf(
                DivPatch.Change("target", listOf(text(id = "target", text = "After"))),
                DivPatch.Change("missing")
            ),
            onAppliedActions = listOf(action(id = "applied")),
            onFailedActions = listOf(action(id = "failed"))
        )))

        rule.onNodeWithTag("target").assertTextEquals("After")
        assertEquals(listOf(actionData(id = "applied", source = DivActionSource.PATCH)), actionHandler.handledActions)
    }

    @Test
    fun `transactional patch rolls back found changes and runs only failure actions`() {
        val data = data(container(items = listOf(text(id = "target", text = "Before"))))
        setContent(data)

        assertFalse(applyPatch(data, DivPatch(
            changes = listOf(
                DivPatch.Change("target", listOf(text(id = "target", text = "After"))),
                DivPatch.Change("missing")
            ),
            mode = constant(DivPatch.Mode.TRANSACTIONAL),
            onAppliedActions = listOf(action(id = "applied")),
            onFailedActions = listOf(action(id = "failed"))
        )))

        rule.onNodeWithTag("target").assertTextEquals("Before")
        assertEquals(listOf(actionData(id = "failed", source = DivActionSource.PATCH)), actionHandler.handledActions)
    }

    @Test
    fun `patch mode expression uses the card variable scope`() {
        val data = data(text(id = "target", text = "Before"), variables = listOf(variable("mode", "transactional")))
        setContent(data)
        val patch = DivPatch.fromJson(DivParsingEnvironment({ throw it }), JsonObject("""
            {"mode":"@{mode}","changes":[{"id":"missing"}]}
        """))

        assertFalse(applyPatch(data, patch))

        rule.onNodeWithTag("target").assertTextEquals("Before")
    }

    @Test
    fun `success actions update card variables in order`() {
        val data = data(text(id = "target", text = expression("@{result}")), variables = listOf(variable("result", "Before")))
        setContent(data)

        applyPatch(data, DivPatch(
            changes = listOf(DivPatch.Change("missing")),
            onAppliedActions = listOf(
                action(url = "div-action://set_variable?name=result&value=First"),
                action(url = "div-action://set_variable?name=result&value=Ignored", isEnabled = false),
                action(url = "div-action://set_variable?name=result&value=Last")
            )
        ))

        rule.onNodeWithTag("target").assertTextEquals("Last")
    }

    @Test
    fun `subsequent patch targets the previously inserted node`() {
        val data = data(text(id = "original", text = "Before"))
        setContent(data)
        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("original", listOf(text(id = "inserted", text = "First"))))))

        assertTrue(applyPatch(data, DivPatch(
            changes = listOf(DivPatch.Change("inserted", listOf(text(id = "final", text = "Second")))),
            mode = constant(DivPatch.Mode.TRANSACTIONAL)
        )))

        rule.onNodeWithTag("final").assertTextEquals("Second")
    }

    @Test
    fun `patch preserves changed ancestor local variables for new descendants`() {
        val data = data(container(
            variables = listOf(variable("counter", 1)),
            items = listOf(
                text(id = "counter", text = expression("@{counter}"), action = action(url = "div-action://set_variable?name=counter&value=7")),
                text(id = "target", text = "Before")
            )
        ))
        setContent(data)
        rule.onNodeWithTag("counter").performClick()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(id = "inserted", text = expression("@{counter}"))
        )))))

        rule.onNodeWithTag("inserted").assertTextEquals("7")
    }

    @Test
    fun `patch preserves local variables of unchanged descendants`() {
        val data = data(container(items = listOf(
            text(id = "target", text = "Before"),
            text(id = "counter", text = expression("@{counter}"), variables = listOf(variable("counter", 1)),
                action = action(url = "div-action://set_variable?name=counter&value=7"))
        )))
        setContent(data)
        rule.onNodeWithTag("counter").performClick()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target"))))

        rule.onNodeWithTag("counter").assertTextEquals("7")
    }

    @Test
    fun `patch survives leaving and returning to composition`() {
        val data = data(text(id = "target", text = "Before"))
        val visible = mutableStateOf(true)
        rule.setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                if (visible.value) DivView(data)
            }
        }
        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(text(id = "target", text = "After"))))))
        rule.runOnIdle { visible.value = false }
        rule.waitForIdle()

        rule.runOnIdle { visible.value = true }

        rule.onNodeWithTag("target").assertTextEquals("After")
    }

    @Test
    fun `permanent state is kept when patches replace a sibling and the state element`() {
        fun sample(secondText: String) = state(id = "sample", states = listOf(
            state(stateId = "first", div = text(
                id = "button",
                text = "First",
                action = action(typed = setStateAction("0/sample/second", temporary = false)),
            )),
            state(stateId = "second", div = text(text = secondText)),
        ))
        val data = data(container(items = listOf(
            text(id = "sibling", text = "Sibling"),
            sample("Second"),
        )))
        val isShown = mutableStateOf(true)
        rule.setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                if (isShown.value) {
                    DivView(data)
                }
            }
        }
        rule.onNodeWithTag("button").performClick()
        isShown.value = false
        rule.waitForIdle()
        divContext.clearViewContext(data)
        isShown.value = true
        rule.onNodeWithText("Second").assertIsDisplayed()

        assertTrue(applyPatch(data, DivPatch(changes = listOf(
            DivPatch.Change("sibling", listOf(text(id = "sibling", text = "Patched sibling")))
        ))))
        rule.onNodeWithText("Second").assertIsDisplayed()
        assertTrue(applyPatch(data, DivPatch(changes = listOf(
            DivPatch.Change("sample", listOf(sample("Patched second")))
        ))))

        rule.onNodeWithText("Patched second").assertIsDisplayed()
    }

    @Test
    fun `unchanged gallery keeps its scroll when a preceding child expands`() {
        assertGalleryKeepsScrollWhenPrecedingChildExpands(container(items = galleryAfterTarget()))
    }

    @Test
    fun `unchanged gallery keeps its scroll when a preceding wrap child expands`() {
        assertGalleryKeepsScrollWhenPrecedingChildExpands(
            container(layoutMode = DivContainer.LayoutMode.WRAP, items = galleryAfterTarget())
        )
    }

    @Test
    fun `unchanged gallery keeps its scroll when a preceding overlap child expands`() {
        assertGalleryKeepsScrollWhenPrecedingChildExpands(
            container(orientation = DivContainer.Orientation.OVERLAP, items = galleryAfterTarget())
        )
    }

    @Test
    fun `unchanged gallery keeps its scroll when a patch adds the first scoped sibling`() {
        val data = data(container(items = listOf(
            text(id = "target", text = "Before"),
            gallery(id = "gallery", width = fixed(200), height = fixed(100), items = List(10) {
                text(id = "page$it", text = constant("Page $it"), width = fixed(100))
            })
        )))
        setContent(data)
        rule.onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("gallery"))).performScrollToIndex(5)
        rule.onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(text = expression("@{title}"), variables = listOf(variable("title", "After")))
        )))))

        rule.onNodeWithText("After").assertIsDisplayed()
        rule.onNodeWithTag("page5").assertIsDisplayed()
    }

    @Test
    fun `nested gallery keeps its scroll when a preceding non-scrollable gallery item expands`() {
        val data = data(gallery(width = wrapContent(), height = fixed(100), items = listOf(
            text(id = "target", text = constant("Before"), width = fixed(20)),
            gallery(id = "gallery", width = fixed(200), height = fixed(100), items = List(10) {
                text(id = "page$it", text = constant("Page $it"), width = fixed(100))
            })
        )))
        setContent(data)
        rule.onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("gallery"))).performScrollToIndex(5)
        rule.onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(text = constant("First"), width = fixed(20)), text(text = constant("Second"), width = fixed(20))
        )))))

        rule.onNodeWithTag("page5").assertIsDisplayed()
    }

    @Test
    fun `root deletion is rejected and invokes failure actions`() {
        reporter.failOnError = false
        val data = data(text(id = "root", text = "Keep"))
        setContent(data)

        assertFalse(applyPatch(data, DivPatch(
            changes = listOf(DivPatch.Change("root")),
            onFailedActions = listOf(action(id = "failed"))
        )))

        rule.onNodeWithText("Keep").assertIsDisplayed()
        assertEquals("Patch contains empty or invalid div for state '0'!", reporter.lastError)
        assertEquals(listOf(actionData(id = "failed", source = DivActionSource.PATCH)), actionHandler.handledActions)
    }

    @Test
    fun `patch preserves the visible gallery item when preceding items are removed`() {
        val data = data(gallery(id = "gallery", width = fixed(200), height = fixed(100), items = List(10) {
            text(id = "page$it", text = constant("Page $it"), width = fixed(100))
        }))
        setContent(data)
        rule.onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("gallery"))).performScrollToIndex(5)

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("page0"))))

        rule.onNodeWithTag("page5").assertIsDisplayed()
    }

    @Test
    fun `explicitly replaced node gets new local variables`() {
        val data = data(text(id = "counter", text = expression("@{counter}"), variables = listOf(variable("counter", 1)),
            action = action(url = "div-action://set_variable?name=counter&value=7")))
        setContent(data)
        rule.onNodeWithTag("counter").performClick()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("counter", listOf(
            text(id = "counter", text = expression("@{counter}"), variables = listOf(variable("counter", 2)))
        )))))

        rule.onNodeWithTag("counter").assertTextEquals("2")
    }

    @Test
    fun `patches are isolated between cards sharing a context`() {
        val first = data(text(id = "target", text = "First"))
        val second = data(text(id = "target", text = "Second"))
        setContent(second)

        applyPatch(first, DivPatch(changes = listOf(DivPatch.Change("target", listOf(text(id = "target", text = "Patched"))))))

        rule.onNodeWithTag("target").assertTextEquals("Second")
    }

    @Test
    fun `patch applied before composition is rendered`() {
        val data = data(text(id = "target", text = "Before"))
        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(text(id = "target", text = "After"))))))

        setContent(data)

        rule.onNodeWithTag("target").assertTextEquals("After")
    }

    @Test
    fun `removed local trigger stops observing card variables`() {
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
        setContent(data)

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target"))))
        rule.onNodeWithTag("target").assertDoesNotExist()
        rule.onNodeWithTag("button").performClick()

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `ancestor trigger does not restart after patching its child`() {
        val data = data(Div.Container(DivContainer(
            items = listOf(text(id = "target", text = "Before")),
            variableTriggers = listOf(trigger(action(id = "triggered"), condition = "@{true}"))
        )))
        setContent(data)
        rule.waitForIdle()
        assertEquals(listOf(actionData(id = "triggered", source = DivActionSource.TRIGGER)), actionHandler.handledActions)

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(text(text = "After"))))))

        rule.onNodeWithText("After").assertIsDisplayed()
        assertEquals(listOf(actionData(id = "triggered", source = DivActionSource.TRIGGER)), actionHandler.handledActions)
    }

    @Test
    fun `removed local trigger stops before success actions run`() {
        val data = data(
            container(items = listOf(text(
                id = "target",
                text = "Remove",
                triggers = listOf(trigger(action(id = "triggered"), condition = "@{condition == 1}"))
            ))),
            variables = listOf(variable("condition", 0))
        )
        setContent(data)
        rule.waitForIdle()

        applyPatch(data, DivPatch(
            changes = listOf(DivPatch.Change("target")),
            onAppliedActions = listOf(
                action(url = "div-action://set_variable?name=condition&value=1"),
                action(id = "applied")
            )
        ))
        rule.waitForIdle()

        assertEquals(listOf(actionData(id = "applied", source = DivActionSource.PATCH)), actionHandler.handledActions)
    }

    @Test
    fun `pager keeps its position when a preceding page is removed`() {
        val data = data(Div.Pager(DivPager(
            id = "pager",
            width = fixed(200),
            height = fixed(100),
            defaultItem = constant(5L),
            layoutMode = DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
            items = List(10) { text(id = "page$it", text = constant("Page $it"), width = fixed(200)) }
        )))
        setContent(data)
        rule.onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("page0"))))

        rule.onNodeWithTag("page6").assertIsDisplayed()
    }

    @Test
    fun `the same patch can expand a gallery repeatedly`() {
        val data = data(gallery(
            items = listOf(text(id = "target", text = "Before")),
            height = fixed(100)
        ))
        val patch = DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(id = "target", text = "After"),
            text(text = "Added")
        ))))
        setContent(data)

        applyPatch(data, patch)
        rule.onNodeWithTag("target").assertTextEquals("After")
        applyPatch(data, patch)

        rule.onNodeWithTag("target").assertTextEquals("After")
    }

    @Test
    fun `infinite pager keeps its position when a preceding page is removed`() {
        val data = data(Div.Pager(DivPager(
            id = "pager",
            width = fixed(200),
            height = fixed(100),
            defaultItem = constant(5L),
            infiniteScroll = constant(true),
            layoutMode = DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
            items = List(10) { text(id = "page$it", text = constant("Page $it"), width = fixed(200)) }
        )))
        setContent(data)
        rule.onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("page0"))))

        rule.onNodeWithTag("page6").assertIsDisplayed()
    }

    @Test
    fun `offscreen patch preserves nested gallery scroll in the next pager cycle`() {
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
        setContent(data)
        val window = PagerItemWindow.virtuallyUnbounded(realItemCount = 5)
        rule.onNode(
            hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("pager")) and
                !hasAnyAncestor(hasTestTag("gallery"))
        ).performScrollToIndex(window.rawIndex(2) + 5)
        rule.onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("gallery"))).performScrollToIndex(5)
        rule.onNodeWithTag("item5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(id = "target", text = constant("After"), width = fixed(200))
        )))))

        rule.onNodeWithTag("item5").assertIsDisplayed()
    }

    @Test
    fun `reusing a patch resets variables of replaced descendants`() {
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
        setContent(data)
        applyPatch(data, patch)
        rule.onNodeWithTag("counter").performClick()
        rule.onNodeWithTag("counter").assertTextEquals("7")

        applyPatch(data, patch)

        rule.onNodeWithTag("counter").assertTextEquals("1")
    }

    @Test
    fun `patch replaces every gallery item with the same id`() {
        val data = data(gallery(
            width = fixed(200),
            height = fixed(100),
            items = List(2) { text(id = "target", text = constant("Before"), width = fixed(100)) }
        ))
        setContent(data)

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(text = constant("After"), width = fixed(100))
        )))))

        rule.onAllNodesWithText("After").assertCountEquals(2)
    }

    @Test
    fun `patch occurrences have independent local variables`() {
        val data = data(container(items = List(2) { text(id = "target", text = "Before") }))
        setContent(data)
        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(
                id = "counter",
                text = expression("@{counter}"),
                variables = listOf(variable("counter", 1)),
                action = action(url = "div-action://set_variable?name=counter&value=7")
            )
        )))))

        rule.onAllNodesWithTag("counter")[0].performClick()

        rule.onAllNodesWithTag("counter")[0].assertTextEquals("7")
        rule.onAllNodesWithTag("counter")[1].assertTextEquals("1")
    }

    @Test
    fun `copied ancestor keeps its key before recomposition`() {
        val parent = container(items = listOf(text(id = "target", text = "Before")))
        val data = data(parent)
        setContent(data)

        rule.runOnIdle {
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
    fun `stale ancestor lookup does not restart its trigger before recomposition`() {
        val parent = Div.Container(DivContainer(
            items = listOf(text(id = "target", text = "Before")),
            variableTriggers = listOf(trigger(action(id = "triggered"), condition = "@{true}"))
        ))
        val data = data(parent)
        setContent(data)

        rule.runOnIdle {
            val viewContext = divContext.getViewContext(data)
            runBlocking {
                divContext.patcher.applyPatch(data, DivPatch(changes = listOf(DivPatch.Change(
                    "target", listOf(text(text = "After"))
                ))))
            }
            viewContext.getLocalComponent(parent.value(), viewContext.rootLocalComponent)
        }

        rule.waitForIdle()
        assertEquals(listOf(actionData(id = "triggered", source = DivActionSource.TRIGGER)), actionHandler.handledActions)
    }

    @Test
    fun `patched state occurrences have independent triggers`() {
        val data = data(container(items = List(2) { index ->
            state(
                id = "state$index",
                states = listOf(state(div = text(id = "target", text = "Before"), stateId = "initial"))
            )
        }))
        setContent(data)

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(text(
            text = "After",
            triggers = listOf(trigger(action(id = "triggered"), condition = "@{true}"))
        ))))))

        rule.waitForIdle()
        assertEquals(List(2) { actionData(id = "triggered", source = DivActionSource.TRIGGER) }, actionHandler.handledActions)
    }

    @Test
    fun `ancestor first composed from stale data keeps its component in the updated tree`() {
        val parent = Div.Container(DivContainer(
            items = listOf(text(id = "target", text = "Before")),
            variableTriggers = listOf(trigger(action(id = "triggered"), condition = "@{true}"))
        ))
        val data = data(parent)
        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(text(text = "After"))))))
        rule.runOnIdle {
            val viewContext = divContext.getViewContext(data)
            viewContext.getLocalComponent(parent.value(), viewContext.rootLocalComponent)
        }

        setContent(data)

        rule.onNodeWithText("After").assertIsDisplayed()
        assertEquals(listOf(actionData(id = "triggered", source = DivActionSource.TRIGGER)), actionHandler.handledActions)
    }

    @Test
    fun `patch during gallery drag preserves the visible card scope`() {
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
        rule.setContent {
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
        rule.onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("gallery"))).performScrollToIndex(29)
        rule.onNodeWithTag("counter").performClick()
        rule.onNodeWithTag("gallery").performTouchInput {
            down(Offset(width - 1f, height / 2f))
            moveBy(Offset(-70f, 0f))
        }
        val previousPosition = rule.onNodeWithTag("counter").fetchSemanticsNode().positionInRoot.x
        rule.runOnIdle { patchOnMove = true }

        rule.onNodeWithTag("gallery").performTouchInput {
            moveBy(Offset(-70f, 0f))
            cancel()
        }

        assertTrue(applied)
        rule.onNodeWithTag("counter").assertTextEquals("7")
        assertTrue(rule.onNodeWithTag("counter").fetchSemanticsNode().positionInRoot.x < previousPosition)
        assertEquals(listOf(actionData(id = "triggered", source = DivActionSource.TRIGGER)), actionHandler.handledActions)
    }

    @Test
    fun `pager does not repeat selected actions when a preceding page is removed`() {
        val data = pagerWithSelectedActions()
        setContent(data)
        rule.onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("page0"))))
        rule.waitForIdle()

        assertEquals(listOf(actionData(id = "page5", source = DivActionSource.SELECTION)), actionHandler.handledActions)
    }

    @Test
    fun `infinite pager does not repeat selected actions when a preceding page expands`() {
        val data = pagerWithSelectedActions(infiniteScroll = true)
        setContent(data)
        rule.onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("page0", listOf(
            text(text = constant("First"), width = fixed(200)),
            text(text = constant("Second"), width = fixed(200))
        )))))
        rule.waitForIdle()

        assertEquals(listOf(actionData(id = "page5", source = DivActionSource.SELECTION)), actionHandler.handledActions)
    }

    @Test
    fun `pager does not run selected actions when the selected page is replaced`() {
        val data = pagerWithSelectedActions()
        setContent(data)
        rule.onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("page5", listOf(text(
            text = constant("Replacement"), width = fixed(200), selectedActions = listOf(action(id = "replacement"))
        ))))))
        rule.waitForIdle()

        rule.onNodeWithText("Replacement").assertIsDisplayed()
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
    fun `builder items start with fresh state when a patch replaces their container`() {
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
        setContent(data)
        rule.onNodeWithTag("item").performClick()
        rule.onNodeWithTag("item").assertTextEquals("changed")

        applyPatch(data, DivPatch(changes = listOf(
            DivPatch.Change("target", listOf(target()))
        )))

        rule.onNodeWithTag("item").assertTextEquals("initial")
    }

    @Test
    fun `builder items start with fresh state when a patch replaces their container with the same builder`() {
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
        setContent(data)
        rule.onNodeWithTag("item").performClick()
        rule.onNodeWithTag("item").assertTextEquals("changed")

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(target())))))

        rule.onNodeWithTag("item").assertTextEquals("initial")
    }

    @Test
    fun `builder pages keep local state when a patch copies their pager`() {
        val data = data(pager(
            itemBuilder = editablePages(count = 2),
            items = listOf(text(id = "target", text = "before")),
            width = fixed(200)
        ))
        setContent(data)
        rule.onNodeWithTag("page0").performClick()
        rule.onNodeWithTag("page0").assertTextEquals("changed")
        val pager = rule.onNode(hasScrollToIndexAction())

        assertTrue(applyPatch(data, DivPatch(
            changes = listOf(DivPatch.Change("target", listOf(text(text = "after")))),
            mode = constant(DivPatch.Mode.TRANSACTIONAL)
        )))
        pager.performScrollToIndex(1)
        pager.performScrollToIndex(0)

        rule.onNodeWithTag("page0").assertTextEquals("changed")
    }

    @Test
    fun `builder pages start with fresh state when a patch replaces their pager with the same builder`() {
        val pages = editablePages(count = 1)
        val target = { pager(id = "target", itemBuilder = pages, width = fixed(200)) }
        val data = data(target())
        setContent(data)
        rule.onNodeWithTag("page0").performClick()
        rule.onNodeWithTag("page0").assertTextEquals("changed")

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(target())))))

        rule.onNodeWithTag("page0").assertTextEquals("initial")
    }

    private fun galleryAfterTarget(): List<Div> = listOf(
        text(id = "target", text = "Before"),
        gallery(id = "gallery", width = fixed(200), height = fixed(100), items = List(10) {
            text(id = "page$it", text = constant("Page $it"), width = fixed(100))
        })
    )

    private fun assertGalleryKeepsScrollWhenPrecedingChildExpands(content: Div) {
        val data = data(content)
        setContent(data)
        rule.onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("gallery")))
            .performScrollToIndex(5)
        rule.onNodeWithTag("page5").assertIsDisplayed()

        applyPatch(data, DivPatch(changes = listOf(DivPatch.Change("target", listOf(
            text(text = "First"), text(text = "Second")
        )))))

        rule.onNodeWithTag("page5").assertIsDisplayed()
    }

    private fun setContent(data: DivData) {
        rule.setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                DivView(data)
            }
        }
    }

    private fun applyPatch(data: DivData, patch: DivPatch): Boolean = rule.runOnIdle {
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
