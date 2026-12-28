package com.yandex.div.compose.views.slider

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.accessibility
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.slider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@OptIn(ExperimentalTestApi::class)
class SliderSemanticsTest : ComposeTestBase() {
    private val value = Variable.IntegerVariable(name = "value", defaultValue = 30)
    private val secondaryValue = Variable.IntegerVariable(
        name = "secondary_value",
        defaultValue = 70,
    )

    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = DivVariableController().apply { declare(value, secondaryValue) }
    }

    private val thumb = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
    private val rangeStart = thumb and hasContentDescription("Minimum price")
    private val rangeEnd = thumb and hasContentDescription("Maximum price")

    @Test
    fun `thumb is described by the slider accessibility description`() = runComposeUiTest {
        setSliderContent(accessibility = accessibility(description = "Volume"))

        onNode(thumb).assertContentDescriptionEquals("Volume")
    }

    @Test
    fun `slider element itself has no content description`() = runComposeUiTest {
        setSliderContent(accessibility = accessibility(description = "Volume"))

        onNodeWithTag("slider")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    @Test
    fun `range slider thumbs use the slider accessibility description`() = runComposeUiTest {
        setSliderContent(
            accessibility = accessibility(description = "Price"),
            hasSecondaryThumb = true,
        )

        assertEquals(listOf("Price", "Price"), thumbDescriptions())
    }

    @Test
    fun `range slider thumbs have no description when none is provided`() = runComposeUiTest {
        setSliderContent(hasSecondaryThumb = true)

        onAllNodes(thumb).assertCountEquals(2)
            .assertAll(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    @Test
    fun `secondary value accessibility describes the secondary thumb`() = runComposeUiTest {
        setSliderContent(
            accessibility = accessibility(description = "Price"),
            hasSecondaryThumb = true,
            secondaryValueAccessibility = accessibility(description = "Maximum price"),
        )

        assertEquals(listOf("Price", "Maximum price"), thumbDescriptions())
    }

    @Test
    fun `excluded secondary value accessibility hides the secondary thumb`() = runComposeUiTest {
        setSliderContent(
            accessibility = accessibility(description = "Price"),
            hasSecondaryThumb = true,
            secondaryValueAccessibility = accessibility(mode = DivAccessibility.Mode.EXCLUDE),
        )

        assertEquals(listOf("Price"), thumbDescriptions())
    }

    @Test
    fun `excluded slider accessibility hides the thumbs`() = runComposeUiTest {
        setSliderContent(
            accessibility = accessibility(mode = DivAccessibility.Mode.EXCLUDE),
            hasSecondaryThumb = true,
        )

        onAllNodes(thumb).assertCountEquals(0)
    }

    @Test
    fun `merged slider accessibility keeps the thumbs separate`() = runComposeUiTest {
        setSliderContent(
            accessibility = accessibility(
                description = "Price",
                mode = DivAccessibility.Mode.MERGE,
            ),
            hasSecondaryThumb = true,
        )

        assertEquals(listOf("Price", "Price"), thumbDescriptions())
    }

    @Test
    fun `thumb reports its value within the slider range`() = runComposeUiTest {
        setSliderContent()

        val rangeInfo = onNode(thumb).rangeInfo()
        assertEquals(30f, rangeInfo.current)
        assertEquals(0f..100f, rangeInfo.range)
    }

    @Test
    fun `secondary thumb reports the secondary value`() = runComposeUiTest {
        setRangeContent()

        assertEquals(70f, onNode(rangeEnd).rangeInfo().current)
    }

    @Test
    fun `thumb node covers the thumb at its value`() = runComposeUiTest {
        setSliderContent()

        onNode(thumb).assertLeftPositionInRootIsEqualTo(54.dp)
    }

    @Test
    fun `thumb node follows the variable`() = runComposeUiTest {
        setSliderContent()

        value.set(100L)

        onNode(thumb).assertLeftPositionInRootIsEqualTo(180.dp)
    }

    @Test
    fun `thumb node covers the thumb at its value in rtl`() = runComposeUiTest {
        setSliderContent(layoutDirection = LayoutDirection.Rtl)

        onNode(thumb).assertLeftPositionInRootIsEqualTo(126.dp)
    }

    @Test
    fun `range thumb nodes cover the whole thumbs when apart`() = runComposeUiTest {
        setRangeContent()

        onNode(rangeStart)
            .assertLeftPositionInRootIsEqualTo(54.dp)
            .assertWidthIsEqualTo(20.dp)
    }

    @Test
    fun `overlapping thumbs split their nodes at the middle between them`() = runComposeUiTest {
        value.set(50L)
        secondaryValue.set(50L)
        setRangeContent()

        onNode(rangeStart)
            .assertLeftPositionInRootIsEqualTo(90.dp)
            .assertWidthIsEqualTo(10.dp)
        onNode(rangeEnd)
            .assertLeftPositionInRootIsEqualTo(100.dp)
            .assertWidthIsEqualTo(10.dp)
    }

    @Test
    fun `overlapping thumbs in rtl give the start half to the range start`() = runComposeUiTest {
        value.set(50L)
        secondaryValue.set(50L)
        setRangeContent(layoutDirection = LayoutDirection.Rtl)

        onNode(rangeStart)
            .assertLeftPositionInRootIsEqualTo(100.dp)
            .assertWidthIsEqualTo(10.dp)
        onNode(rangeEnd)
            .assertLeftPositionInRootIsEqualTo(90.dp)
            .assertWidthIsEqualTo(10.dp)
    }

    @Test
    fun `thumb states its value`() = runComposeUiTest {
        setSliderContent()

        onNode(thumb)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "30"))
    }

    @Test
    fun `thumb state follows the variable`() = runComposeUiTest {
        setSliderContent()

        value.set(45L)

        onNode(thumb)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "45"))
    }

    @Test
    fun `set progress writes the rounded value to the variable`() = runComposeUiTest {
        setSliderContent()

        onNode(thumb).performSemanticsAction(SemanticsActions.SetProgress) { it(55.4f) }

        assertEquals(55L, value.getValue())
    }

    @Test
    fun `set progress on the secondary thumb writes the secondary variable`() = runComposeUiTest {
        setRangeContent()

        onNode(rangeEnd).performSemanticsAction(SemanticsActions.SetProgress) { it(55f) }

        assertEquals(55L, secondaryValue.getValue())
        assertEquals(30L, value.getValue())
    }

    @Test
    fun `set progress beyond the range moves the thumb to the range end`() = runComposeUiTest {
        setSliderContent()

        onNode(thumb).performSemanticsAction(SemanticsActions.SetProgress) { it(150f) }

        assertEquals(100L, value.getValue())
    }

    @Test
    fun `set progress beyond the range of a thumb at the range end reports no change`() =
        runComposeUiTest {
            value.set(100L)
            setSliderContent()

            var isChanged = true
            onNode(thumb).performSemanticsAction(SemanticsActions.SetProgress) {
                isChanged = it(150f)
            }

            assertFalse(isChanged)
        }

    @Test
    fun `set progress to not a number keeps the value`() = runComposeUiTest {
        setSliderContent()

        onNode(thumb).performSemanticsAction(SemanticsActions.SetProgress) { it(Float.NaN) }

        assertEquals(30L, value.getValue())
    }

    @Test
    fun `scroll backward moves the thumb by five percent of the range rounded half up`() =
        runComposeUiTest {
            value.set(100L)
            setSliderContent(maxValue = constant(1010L))

            onNode(thumb).scrollBackward()

            assertEquals(49L, value.getValue())
        }

    @Test
    fun `scroll backward on a range of one value moves the thumb by one value`() =
        runComposeUiTest {
            value.set(1L)
            setSliderContent(maxValue = constant(1L))

            onNode(thumb).scrollBackward()

            assertEquals(0L, value.getValue())
        }

    @Test
    fun `set progress on a disabled slider keeps the value`() = runComposeUiTest {
        setSliderContent(isEnabled = constant(false))

        var isChanged = true
        onNode(thumb).performSemanticsAction(SemanticsActions.SetProgress) {
            isChanged = it(55f)
        }

        assertFalse(isChanged)
        assertEquals(30L, value.getValue())
    }

    @Test
    fun `thumb of a disabled slider is a disabled seek bar`() = runComposeUiTest {
        setSliderContent(isEnabled = constant(false))

        onNode(thumb)
            .assertIsNotEnabled()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
    }

    private fun SemanticsNodeInteraction.rangeInfo() =
        fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]

    private fun SemanticsNodeInteraction.scrollBackward() {
        val rangeInfo = rangeInfo()
        val span = rangeInfo.range.endInclusive - rangeInfo.range.start
        val increment = if (rangeInfo.steps > 0) span / (rangeInfo.steps + 1) else span / 20
        performSemanticsAction(SemanticsActions.SetProgress) { it(rangeInfo.current - increment) }
    }

    private fun ComposeUiTest.thumbDescriptions(): List<String> {
        return onAllNodes(thumb).fetchSemanticsNodes().map {
            it.config[SemanticsProperties.ContentDescription].single()
        }
    }

    private fun ComposeUiTest.setRangeContent(
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    ) {
        setSliderContent(
            accessibility = accessibility(description = "Minimum price"),
            secondaryValueAccessibility = accessibility(description = "Maximum price"),
            hasSecondaryThumb = true,
            layoutDirection = layoutDirection,
        )
    }

    private fun ComposeUiTest.setSliderContent(
        accessibility: DivAccessibility? = null,
        hasSecondaryThumb: Boolean = false,
        isEnabled: Expression<Boolean> = constant(true),
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        maxValue: Expression<Long> = constant(100L),
        secondaryValueAccessibility: DivAccessibility? = null,
    ) {
        val data = data(
            slider(
                accessibility = accessibility,
                id = "slider",
                isEnabled = isEnabled,
                maxValue = maxValue,
                secondaryValueAccessibility = secondaryValueAccessibility,
                thumbSecondaryValueVariable = secondaryValue.name.takeIf { hasSecondaryThumb },
                thumbValueVariable = value.name,
            )
        )
        setContentWithDivContext(configuration = configuration) {
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                DivView(data = data)
            }
        }
    }
}
