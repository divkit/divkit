package com.yandex.div.compose.views

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivAccessibility.Mode
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivSize
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.accessibility
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.insets
import com.yandex.div.test.model.switch
import com.yandex.div.test.model.wrapContent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivSwitchViewTest : ComposeTestBase() {
    private val isOn = Variable.BooleanVariable("is_on", false)
    private val variableController = DivVariableController().apply { declare(isOn) }
    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = this@DivSwitchViewTest.variableController
    }
    private val tag = "switch"

    @Test
    fun `tap on element corner toggles variable`() = runComposeUiTest {
        setSwitchContent(width = fixed(constant(200L)), height = fixed(constant(200L)))

        onNodeWithTag(tag).apply {
            assertCoversElement(200.dp)
            performTouchInput { click(topLeft) }
        }

        assertIsOnVariable(true)
        onNodeWithTag(tag).assertIsOn()
    }

    @Test
    fun `tap on paddings toggles variable`() = runComposeUiTest {
        setSwitchContent(
            width = fixed(constant(200L)),
            height = fixed(constant(200L)),
            paddings = insets(start = 40, end = 40, top = 40, bottom = 40),
        )

        onNodeWithTag(tag).apply {
            assertCoversElement(200.dp)
            performTouchInput { click(topLeft) }
        }

        assertIsOnVariable(true)
        onNodeWithTag(tag).assertIsOn()
    }

    @Test
    fun `tap on switch toggles variable`() = runComposeUiTest {
        setSwitchContent()

        onNodeWithTag(tag).performClick()

        assertIsOnVariable(true)
        onNodeWithTag(tag).assertIsOn()
    }

    @Test
    fun `tap is ignored when is_enabled is false`() = runComposeUiTest {
        setSwitchContent(isEnabled = constant(false))

        onNodeWithTag(tag).apply {
            assertIsNotEnabled()
            performClick()
        }

        assertIsOnVariable(false)
        onNodeWithTag(tag).assertIsOff()
    }

    @Test
    fun `is_enabled expression is observed`() = runComposeUiTest {
        val isEnabled = Variable.BooleanVariable("is_enabled", false)
        variableController.declare(isEnabled)
        setSwitchContent(isEnabled = booleanExpression("@{is_enabled}"))

        onNodeWithTag(tag).performClick()

        assertIsOnVariable(false)

        isEnabled.set(true)
        waitForIdle()
        onNodeWithTag(tag).performClick()

        assertIsOnVariable(true)
    }

    @Test
    fun `variable change updates checked state`() = runComposeUiTest {
        setSwitchContent()

        onNodeWithTag(tag).assertIsOff()

        isOn.set(true)
        waitForIdle()

        onNodeWithTag(tag).assertIsOn()
    }

    @Test
    fun `wrap_content element is sized by the switch alone`() = runComposeUiTest {
        setSwitchContent()

        onNodeWithTag(tag).assertSizeIsEqualTo(SWITCH_WIDTH, SWITCH_HEIGHT)
    }

    @Test
    fun `wrap_content element grows by paddings`() = runComposeUiTest {
        setSwitchContent(paddings = insets(start = 8, end = 8, top = 4, bottom = 4))

        onNodeWithTag(tag).assertSizeIsEqualTo(SWITCH_WIDTH + 16.dp, SWITCH_HEIGHT + 8.dp)
    }

    @Test
    fun `element is the single toggleable node with switch role`() = runComposeUiTest {
        setSwitchContent()

        onAllNodes(isToggleable()).assertCountEquals(1)
        onNodeWithTag(tag).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch),
        )
    }

    @Test
    fun `element is the single accessible node`() = runComposeUiTest {
        setSwitchContent(accessibility = accessibility(description = "Airplane mode"))

        onAllNodes(isToggleable()).assertCountEquals(1)
        onNodeWithTag(tag).assertIsSwitchNode("Airplane mode")
    }

    @Test
    fun `element stays the single accessible node with mode merge`() = runComposeUiTest {
        setSwitchContent(
            accessibility = accessibility(description = "Airplane mode", mode = Mode.MERGE),
        )

        onAllNodes(isToggleable()).assertCountEquals(1)
        onNodeWithTag(tag).assertIsSwitchNode("Airplane mode")
    }

    private fun SemanticsNodeInteraction.assertIsSwitchNode(description: String) {
        assert(hasContentDescription(description))
        assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        assertIsOff()
        assertHasClickAction()
    }

    private fun SemanticsNodeInteraction.assertCoversElement(size: Dp) {
        assertPositionInRootIsEqualTo(0.dp, 0.dp)
        assertSizeIsEqualTo(size, size)
    }

    private fun SemanticsNodeInteraction.assertSizeIsEqualTo(width: Dp, height: Dp) {
        assertWidthIsEqualTo(width)
        assertHeightIsEqualTo(height)
    }

    private fun assertIsOnVariable(expected: Boolean) {
        assertEquals(expected, isOn.getValue(), "is_on variable")
    }

    private fun ComposeUiTest.setSwitchContent(
        accessibility: DivAccessibility? = null,
        height: DivSize = wrapContent(),
        isEnabled: Expression<Boolean> = constant(true),
        paddings: DivEdgeInsets? = null,
        width: DivSize = wrapContent(),
    ) {
        setDivContent(
            configuration = configuration,
            content = switch(
                accessibility = accessibility,
                height = height,
                id = tag,
                isEnabled = isEnabled,
                isOnVariable = isOn.name,
                paddings = paddings,
                width = width,
            )
        )
    }
}

/**
 * Material3 `SwitchTokens` track size: with no handler of its own the switch adds no
 * touch target.
 */
private val SWITCH_WIDTH = 52.dp
private val SWITCH_HEIGHT = 32.dp
