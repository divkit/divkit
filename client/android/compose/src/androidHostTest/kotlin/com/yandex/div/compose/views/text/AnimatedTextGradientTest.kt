package com.yandex.div.compose.views.text

import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivConfiguration
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContent
import com.yandex.div.compose.utils.gradient.LinearGradientBrush
import com.yandex.div.compose.utils.gradient.RadialGradientBrush
import com.yandex.div.model.Div
import com.yandex.div.model.DivAnimatedTextGradient
import com.yandex.div.model.DivRadialGradient
import com.yandex.div.model.DivStaticTextGradient
import com.yandex.div.model.DivText
import com.yandex.div.model.DivTextGradient
import com.yandex.div.model.expression.ConstantExpressionList
import com.yandex.div.model.expression.Expression
import com.yandex.div.render.common.animation.DivAnimationsEnabledProvider
import com.yandex.div.render.common.gradient.AnimatedGradientMath
import com.yandex.div.test.model.animatedTextGradient
import com.yandex.div.test.model.data
import com.yandex.div.test.model.text
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.util.ReflectionHelpers.getField
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import com.yandex.div.core.type.Color as DivColor

@RunWith(AndroidJUnit4::class)
class AnimatedTextGradientTest {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun setUp() {
        rule.mainClock.autoAdvance = false
    }

    @Test
    fun `animated gradient renders through real DivText`() {
        render(animatedText())

        val gradientStyle = renderedText().spanStyles.single().item

        assertIs<LinearGradientBrush>(gradientStyle.brush)
    }

    @Test
    fun `zero duration keeps static gradient`() {
        render(animatedText(duration = 0L))

        rule.mainClock.advanceTimeBy(HALF_CYCLE_MILLIS)

        val brush = assertIs<LinearGradientBrush>(renderedText().spanStyles.single().item.brush)
        assertEquals(0f, brush.createShader(GRADIENT_SIZE).translationX(), TOLERANCE)
    }

    @Test
    fun `controlled frame time produces exact gradient translation`() {
        render(animatedText())

        rule.mainClock.advanceTimeBy(HALF_CYCLE_MILLIS)
        rule.mainClock.advanceTimeByFrame()

        val brush = assertIs<LinearGradientBrush>(renderedText().spanStyles.single().item.brush)
        val phase = AnimatedGradientMath.phase(rule.mainClock.currentTime, DURATION_MILLIS)
        val expectedTranslation = AnimatedGradientMath.linearTranslation(
            angleDegrees = 0f,
            width = GRADIENT_SIZE.width,
            height = GRADIENT_SIZE.height,
            phase = phase,
        ) { x, _ -> x }
        assertEquals(expectedTranslation, brush.createShader(GRADIENT_SIZE).translationX(), TOLERANCE)
    }

    @Test
    fun `controlled frame time translates the radial gradient in DivText`() {
        val radial = DivRadialGradient(
            colors = ConstantExpressionList(listOf(0xFFFF0000.toInt(), 0xFF0000FF.toInt()).map(DivColor::create)),
        )
        val gradient = DivTextGradient.Animated(
            DivAnimatedTextGradient(
                duration = Expression.constant(DURATION_MILLIS),
                gradient = DivStaticTextGradient.Radial(radial),
            ),
        )
        render(text(id = TEXT_ID, text = Expression.constant(TEXT), textGradient = gradient))

        rule.mainClock.advanceTimeBy(HALF_CYCLE_MILLIS / 2)
        rule.mainClock.advanceTimeByFrame()

        val brush = assertIs<RadialGradientBrush>(renderedText().spanStyles.single().item.brush)
        val phase = AnimatedGradientMath.phase(rule.mainClock.currentTime, DURATION_MILLIS)
        val expectedCenterX = GRADIENT_SIZE.width * (2f * phase - 0.5f)

        assertIs<RadialGradient>(brush.createShader(GRADIENT_SIZE))
        brush.withGeometry(GRADIENT_SIZE) { center, _ ->
            assertEquals(expectedCenterX, center.x, TOLERANCE)
            assertEquals(GRADIENT_SIZE.height / 2, center.y)
        }
    }

    @Test
    fun `disabled animations keep static gradient`() {
        val animationsEnabledState = MutableStateFlow(false)
        val configuration = divConfiguration {
            animationsEnabledProvider = object : DivAnimationsEnabledProvider {
                override val animationsEnabled = animationsEnabledState
            }
        }
        render(animatedText(), configuration)

        rule.mainClock.advanceTimeBy(HALF_CYCLE_MILLIS)

        val brush = assertIs<LinearGradientBrush>(renderedText().spanStyles.single().item.brush)
        assertEquals(0f, brush.createShader(GRADIENT_SIZE).translationX(), TOLERANCE)
    }

    @Test
    fun `range text color replaces animated gradient`() {
        val range = DivText.Range(
            start = Expression.constant(0L),
            end = Expression.constant(4L),
            textColor = Expression.constant(DivColor.create(RANGE_COLOR)),
        )
        render(animatedText(ranges = listOf(range)))

        val rangeStyle = renderedText().spanStyles.single { span -> span.start == 0 && span.end == 4 }.item

        assertNotNull(rangeStyle.brush)
        assertFalse(rangeStyle.brush is LinearGradientBrush)
    }

    private fun render(
        text: Div,
        configuration: DivConfiguration = divConfiguration { },
    ) {
        rule.setContent(configuration = configuration, data = data(text))
    }

    private fun renderedText() = rule.onNodeWithTag(TEXT_ID)
        .fetchSemanticsNode()
        .config[SemanticsProperties.Text]
        .single()

    private fun animatedText(
        ranges: List<DivText.Range>? = null,
        duration: Long = DURATION_MILLIS,
    ) = text(
        id = TEXT_ID,
        text = Expression.constant(TEXT),
        ranges = ranges,
        textGradient = animatedTextGradient(duration = Expression.constant(duration)),
    )

    private fun Shader.translationX(): Float = getField(this, "mX0")

    private companion object {
        const val TEXT_ID = "text"
        const val TEXT = "animated gradient"
        const val DURATION_MILLIS = 1600L
        const val HALF_CYCLE_MILLIS = DURATION_MILLIS / 2
        const val RANGE_COLOR = 0xFF00FF00.toInt()
        const val TOLERANCE = 0.001f
        val GRADIENT_SIZE = Size(width = 200f, height = 40f)
    }
}
