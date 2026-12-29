package com.yandex.div.compose.views.transition

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivAnimationInterpolator
import com.yandex.div.model.DivAppearanceSetTransition
import com.yandex.div.model.DivAppearanceTransition
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivData
import com.yandex.div.model.DivDimension
import com.yandex.div.model.DivFadeTransition
import com.yandex.div.model.DivPatch
import com.yandex.div.model.DivScaleTransition
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivSlideTransition
import com.yandex.div.model.DivTooltip
import com.yandex.div.model.DivTransitionTrigger
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.expression.Expression
import com.yandex.div.render.common.animation.DivAnimationsEnabledProvider
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.select
import com.yandex.div.test.model.selectOption
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.textRange
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.visibilityExpression
import com.yandex.div.test.model.wrapContent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.never
import org.mockito.kotlin.spy
import org.mockito.kotlin.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class DivVisibilityTransitionTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val visibility = Variable.StringVariable("visibility", "visible")
    private val clicked = Variable.BooleanVariable("clicked", false)
    private val underlyingClicked = Variable.BooleanVariable("underlying_clicked", false)
    private val choice = Variable.StringVariable("choice", "first")
    private val variableController = DivVariableController().apply {
        declare(visibility)
        declare(clicked)
        declare(underlyingClicked)
        declare(choice)
    }
    private val reporter = TestReporter()
    private val animationsEnabled = MutableStateFlow(true)
    private val divContext by lazy {
        DivContext(rule.activity, divConfiguration {
            reporter = this@DivVisibilityTransitionTest.reporter
            variableController = this@DivVisibilityTransitionTest.variableController
            animationsEnabledProvider = object : DivAnimationsEnabledProvider {
                override val animationsEnabled = this@DivVisibilityTransitionTest.animationsEnabled
            }
        })
    }
    private lateinit var card: DivData

    @Test
    fun `content slides in when visibility becomes visible`() {
        visibility.set("gone")
        setContent(transitioningText(transitionIn = DivAppearanceTransition.Slide(
            DivSlideTransition(
                distance = DivDimension(value = constant(100.0)),
                edge = constant(DivSlideTransition.Edge.RIGHT),
                duration = constant(1_000L),
                interpolator = constant(DivAnimationInterpolator.LINEAR),
            )
        )))

        setVisibility("visible")
        rule.mainClock.advanceTimeBy(250)

        val left = rule.onNodeWithText("Content").getUnclippedBoundsInRoot().left
        assertTrue(left in 65.dp..85.dp, "Enter transition left position: $left")
    }

    @Test
    fun `implicit slide starts at the immediate parent edge`() {
        visibility.set("gone")
        setContent(container(
            width = fixed(100),
            items = listOf(text(
                text = constant("Content"),
                width = fixed(40),
                visibility = visibilityExpression("@{visibility}"),
                transitionIn = DivAppearanceTransition.Slide(DivSlideTransition(
                    edge = constant(DivSlideTransition.Edge.RIGHT),
                    duration = constant(1_000L),
                    interpolator = constant(DivAnimationInterpolator.LINEAR),
                )),
            )),
        ))

        setVisibility("visible")

        val left = rule.onNodeWithText("Content").getUnclippedBoundsInRoot().left
        assertTrue(left in 95.dp..100.dp, "First enter frame: $left")
    }

    @Test
    fun `finished implicit exit slide stays at the parent edge while fade runs`() {
        setContent(container(
            width = fixed(100),
            items = listOf(text(
                text = constant("Content"),
                width = fixed(40),
                visibility = visibilityExpression("@{visibility}"),
                transitionOut = DivAppearanceTransition.Set(DivAppearanceSetTransition(
                    items = listOf(
                        DivAppearanceTransition.Slide(DivSlideTransition(
                            edge = constant(DivSlideTransition.Edge.RIGHT),
                            duration = constant(400L),
                        )),
                        fade(),
                    ),
                )),
            )),
        ))

        setVisibility("gone")
        rule.mainClock.advanceTimeBy(600)

        val left = rule.onNodeWithText("Content").getUnclippedBoundsInRoot().left
        assertTrue(left in 99.dp..101.dp, "Completed implicit slide position: $left")
    }

    @Test
    fun `fade exit preserves the position of an interrupted slide enter`() {
        visibility.set("gone")
        setContent(transitioningText(transitionIn = DivAppearanceTransition.Slide(
            DivSlideTransition(
                distance = DivDimension(value = constant(100.0)),
                edge = constant(DivSlideTransition.Edge.RIGHT),
                duration = constant(1_000L),
                interpolator = constant(DivAnimationInterpolator.LINEAR),
            )
        )))
        setVisibility("visible")
        rule.mainClock.advanceTimeBy(320)
        val beforeExit = rule.onNodeWithText("Content").getUnclippedBoundsInRoot().left

        setVisibility("gone")

        val afterExit = rule.onNodeWithText("Content").getUnclippedBoundsInRoot().left
        assertTrue(
            afterExit in (beforeExit - 3.dp)..(beforeExit + 3.dp),
            "Exit position jumped from $beforeExit to $afterExit",
        )
    }

    @Test
    fun `content remains rendered while visibility exit is running`() {
        setContent(transitioningText())

        setVisibility("gone")
        rule.mainClock.advanceTimeBy(500)

        rule.onNodeWithText("Content").assertExists()
    }

    @Test
    fun `content is removed when visibility exit finishes`() {
        setContent(transitioningText())
        setVisibility("gone")
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Content").assertExists()

        rule.mainClock.advanceTimeBy(600)

        rule.onNodeWithText("Content").assertDoesNotExist()
    }

    @Test
    fun `tooltip content slides in when it becomes visible`() {
        visibility.set("gone")
        showTooltip(transitioningText(transitionIn = slide()))

        setVisibility("visible")
        rule.mainClock.advanceTimeBy(250)
        val entering = rule.onNodeWithText("Content").getUnclippedBoundsInRoot().left
        rule.mainClock.advanceTimeBy(1_000)

        val resting = rule.onNodeWithText("Content").getUnclippedBoundsInRoot().left
        assertTrue(entering - resting in 65.dp..85.dp, "Enter offset: ${entering - resting}")
    }

    @Test
    fun `tooltip content slides out while its exit is running`() {
        showTooltip(transitioningText(transitionOut = slide()))
        val resting = rule.onNodeWithText("Content").getUnclippedBoundsInRoot().left

        setVisibility("gone")
        rule.mainClock.advanceTimeBy(500)

        val exiting = rule.onNodeWithText("Content").getUnclippedBoundsInRoot().left
        assertTrue(exiting - resting in 40.dp..60.dp, "Exit offset: ${exiting - resting}")
    }

    @Test
    fun `tooltip content is removed when visibility exit finishes`() {
        showTooltip(transitioningText(transitionOut = slide()))
        setVisibility("gone")
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Content").assertExists()

        rule.mainClock.advanceTimeBy(600)

        rule.onNodeWithText("Content").assertDoesNotExist()
    }

    @Test
    fun `content with only an enter transition animates on every appearance`() {
        visibility.set("gone")
        setContent(container(items = listOf(
            transitioningText(transitionIn = slide(), transitionOut = null),
        )))
        setVisibility("visible")
        rule.mainClock.advanceTimeBy(1_100)
        setVisibility("gone")
        rule.onNodeWithText("Content").assertDoesNotExist()

        setVisibility("visible")
        rule.mainClock.advanceTimeBy(250)

        val left = rule.onNodeWithText("Content").getUnclippedBoundsInRoot().left
        assertTrue(left in 65.dp..85.dp, "Second enter transition left position: $left")
    }

    @Test
    fun `implicit slide of a gallery item starts at the gallery edge`() {
        visibility.set("gone")
        setContent(gallery(
            width = fixed(300),
            height = fixed(100),
            items = listOf(text(
                text = constant("Content"),
                width = fixed(40),
                visibility = visibilityExpression("@{visibility}"),
                transitionIn = slide(distance = null),
            )),
        ))

        setVisibility("visible")

        val left = rule.onNodeWithText("Content").getUnclippedBoundsInRoot().left
        assertTrue(left in 290.dp..300.dp, "First enter frame: $left")
    }

    @Test
    fun `exiting content ignores taps after its fade finishes`() {
        setContent(transitioningText(actions = tapAction("clicked"), transitionOut = fadeThenScale()))
        val tapPosition = rule.onNodeWithText("Content").fetchSemanticsNode().boundsInRoot.center
        setVisibility("gone")
        rule.mainClock.advanceTimeBy(600)

        tapAt(tapPosition)

        assertFalse(clicked.getValue() as Boolean)
    }

    @Test
    fun `tap on exiting content reaches the element under it`() {
        setContent(container(
            orientation = DivContainer.Orientation.OVERLAP,
            items = listOf(
                text(
                    text = constant("Underlying"),
                    actions = tapAction("underlying_clicked"),
                    width = fixed(100),
                    height = fixed(40),
                ),
                transitioningText(
                    actions = tapAction("clicked"),
                    transitionOut = fadeThenScale(),
                    width = fixed(100),
                ),
            ),
        ))
        val tapPosition = rule.onNodeWithText("Content").fetchSemanticsNode().boundsInRoot.center
        setVisibility("gone")
        rule.mainClock.advanceTimeBy(600)

        tapAt(tapPosition)

        assertEquals(true, underlyingClicked.getValue())
    }

    @Test
    fun `invisible container passes taps through its child and restores them when visible`() {
        setContent(container(
            id = "overlap",
            orientation = DivContainer.Orientation.OVERLAP,
            items = listOf(
                text(
                    text = constant("Underlying"),
                    width = fixed(100),
                    height = fixed(30),
                    actions = tapAction("underlying_clicked"),
                ),
                container(
                    visibility = visibilityExpression("@{visibility}"),
                    width = fixed(100),
                    items = listOf(text(
                        text = constant("Header"),
                        height = fixed(40),
                        actions = tapAction("clicked"),
                    )),
                ),
            ),
        ))
        val tapPosition = rule.onNodeWithText("Header").fetchSemanticsNode().boundsInRoot.center
        tapAt(tapPosition)
        assertTrue(clicked.getValue() as Boolean)
        assertFalse(underlyingClicked.getValue() as Boolean)
        rule.runOnIdle { clicked.set(false) }

        setVisibility("invisible")
        tapAt(tapPosition)

        assertFalse(clicked.getValue() as Boolean, "Underlying: ${underlyingClicked.getValue()}")
        assertTrue(underlyingClicked.getValue() as Boolean)
        rule.onNodeWithTag("overlap").assertHeightIsEqualTo(40.dp)
        rule.runOnIdle { underlyingClicked.set(false) }

        setVisibility("visible")
        tapAt(tapPosition)

        assertTrue(clicked.getValue() as Boolean)
        assertFalse(underlyingClicked.getValue() as Boolean)
    }

    @Test
    fun `transparent exiting text does not fire range action`() {
        setContent(text(
            id = "exiting",
            text = constant("Content"),
            width = wrapContent(),
            visibility = visibilityExpression("@{visibility}"),
            transitionOut = fadeThenScale(),
            ranges = listOf(textRange(actions = tapAction("clicked"))),
        ))
        val tapPosition = rule.onNodeWithTag("exiting").fetchSemanticsNode().boundsInRoot.center
        setVisibility("gone")
        rule.mainClock.advanceTimeBy(600)

        tapAt(tapPosition)

        assertFalse(clicked.getValue() as Boolean)
    }

    @Test
    fun `transparent exiting container passes tap to lower sibling`() {
        setContent(container(
            id = "overlap",
            orientation = DivContainer.Orientation.OVERLAP,
            items = listOf(
                text(
                    id = "underlying",
                    text = constant("Underlying"),
                    width = fixed(100),
                    height = fixed(30),
                    actions = tapAction("underlying_clicked"),
                ),
                container(
                    id = "exiting",
                    width = fixed(100),
                    height = fixed(40),
                    visibility = visibilityExpression("@{visibility}"),
                    transitionOut = fadeThenScale(),
                    items = listOf(text(text = "Content")),
                ),
            ),
        ))
        val tapPosition = rule.onNodeWithTag("exiting").fetchSemanticsNode().boundsInRoot.center
        setVisibility("gone")
        rule.mainClock.advanceTimeBy(600)

        tapAt(tapPosition)

        rule.onNodeWithTag("overlap").assertHeightIsEqualTo(40.dp)
        assertTrue(underlyingClicked.getValue() as Boolean)
    }

    @Test
    fun `content disappears immediately when visibility trigger is excluded`() {
        setContent(transitioningText(transitionTriggers = listOf(DivTransitionTrigger.STATE_CHANGE)))

        setVisibility("gone")

        rule.onNodeWithText("Content").assertDoesNotExist()
    }

    @Test
    fun `content disappears immediately when animations are disabled`() {
        animationsEnabled.value = false
        setContent(transitioningText())

        setVisibility("gone")

        rule.onNodeWithText("Content").assertDoesNotExist()
    }

    @Test
    fun `invisible content keeps its layout after exit finishes`() {
        setContent(container(id = "parent", items = listOf(transitioningText())))

        setVisibility("invisible")
        rule.mainClock.advanceTimeBy(1_100)

        rule.onNodeWithTag("parent").assertHeightIsEqualTo(40.dp)
    }

    @Test
    fun `collection child remains rendered while visibility exit is running`() {
        setContent(container(items = listOf(transitioningText())))

        setVisibility("gone")
        rule.mainClock.advanceTimeBy(500)

        rule.onNodeWithText("Content").assertExists()
    }

    @Test
    fun `fade frames do not reread sibling visibility in an overlap with 100 children`() {
        val sibling = spy(text(text = constant("Sibling")).value)
        setContent(container(
            orientation = DivContainer.Orientation.OVERLAP,
            items = List(98) { text(text = constant("Item $it")) } + Div.Text(sibling) + transitioningText(),
        ))
        setVisibility("gone")
        rule.mainClock.advanceTimeBy(250)
        rule.waitForIdle()
        verify(sibling, atLeastOnce()).visibility
        clearInvocations(sibling)

        rule.mainClock.advanceTimeBy(250)

        rule.onNodeWithText("Content").assertExists()
        verify(sibling, never()).visibility
    }

    @Test
    fun `match parent overlap child remains rendered while visibility exit is running`() {
        setContent(container(
            orientation = DivContainer.Orientation.OVERLAP,
            width = wrapContent(),
            items = listOf(
                text(text = constant("Sizer"), width = fixed(100)),
                transitioningText(),
            ),
        ))

        setVisibility("gone")
        rule.mainClock.advanceTimeBy(500)

        rule.onNodeWithText("Content").assertExists()
    }

    @Test
    fun `returning visible content survives the cancelled exit`() {
        setContent(transitioningText())
        setVisibility("gone")
        rule.mainClock.advanceTimeBy(500)

        setVisibility("visible")
        rule.mainClock.advanceTimeBy(1_100)

        rule.onNodeWithText("Content").assertExists()
    }

    @Test
    fun `visibility exit runs inside a state without changing its state id`() {
        setContent(state(
            id = "state",
            states = listOf(state(stateId = "first", div = transitioningText())),
        ))

        setVisibility("gone")
        rule.mainClock.advanceTimeBy(500)

        rule.onNodeWithText("Content").assertExists()
    }

    @Test
    fun `select menu closes when the select starts its visibility exit`() {
        setContent(choiceSelect(
            transitionOut = fade(),
            visibility = visibilityExpression("@{visibility}"),
        ))
        openSelectMenu()

        setVisibility("gone")
        advanceWithPopups(400)

        rule.onNodeWithTag("select").assertExists()
        rule.onNodeWithText("Second").assertDoesNotExist()
    }

    @Test
    fun `select menu closes when its parent starts a visibility exit`() {
        setContent(container(
            items = listOf(choiceSelect()),
            transitionOut = fade(),
            visibility = visibilityExpression("@{visibility}"),
        ))
        openSelectMenu()

        setVisibility("gone")
        advanceWithPopups(400)

        rule.onNodeWithTag("select").assertExists()
        rule.onNodeWithText("Second").assertDoesNotExist()
    }

    @Test
    fun `exiting select does not reopen its menu`() {
        setContent(choiceSelect(
            transitionOut = fade(),
            visibility = visibilityExpression("@{visibility}"),
        ))
        setVisibility("gone")
        advanceWithPopups(400)

        rule.onNodeWithTag("select").performSemanticsAction(SemanticsActions.OnClick) { it() }
        advanceWithPopups(400)

        rule.onNodeWithText("Second").assertDoesNotExist()
    }

    @Test
    fun `sibling patch preserves a running visibility exit`() {
        setContent(container(items = listOf(
            transitioningText(),
            text(id = "sibling", text = "Before patch"),
        )))
        setVisibility("gone")
        rule.mainClock.advanceTimeBy(500)

        patch(DivPatch.Change("sibling", listOf(text(id = "sibling", text = "After patch"))))
        rule.mainClock.advanceTimeBy(100)

        rule.onNodeWithText("Content").assertExists()
    }

    @Test
    fun `replacement with the same id runs its visibility exit`() {
        setContent(transitioningText())
        patch(DivPatch.Change("content", listOf(text(
            id = "content",
            text = "Replacement",
            visibility = visibilityExpression("@{visibility}"),
            transitionOut = fade(),
        ))))

        setVisibility("gone")
        rule.mainClock.advanceTimeBy(500)

        rule.onNodeWithText("Replacement").assertExists()
    }

    private fun transitioningText(
        id: String? = "content",
        actions: List<DivAction>? = null,
        transitionIn: DivAppearanceTransition = fade(),
        transitionOut: DivAppearanceTransition? = fade(),
        transitionTriggers: List<DivTransitionTrigger>? = null,
        width: DivSize = matchParent(),
    ): Div = text(
        id = id,
        text = constant("Content"),
        actions = actions,
        height = fixed(40),
        visibility = visibilityExpression("@{visibility}"),
        transitionIn = transitionIn,
        transitionOut = transitionOut,
        transitionTriggers = transitionTriggers,
        width = width,
    )

    private fun slide(distance: Long? = 100) = DivAppearanceTransition.Slide(
        DivSlideTransition(
            distance = distance?.let { DivDimension(value = constant(it.toDouble())) },
            edge = constant(DivSlideTransition.Edge.RIGHT),
            duration = constant(1_000L),
            interpolator = constant(DivAnimationInterpolator.LINEAR),
        )
    )

    private fun fadeThenScale() = DivAppearanceTransition.Set(DivAppearanceSetTransition(
        items = listOf(
            DivAppearanceTransition.Fade(DivFadeTransition(duration = constant(400L))),
            DivAppearanceTransition.Scale(DivScaleTransition(duration = constant(1_000L))),
        ),
    ))

    private fun choiceSelect(
        transitionOut: DivAppearanceTransition? = null,
        visibility: Expression<DivVisibility> = constant(DivVisibility.VISIBLE),
    ) = select(
        id = "select",
        options = listOf(selectOption("first", "First"), selectOption("second", "Second")),
        transitionOut = transitionOut,
        valueVariable = "choice",
        visibility = visibility,
    )

    private fun openSelectMenu() {
        rule.onNodeWithTag("select").performSemanticsAction(SemanticsActions.OnClick) { it() }
        advanceWithPopups(400)
        rule.onNodeWithText("Second").assertExists()
    }

    // A popup window is added and removed only while the test waits for idle between frames.
    private fun advanceWithPopups(millis: Long) {
        repeat((millis / POPUP_STEP_MILLIS).toInt()) {
            rule.mainClock.advanceTimeBy(POPUP_STEP_MILLIS)
            rule.waitForIdle()
        }
    }

    private fun tapAction(variable: String) = listOf(
        action(typed = setVariableAction(name = variable, value = typedValue(true)))
    )

    private fun tapAt(position: Offset) {
        rule.onRoot().performTouchInput { click(position) }
        rule.waitForIdle()
    }

    private fun showTooltip(content: Div) {
        setContent(text(
            text = "Anchor",
            tooltips = listOf(DivTooltip(
                id = "tooltip",
                position = constant(DivTooltip.Position.CENTER),
                duration = constant(0L),
                div = content,
            )),
        ))
        rule.mainClock.autoAdvance = true
        rule.runOnIdle {
            rule.activity.lifecycleScope.launch {
                assertTrue(divContext.tooltipController.showTooltip(
                    cardId = card.logId,
                    tooltipId = "tooltip",
                    multiple = false,
                ))
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun fade() = DivAppearanceTransition.Fade(
        DivFadeTransition(duration = constant(1_000L))
    )

    private fun setContent(content: Div) {
        card = data(content)
        rule.mainClock.autoAdvance = false
        rule.activity.setContentView(
            ComposeView(divContext.component.baseContext).apply {
                setContent {
                    CompositionLocalProvider(LocalDivContext provides divContext) {
                        DivView(card)
                    }
                }
            }
        )
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
    }

    private fun setVisibility(value: String) {
        rule.runOnIdle { visibility.set(value) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
    }

    private fun patch(change: DivPatch.Change) {
        rule.runOnIdle {
            runBlocking { assertTrue(divContext.patcher.applyPatch(card, DivPatch(listOf(change)))) }
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
    }
}

private const val POPUP_STEP_MILLIS = 100L
