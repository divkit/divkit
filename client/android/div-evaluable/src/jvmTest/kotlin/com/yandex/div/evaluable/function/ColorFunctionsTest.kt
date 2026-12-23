package com.yandex.div.evaluable.function

import com.yandex.div.core.type.Color
import com.yandex.div.evaluable.EvaluationContext
import com.yandex.div.evaluable.ExpressionContext
import com.yandex.div.evaluable.builtinFunctionProvider
import org.mockito.kotlin.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

class ColorFunctionsTest {

    private val evaluationContext = EvaluationContext(
        variableProvider = { null },
        storedValueProvider = { null },
        functionProvider = builtinFunctionProvider,
        warningSender = { _, message -> fail(message) },
    )
    private val expressionContext = ExpressionContext(mock())

    @Test
    fun `alpha blend returns the foreground when the background is transparent`() {
        val result = alphaBlend(background = "#00000000", foreground = "#FFFFFF")

        assertEquals(Color.create(0xFFFFFFFF.toInt()), result)
    }

    @Test
    fun `alpha blend returns the background when the foreground is transparent`() {
        val result = alphaBlend(background = "#FF0000", foreground = "#00FF0000")

        assertEquals(Color.create(0xFFFF0000.toInt()), result)
    }

    @Test
    fun `alpha blend stays opaque over an opaque background with a translucent foreground`() {
        val result = alphaBlend(background = "#FF0000", foreground = "#800000FF")

        assertEquals(Color.create(0xFF7F0080.toInt()), result)
    }

    @Test
    fun `alpha blend combines color and opacity when both layers are translucent`() {
        val result = alphaBlend(background = "#80646464", foreground = "#8000FF00")

        assertEquals(Color.create(0xC021CB21.toInt()), result)
    }

    private fun alphaBlend(background: String, foreground: String): Color =
        ColorAlphaBlend(
            evaluationContext = evaluationContext,
            expressionContext = expressionContext,
            args = listOf(Color.parse(background), Color.parse(foreground)),
        ) as Color
}
