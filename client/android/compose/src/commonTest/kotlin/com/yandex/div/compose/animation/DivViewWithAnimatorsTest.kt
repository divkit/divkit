package com.yandex.div.compose.animation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivConfiguration
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.compose.setDivContent
import com.yandex.div.core.type.Color
import com.yandex.div.model.Div
import com.yandex.div.model.DivActionTyped
import com.yandex.div.model.DivAnimationDirection
import com.yandex.div.model.DivAnimationInterpolator
import com.yandex.div.model.DivAnimator
import com.yandex.div.model.DivTrigger
import com.yandex.div.render.common.animation.DivAnimationsEnabledProvider
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.animatorStartAction
import com.yandex.div.test.model.animatorStopAction
import com.yandex.div.test.model.colorAnimator
import com.yandex.div.test.model.colorExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.doubleExpression
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixedCount
import com.yandex.div.test.model.infinityCount
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.numberAnimator
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.typedColorValue
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.variable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivViewWithAnimatorsTest : ComposeTestBase() {
    private val integerValue = Variable.IntegerVariable(VALUE, 0L)
    private val doubleValue = Variable.DoubleVariable(DOUBLE_VALUE, 0.0)
    private val stringValue = Variable.StringVariable(STRING_VALUE, "initial")
    private val colorValue = Variable.ColorVariable(COLOR_VALUE, Color.parse("#FF000000"))
    private val targetColor = Variable.ColorVariable(TARGET_COLOR, Color.parse("#FF00FF00"))
    private val restarted = Variable.BooleanVariable(RESTARTED, false)
    private val variableController = DivVariableController().apply {
        declare(integerValue)
        declare(doubleValue)
        declare(stringValue)
        declare(colorValue)
        declare(targetColor)
        declare(restarted)
    }
    private val reporter = TestReporter()
    private val externalActionHandler = TestExternalActionHandler()
    private val configuration = configuration()

    @Test
    fun `number animator updates integer variable and runs end actions`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 1024,
                endActions = listOf(action(url = END_URL)),
                endValue = 100.0,
                id = ANIMATOR_ID,
                startValue = 0.0,
                variableName = VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(512)

        assertEquals(50L, integerValue.getValue())

        advanceAnimationBy(512)

        assertEquals(100L, integerValue.getValue())
        assertEquals(
            listOf(actionData(source = DivActionSource.ANIMATION, url = END_URL)),
            externalActionHandler.handledActions,
        )
    }

    @Test
    fun `start action overrides timing values and interpolator for double variable`() =
        runAnimatorTest {
            setAnimatorContent(target(
                animator = numberAnimator(
                    duration = 1000,
                    endValue = 10.0,
                    id = ANIMATOR_ID,
                    interpolator = DivAnimationInterpolator.EASE_IN,
                    startDelay = 500,
                    variableName = DOUBLE_VALUE,
                ),
                startAction = animatorStartAction(
                    animatorId = ANIMATOR_ID,
                    duration = 160,
                    endValue = typedValue(6.0),
                    interpolator = DivAnimationInterpolator.LINEAR,
                    startDelay = 96,
                    startValue = typedValue(2.0),
                ),
            ))

            startTargetAnimation()
            assertEquals(2.0, doubleValue.getValue())
            beginAnimation()
            advanceAnimationBy(48)

            assertEquals(2.0, doubleValue.getValue())

            advanceAnimationBy(128)

            assertEquals(4.0, doubleValue.getValue() as Double, absoluteTolerance = 0.01)

            advanceAnimationBy(80)

            assertEquals(6.0, doubleValue.getValue() as Double, absoluteTolerance = 0.01)
        }

    @Test
    fun `system duration scale applies to delay and duration`() =
        runAnimatorTest(scaleFactor = 2f) {
            setAnimatorContent(target(
                animator = numberAnimator(
                    duration = 160,
                    endValue = 100.0,
                    id = ANIMATOR_ID,
                    startDelay = 80,
                    startValue = 0.0,
                    variableName = VALUE,
                )
            ))

            startTargetAnimation()
            beginAnimation()
            advanceAnimationBy(160)

            assertEquals(0L, integerValue.getValue())

            advanceAnimationBy(160)

            assertEquals(50L, integerValue.getValue())

            advanceAnimationBy(160)

            assertEquals(100L, integerValue.getValue())
        }

    @Test
    fun `root trigger starts animator after target registration`() = runAnimatorTest {
        setDivContent(
            configuration = configuration,
            data = data(
                content = target(numberAnimator(
                    duration = 160,
                    endValue = 100.0,
                    id = ANIMATOR_ID,
                    startValue = 0.0,
                    variableName = VALUE,
                )),
                triggers = listOf(trigger(
                    action = startAction(),
                    condition = "@{true}",
                )),
            ),
        )

        beginAnimation()
        beginAnimation()
        advanceAnimationBy(160)

        assertEquals(100L, integerValue.getValue())
        assertEquals(emptyList(), reporter.errors)
    }

    @Test
    fun `local trigger starts animator after target registration`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 160,
                endValue = 100.0,
                id = ANIMATOR_ID,
                startValue = 0.0,
                variableName = VALUE,
            ),
            triggers = listOf(trigger(
                action = startAction(),
                condition = "@{true}",
            )),
        ))

        beginAnimation()
        beginAnimation()
        advanceAnimationBy(160)

        assertEquals(100L, integerValue.getValue())
        assertEquals(emptyList(), reporter.errors)
    }

    @Test
    fun `zero duration animator waits for start delay`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 0,
                endActions = listOf(action(url = END_URL)),
                endValue = 100.0,
                id = ANIMATOR_ID,
                startDelay = 32,
                startValue = 0.0,
                variableName = VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(16)

        assertEquals(0L, integerValue.getValue())
        assertEquals(emptyList(), externalActionHandler.handledActions)

        advanceAnimationBy(16)

        assertEquals(100L, integerValue.getValue())
        assertEquals(
            listOf(actionData(source = DivActionSource.ANIMATION, url = END_URL)),
            externalActionHandler.handledActions,
        )
    }

    @Test
    fun `zero duration animator ignores fixed repeat count`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                direction = DivAnimationDirection.ALTERNATE,
                duration = 0,
                endValue = 100.0,
                id = ANIMATOR_ID,
                repeatCount = fixedCount(2),
                startDelay = 32,
                startValue = 0.0,
                variableName = VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(32)

        assertEquals(100L, integerValue.getValue())
    }

    @Test
    fun `zero duration infinite animator completes`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 0,
                endActions = listOf(action(url = END_URL)),
                endValue = 100.0,
                id = ANIMATOR_ID,
                repeatCount = infinityCount(),
                startValue = 0.0,
                variableName = VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()

        assertEquals(
            listOf(actionData(source = DivActionSource.ANIMATION, url = END_URL)),
            externalActionHandler.handledActions,
        )
    }

    @Test
    fun `animator without start value uses current variable value`() = runAnimatorTest {
        integerValue.set(20L)
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 1024,
                endValue = 100.0,
                id = ANIMATOR_ID,
                variableName = VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(512)

        assertEquals(60L, integerValue.getValue())
    }

    @Test
    fun `integer end value is evaluated before explicit start`() = runAnimatorTest {
        integerValue.set(100L)
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 160,
                endValue = doubleExpression("@{$VALUE + 100.0}"),
                id = ANIMATOR_ID,
                startValue = 0.0,
                variableName = VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(160)

        assertEquals(200L, integerValue.getValue())
    }

    @Test
    fun `double end value is evaluated before explicit start`() = runAnimatorTest {
        doubleValue.set(100.0)
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 160,
                endValue = doubleExpression("@{$DOUBLE_VALUE + 100}"),
                id = ANIMATOR_ID,
                startValue = 0.0,
                variableName = DOUBLE_VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(160)

        assertEquals(200.0, doubleValue.getValue() as Double, absoluteTolerance = 0.01)
    }

    @Test
    fun `integer start value is captured after delay`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 160,
                endValue = 100.0,
                id = ANIMATOR_ID,
                startDelay = 96,
                variableName = VALUE,
            )
        ))
        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(48)

        runOnIdle { integerValue.set(40L) }
        advanceAnimationBy(48)
        advanceAnimationBy(80)

        assertEquals(70L, integerValue.getValue())
    }

    @Test
    fun `double start value is captured after delay`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 160,
                endValue = 100.0,
                id = ANIMATOR_ID,
                startDelay = 96,
                variableName = DOUBLE_VALUE,
            )
        ))
        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(48)

        runOnIdle { doubleValue.set(40.0) }
        advanceAnimationBy(48)
        advanceAnimationBy(80)

        assertEquals(70.0, doubleValue.getValue() as Double, absoluteTolerance = 0.01)
    }

    @Test
    fun `reverse action starts at end and finishes at start`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 160,
                endValue = 100.0,
                id = ANIMATOR_ID,
                startValue = 0.0,
                variableName = VALUE,
            ),
            startAction = animatorStartAction(
                animatorId = ANIMATOR_ID,
                direction = DivAnimationDirection.REVERSE,
            ),
        ))

        startTargetAnimation()
        beginAnimation()

        assertEquals(100L, integerValue.getValue())

        advanceAnimationBy(160)

        assertEquals(0L, integerValue.getValue())
    }

    @Test
    fun `reverse animator applies initial value synchronously`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 160,
                endValue = 100.0,
                id = ANIMATOR_ID,
                startValue = 0.0,
                variableName = VALUE,
            ),
            startAction = animatorStartAction(
                animatorId = ANIMATOR_ID,
                direction = DivAnimationDirection.REVERSE,
            ),
        ))

        startTargetAnimation()

        assertEquals(100L, integerValue.getValue())
    }

    @Test
    fun `restart repeat keeps end value at exact iteration boundary`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 160,
                endValue = 100.0,
                id = ANIMATOR_ID,
                repeatCount = fixedCount(2),
                startValue = 0.0,
                variableName = VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(160)

        assertEquals(100L, integerValue.getValue())
    }

    @Test
    fun `fixed alternate action completes at the start value`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 160,
                endValue = 100.0,
                id = ANIMATOR_ID,
                startValue = 0.0,
                variableName = VALUE,
            ),
            startAction = animatorStartAction(
                animatorId = ANIMATOR_ID,
                direction = DivAnimationDirection.ALTERNATE,
                repeatCount = fixedCount(2),
            ),
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(320)

        assertEquals(0L, integerValue.getValue())
    }

    @Test
    fun `fixed alternate reverse action starts and completes at the end value`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 160,
                endValue = 100.0,
                id = ANIMATOR_ID,
                startValue = 0.0,
                variableName = VALUE,
            ),
            startAction = animatorStartAction(
                animatorId = ANIMATOR_ID,
                direction = DivAnimationDirection.ALTERNATE_REVERSE,
                repeatCount = fixedCount(2),
            ),
        ))

        startTargetAnimation()
        beginAnimation()
        assertEquals(100L, integerValue.getValue())

        advanceAnimationBy(160)
        assertEquals(0L, integerValue.getValue())

        advanceAnimationBy(160)
        assertEquals(100L, integerValue.getValue())
    }

    @Test
    fun `number animator timing is resolved after the start value is written`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = intExpression("@{$VALUE}"),
                endValue = constant(320.0),
                id = ANIMATOR_ID,
                startValue = 160.0,
                variableName = VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(80)

        assertEquals(240L, integerValue.getValue())

        advanceAnimationBy(80)

        assertEquals(320L, integerValue.getValue())
    }

    @Test
    fun `stop from a trigger on the start value cancels the number animator`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                cancelActions = listOf(action(url = CANCEL_URL)),
                duration = 160,
                endActions = listOf(action(url = END_URL)),
                endValue = 100.0,
                id = ANIMATOR_ID,
                startValue = 5.0,
                variableName = VALUE,
            ),
            triggers = listOf(trigger(
                action = action(scopeId = TARGET_ID, typed = animatorStopAction(ANIMATOR_ID)),
                condition = "@{$VALUE == 5}",
            )),
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(160)

        assertEquals(5L, integerValue.getValue())
        assertEquals(
            listOf(
                actionData(source = DivActionSource.ANIMATION, url = CANCEL_URL),
                actionData(source = DivActionSource.ANIMATION, url = END_URL),
            ),
            externalActionHandler.handledActions,
        )
    }

    @Test
    fun `stop cancels infinite alternating animator before running end actions`() =
        runAnimatorTest {
            setAnimatorContent(container(items = listOf(
                target(
                    animator = numberAnimator(
                        cancelActions = listOf(action(url = CANCEL_URL)),
                        direction = DivAnimationDirection.ALTERNATE,
                        duration = 160,
                        endActions = listOf(action(url = END_URL)),
                        endValue = 100.0,
                        id = ANIMATOR_ID,
                        repeatCount = infinityCount(),
                        startValue = 0.0,
                        variableName = VALUE,
                    )
                ),
                text(
                    action = action(
                        scopeId = TARGET_ID,
                        typed = animatorStopAction(ANIMATOR_ID),
                    ),
                    id = STOP_ID,
                    text = "Stop",
                ),
            )))
            startTargetAnimation()
            beginAnimation()
            advanceAnimationBy(240)

            assertEquals(50L, integerValue.getValue())

            onNodeWithTag(STOP_ID).performClick()
            val stoppedValue = integerValue.getValue()
            advanceAnimationBy(160)

            assertEquals(stoppedValue, integerValue.getValue())
            assertEquals(
                listOf(
                    actionData(source = DivActionSource.ANIMATION, url = CANCEL_URL),
                    actionData(source = DivActionSource.ANIMATION, url = END_URL),
                ),
                externalActionHandler.handledActions,
            )
        }

    @Test
    fun `restart cancels the previous animator before starting again`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                cancelActions = listOf(action(url = CANCEL_URL)),
                duration = 160,
                endActions = listOf(action(url = END_URL)),
                endValue = 100.0,
                id = ANIMATOR_ID,
                repeatCount = infinityCount(),
                startValue = 0.0,
                variableName = VALUE,
            )
        ))
        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(80)

        startTargetAnimation()

        assertEquals(0L, integerValue.getValue())
        assertEquals(
            listOf(
                actionData(source = DivActionSource.ANIMATION, url = CANCEL_URL),
                actionData(source = DivActionSource.ANIMATION, url = END_URL),
            ),
            externalActionHandler.handledActions,
        )
    }

    @Test
    fun `scope target finds animator on its ancestor`() = runAnimatorTest {
        setAnimatorContent(container(
            animators = listOf(numberAnimator(
                duration = 160,
                endValue = 100.0,
                id = ANIMATOR_ID,
                startValue = 0.0,
                variableName = VALUE,
            )),
            items = listOf(text(
                action = startAction(scopeId = CHILD_ID),
                id = CHILD_ID,
                text = expression("@{$VALUE}"),
                variables = listOf(variable(VALUE, 0L)),
            )),
        ))

        onNodeWithTag(CHILD_ID).performClick()
        beginAnimation()
        advanceAnimationBy(160)

        onNodeWithTag(CHILD_ID).assertTextEquals("100")
        assertEquals(0L, integerValue.getValue())
    }

    @Test
    fun `disabling animations finishes running animator without cancellation`() = runAnimatorTest {
        val animationsEnabled = MutableStateFlow(true)
        setAnimatorContent(
            target(
                animator = numberAnimator(
                    cancelActions = listOf(action(url = CANCEL_URL)),
                    duration = 160,
                    endActions = listOf(action(url = END_URL)),
                    endValue = 100.0,
                    id = ANIMATOR_ID,
                    startValue = 0.0,
                    variableName = VALUE,
                )
            ),
            configuration(animationsEnabled),
        )
        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(80)

        runOnIdle { animationsEnabled.value = false }
        mainClock.advanceTimeByFrame()
        waitForIdle()

        assertEquals(100L, integerValue.getValue())
        assertEquals(
            listOf(actionData(source = DivActionSource.ANIMATION, url = END_URL)),
            externalActionHandler.handledActions,
        )
    }

    @Test
    fun `disabling animations finishes infinite alternate animator at end value`() =
        runAnimatorTest {
            val animationsEnabled = MutableStateFlow(true)
            setAnimatorContent(
                target(
                    animator = numberAnimator(
                        direction = DivAnimationDirection.ALTERNATE,
                        duration = 160,
                        endValue = 100.0,
                        id = ANIMATOR_ID,
                        repeatCount = infinityCount(),
                        startValue = 0.0,
                        variableName = VALUE,
                    )
                ),
                configuration(animationsEnabled),
            )
            startTargetAnimation()
            beginAnimation()
            advanceAnimationBy(240)

            runOnIdle { animationsEnabled.value = false }
            mainClock.advanceTimeByFrame()
            waitForIdle()

            assertEquals(100L, integerValue.getValue())
        }

    @Test
    fun `leaving composition cancels running animator`() = runAnimatorTest {
        val data = data(target(
            animator = numberAnimator(
                cancelActions = listOf(action(url = CANCEL_URL)),
                duration = 160,
                endActions = listOf(action(url = END_URL)),
                endValue = 100.0,
                id = ANIMATOR_ID,
                startValue = 0.0,
                variableName = VALUE,
            )
        ))
        var visible by mutableStateOf(true)
        setContentWithDivContext(configuration = configuration) {
            if (visible) DivView(data)
        }
        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(80)

        runOnIdle { visible = false }
        mainClock.advanceTimeByFrame()
        waitForIdle()

        assertEquals(
            listOf(
                actionData(source = DivActionSource.ANIMATION, url = CANCEL_URL),
                actionData(source = DivActionSource.ANIMATION, url = END_URL),
            ),
            externalActionHandler.handledActions,
        )
    }

    @Test
    fun `color animator interpolates argb channels and runs end actions`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = colorAnimator(
                duration = 1024,
                endActions = listOf(action(url = END_URL)),
                endValue = "#FF304050",
                id = ANIMATOR_ID,
                startValue = "#00102030",
                variableName = COLOR_VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(256)

        assertEquals(Color.parse("#401C2B3A"), colorValue.getValue())

        advanceAnimationBy(768)

        assertEquals(Color.parse("#FF304050"), colorValue.getValue())
        assertEquals(
            listOf(actionData(source = DivActionSource.ANIMATION, url = END_URL)),
            externalActionHandler.handledActions,
        )
    }

    @Test
    fun `color animator interpolates in linear light like ArgbEvaluator`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = colorAnimator(
                duration = 160,
                endValue = "#FFFFFFFF",
                id = ANIMATOR_ID,
                startValue = "#FF000000",
                variableName = COLOR_VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(80)

        assertEquals(Color.parse("#FFBABABA"), colorValue.getValue())
    }

    @Test
    fun `start action overrides color start and end values`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = colorAnimator(
                duration = 160,
                endValue = "#FFFFFFFF",
                id = ANIMATOR_ID,
                startValue = "#FF000000",
                variableName = COLOR_VALUE,
            ),
            startAction = animatorStartAction(
                animatorId = ANIMATOR_ID,
                endValue = typedColorValue(0xFF303030),
                startValue = typedColorValue(0xFF101010),
            ),
        ))

        startTargetAnimation()

        assertEquals(Color.parse("#FF101010"), colorValue.getValue())

        beginAnimation()
        advanceAnimationBy(80)

        assertEquals(Color.parse("#FF242424"), colorValue.getValue())

        advanceAnimationBy(80)

        assertEquals(Color.parse("#FF303030"), colorValue.getValue())
    }

    @Test
    fun `start action overrides timing values and direction for color variable`() =
        runAnimatorTest {
            setAnimatorContent(target(
                animator = colorAnimator(
                    duration = 1000,
                    endValue = "#FF0000F0",
                    id = ANIMATOR_ID,
                    interpolator = DivAnimationInterpolator.EASE_IN,
                    startDelay = 500,
                    startValue = "#FF000010",
                    variableName = COLOR_VALUE,
                ),
                startAction = animatorStartAction(
                    animatorId = ANIMATOR_ID,
                    direction = DivAnimationDirection.ALTERNATE,
                    duration = 160,
                    interpolator = DivAnimationInterpolator.LINEAR,
                    repeatCount = fixedCount(2),
                    startDelay = 96,
                ),
            ))

            startTargetAnimation()
            beginAnimation()
            advanceAnimationBy(48)

            assertEquals(Color.parse("#FF000010"), colorValue.getValue())

            advanceAnimationBy(128)

            assertEquals(Color.parse("#FF0000AF"), colorValue.getValue())

            advanceAnimationBy(80)

            assertEquals(Color.parse("#FF0000F0"), colorValue.getValue())

            advanceAnimationBy(160)

            assertEquals(Color.parse("#FF000010"), colorValue.getValue())
        }

    @Test
    fun `color animator without start value uses current variable value`() = runAnimatorTest {
        colorValue.set(Color.parse("#FF202020"))
        setAnimatorContent(target(
            animator = colorAnimator(
                duration = 160,
                endValue = "#FF404040",
                id = ANIMATOR_ID,
                variableName = COLOR_VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(80)

        assertEquals(Color.parse("#FF333333"), colorValue.getValue())
    }

    @Test
    fun `color start value is captured after delay`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = colorAnimator(
                duration = 160,
                endValue = "#FF0000FE",
                id = ANIMATOR_ID,
                startDelay = 96,
                variableName = COLOR_VALUE,
            )
        ))
        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(48)

        runOnIdle { colorValue.set(Color.parse("#FF000040")) }
        advanceAnimationBy(48)
        advanceAnimationBy(80)

        assertEquals(Color.parse("#FF0000BD"), colorValue.getValue())
    }

    @Test
    fun `color end value is evaluated before explicit start`() = runAnimatorTest {
        colorValue.set(Color.parse("#FF00FF00"))
        setAnimatorContent(target(
            animator = colorAnimator(
                duration = 160,
                endValue = colorExpression("@{setColorBlue($COLOR_VALUE, 1.0)}"),
                id = ANIMATOR_ID,
                startValue = "#FF000000",
                variableName = COLOR_VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(160)

        assertEquals(Color.parse("#FF00FFFF"), colorValue.getValue())
    }

    @Test
    fun `repeating color animator restarts from the start color`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = colorAnimator(
                duration = 160,
                endValue = "#FF0000FE",
                id = ANIMATOR_ID,
                repeatCount = fixedCount(2),
                startValue = "#FF000000",
                variableName = COLOR_VALUE,
            )
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(224)

        assertEquals(Color.parse("#FF0000A7"), colorValue.getValue())
    }

    @Test
    fun `restarted color animator ends at the changed end value`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = colorAnimator(
                duration = 160,
                endValue = colorExpression("@{$TARGET_COLOR}"),
                id = ANIMATOR_ID,
                variableName = COLOR_VALUE,
            )
        ))
        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(160)

        assertEquals(Color.parse("#FF00FF00"), colorValue.getValue())

        runOnIdle { targetColor.set(Color.parse("#FFFF0000")) }
        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(160)

        assertEquals(Color.parse("#FFFF0000"), colorValue.getValue())
    }

    @Test
    fun `stop from a trigger on the start color cancels the color animator`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = colorAnimator(
                cancelActions = listOf(action(url = CANCEL_URL)),
                direction = DivAnimationDirection.REVERSE,
                duration = 160,
                endActions = listOf(action(url = END_URL)),
                endValue = "#FF0000FF",
                id = ANIMATOR_ID,
                startValue = "#FFFF0000",
                variableName = COLOR_VALUE,
            ),
            triggers = listOf(trigger(
                action = action(scopeId = TARGET_ID, typed = animatorStopAction(ANIMATOR_ID)),
                condition = "@{$COLOR_VALUE == toColor('#FFFF0000')}",
            )),
        ))

        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(160)

        assertEquals(Color.parse("#FFFF0000"), colorValue.getValue())
        assertEquals(
            listOf(
                actionData(source = DivActionSource.ANIMATION, url = CANCEL_URL),
                actionData(source = DivActionSource.ANIMATION, url = END_URL),
            ),
            externalActionHandler.handledActions,
        )
    }

    @Test
    fun `zero repeat count repeats the color animator until stopped`() = runAnimatorTest {
        setAnimatorContent(container(items = listOf(
            target(
                animator = colorAnimator(
                    duration = 160,
                    endActions = listOf(action(url = END_URL)),
                    endValue = "#FF0000FE",
                    id = ANIMATOR_ID,
                    repeatCount = fixedCount(0),
                    startValue = "#FF000000",
                    variableName = COLOR_VALUE,
                )
            ),
            text(
                action = action(
                    scopeId = TARGET_ID,
                    typed = animatorStopAction(ANIMATOR_ID),
                ),
                id = STOP_ID,
                text = "Stop",
            ),
        )))
        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(240)

        assertEquals(Color.parse("#FF0000B9"), colorValue.getValue())
        assertEquals(emptyList(), externalActionHandler.handledActions)

        onNodeWithTag(STOP_ID).performClick()
        val stoppedValue = colorValue.getValue()
        advanceAnimationBy(160)

        assertEquals(stoppedValue, colorValue.getValue())
        assertEquals(
            listOf(actionData(source = DivActionSource.ANIMATION, url = END_URL)),
            externalActionHandler.handledActions,
        )
    }

    @Test
    fun `restart from cancel actions keeps a single running color animator`() = runAnimatorTest {
        setAnimatorContent(container(items = listOf(
            target(
                animator = colorAnimator(
                    cancelActions = listOf(
                        action(url = "div-action://set_variable?name=$RESTARTED&value=true")
                    ),
                    duration = 160,
                    endActions = listOf(action(url = END_URL)),
                    endValue = "#FF0000FE",
                    id = ANIMATOR_ID,
                    startValue = "#FF000000",
                    variableName = COLOR_VALUE,
                ),
                triggers = listOf(trigger(
                    action = action(
                        scopeId = TARGET_ID,
                        typed = animatorStartAction(ANIMATOR_ID, repeatCount = infinityCount()),
                    ),
                    condition = "@{$RESTARTED}",
                )),
            ),
            text(
                action = action(
                    scopeId = TARGET_ID,
                    typed = animatorStopAction(ANIMATOR_ID),
                ),
                id = STOP_ID,
                text = "Stop",
            ),
        )))
        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(80)

        startTargetAnimation()

        assertEquals(Color.parse("#FF000000"), colorValue.getValue())

        beginAnimation()
        advanceAnimationBy(400)

        assertEquals(Color.parse("#FF0000B9"), colorValue.getValue())
        val endAction = actionData(source = DivActionSource.ANIMATION, url = END_URL)
        assertEquals(listOf(endAction), externalActionHandler.handledActions)

        onNodeWithTag(STOP_ID).performClick()
        val stoppedValue = colorValue.getValue()
        advanceAnimationBy(320)

        assertEquals(stoppedValue, colorValue.getValue())
        assertEquals(listOf(endAction, endAction), externalActionHandler.handledActions)
    }

    @Test
    fun `stop cancels infinite color animator before running end actions`() = runAnimatorTest {
        setAnimatorContent(container(items = listOf(
            target(
                animator = colorAnimator(
                    cancelActions = listOf(action(url = CANCEL_URL)),
                    duration = 160,
                    endActions = listOf(action(url = END_URL)),
                    endValue = "#FF0000FE",
                    id = ANIMATOR_ID,
                    repeatCount = infinityCount(),
                    startValue = "#FF000000",
                    variableName = COLOR_VALUE,
                )
            ),
            text(
                action = action(
                    scopeId = TARGET_ID,
                    typed = animatorStopAction(ANIMATOR_ID),
                ),
                id = STOP_ID,
                text = "Stop",
            ),
        )))
        startTargetAnimation()
        beginAnimation()
        advanceAnimationBy(80)

        assertEquals(Color.parse("#FF0000B9"), colorValue.getValue())

        onNodeWithTag(STOP_ID).performClick()
        val stoppedValue = colorValue.getValue()
        advanceAnimationBy(160)

        assertEquals(stoppedValue, colorValue.getValue())
        assertEquals(
            listOf(
                actionData(source = DivActionSource.ANIMATION, url = CANCEL_URL),
                actionData(source = DivActionSource.ANIMATION, url = END_URL),
            ),
            externalActionHandler.handledActions,
        )
    }

    @Test
    fun `missing animator reports an error`() = runAnimatorTest {
        reporter.failOnError = false
        setAnimatorContent(text(
            action = startAction(),
            animators = listOf(numberAnimator(
                duration = 100,
                endValue = 1.0,
                id = "other",
                variableName = VALUE,
            )),
            id = TARGET_ID,
            text = "Start",
        ))

        startTargetAnimation()

        assertEquals(listOf("Animator with id '$ANIMATOR_ID' not found"), reporter.errors)
    }

    @Test
    fun `incompatible animator variable reports an error`() = runAnimatorTest {
        reporter.failOnError = false
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 100,
                endValue = 100.0,
                id = ANIMATOR_ID,
                variableName = STRING_VALUE,
            )
        ))

        startTargetAnimation()

        assertEquals(
            listOf("Number animator variable has incompatible type: '$STRING_VALUE'"),
            reporter.errors,
        )
    }

    @Test
    fun `missing animator variable reports an error`() = runAnimatorTest {
        reporter.failOnError = false
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 160,
                endValue = 100.0,
                id = ANIMATOR_ID,
                variableName = "missing",
            )
        ))

        startTargetAnimation()

        assertEquals(listOf("Number animator variable not found: 'missing'"), reporter.errors)
    }

    @Test
    fun `duplicate animator id reports an error`() = runAnimatorTest {
        reporter.failOnError = false
        val animator = numberAnimator(
            duration = 160,
            endValue = 100.0,
            id = ANIMATOR_ID,
            variableName = VALUE,
        )
        setAnimatorContent(text(
            action = startAction(),
            animators = listOf(animator, animator),
            id = TARGET_ID,
            text = "Start",
        ))

        startTargetAnimation()

        assertEquals(listOf("Animator with id '$ANIMATOR_ID' is ambiguous"), reporter.errors)
    }

    @Test
    fun `color animator on non-color variable reports an error`() = runAnimatorTest {
        reporter.failOnError = false
        setAnimatorContent(target(
            animator = colorAnimator(
                duration = 160,
                endValue = "#FF000000",
                id = ANIMATOR_ID,
                variableName = VALUE,
            )
        ))

        startTargetAnimation()

        assertEquals(
            listOf("Color animator variable has incompatible type: '$VALUE'"),
            reporter.errors,
        )
    }

    @Test
    fun `missing color animator variable reports an error`() = runAnimatorTest {
        reporter.failOnError = false
        setAnimatorContent(target(
            animator = colorAnimator(
                duration = 160,
                endValue = "#FF000000",
                id = ANIMATOR_ID,
                variableName = "missing",
            )
        ))

        startTargetAnimation()

        assertEquals(listOf("Color animator variable not found: 'missing'"), reporter.errors)
    }

    @Test
    fun `ambiguous scope reports an error`() = runAnimatorTest {
        reporter.failOnError = false
        setAnimatorContent(container(
            animators = listOf(numberAnimator(
                duration = 100,
                endValue = 1.0,
                id = ANIMATOR_ID,
                variableName = VALUE,
            )),
            items = listOf(
                text(id = TARGET_ID, text = "First"),
                text(id = TARGET_ID, text = "Second"),
                text(action = startAction(), id = START_ID, text = "Start"),
            ),
        ))

        onNodeWithTag(START_ID).performClick()

        assertEquals(listOf("Scope with id '$TARGET_ID' is ambiguous"), reporter.errors)
    }

    @Test
    fun `missing scope reports an error after target registration`() = runAnimatorTest {
        reporter.failOnError = false
        setAnimatorContent(text(
            action = startAction(scopeId = MISSING_SCOPE_ID),
            id = START_ID,
            text = "Start",
        ))

        onNodeWithTag(START_ID).performClick()
        beginAnimation()

        assertEquals(listOf("Scope with id '$MISSING_SCOPE_ID' not found"), reporter.errors)
    }

    @Test
    fun `animator action without scope is ignored`() = runAnimatorTest {
        setAnimatorContent(target(
            animator = numberAnimator(
                duration = 100,
                endValue = 100.0,
                id = ANIMATOR_ID,
                variableName = VALUE,
            ),
            scopeId = null,
        ))

        startTargetAnimation()
        mainClock.advanceTimeBy(200)

        assertEquals(0L, integerValue.getValue())
        assertEquals(emptyList(), reporter.errors)
    }

    private fun runAnimatorTest(
        scaleFactor: Float = 1f,
        block: ComposeUiTest.() -> Unit,
    ) = runComposeUiTest(effectContext = TestMotionDurationScale(scaleFactor)) {
        mainClock.autoAdvance = false
        block()
    }

    private fun configuration(
        animationsEnabled: MutableStateFlow<Boolean>? = null,
    ): DivConfiguration = divConfiguration {
        actionHandler = externalActionHandler
        animationsEnabledProvider = animationsEnabled?.let { state ->
            object : DivAnimationsEnabledProvider {
                override val animationsEnabled = state
            }
        } ?: DivAnimationsEnabledProvider.DEFAULT
        reporter = this@DivViewWithAnimatorsTest.reporter
        variableController = this@DivViewWithAnimatorsTest.variableController
    }

    private fun target(
        animator: DivAnimator,
        scopeId: String? = TARGET_ID,
        startAction: DivActionTyped = animatorStartAction(ANIMATOR_ID),
        triggers: List<DivTrigger>? = null,
    ): Div = text(
        action = action(scopeId = scopeId, typed = startAction),
        animators = listOf(animator),
        id = TARGET_ID,
        text = "Start",
        triggers = triggers,
    )

    private fun startAction(scopeId: String = TARGET_ID) = action(
        scopeId = scopeId,
        typed = animatorStartAction(ANIMATOR_ID),
    )

    private fun ComposeUiTest.setAnimatorContent(
        content: Div,
        configuration: DivConfiguration = this@DivViewWithAnimatorsTest.configuration,
    ) {
        setDivContent(configuration, content)
    }

    private fun ComposeUiTest.startTargetAnimation() {
        onNodeWithTag(TARGET_ID).performClick()
    }

    private fun ComposeUiTest.beginAnimation() {
        mainClock.advanceTimeByFrame()
        waitForIdle()
    }

    private fun ComposeUiTest.advanceAnimationBy(durationMillis: Long) {
        mainClock.advanceTimeBy(durationMillis)
        waitForIdle()
    }

    private class TestMotionDurationScale(
        override val scaleFactor: Float,
    ) : MotionDurationScale

    private companion object {
        const val ANIMATOR_ID = "rotation"
        const val CANCEL_URL = "test://cancel"
        const val CHILD_ID = "child"
        const val COLOR_VALUE = "color_value"
        const val DOUBLE_VALUE = "double_value"
        const val END_URL = "test://end"
        const val MISSING_SCOPE_ID = "missing"
        const val RESTARTED = "restarted"
        const val START_ID = "start"
        const val STOP_ID = "stop"
        const val STRING_VALUE = "string_value"
        const val TARGET_COLOR = "target_color"
        const val TARGET_ID = "target"
        const val VALUE = "value"
    }
}
